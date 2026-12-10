package app.tostrr.domain.order

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlin.math.abs

/**
 * Decides whether one order step is done from Tesla's payloads.
 *
 * Tesla doesn't document how "documents sent" or "vehicle registered" show up, so each step goes through
 * this interface: [PayloadStepDetectors] reads fields from the JSON, and another implementation can replace
 * it without touching [OrderMapper].
 */
fun interface StepDetector {
    /** [order] is the entry of `/api/1/users/orders`, [tasks] is `details.tasks` of the `/tasks` response. */
    fun isDone(order: JsonObject, tasks: JsonObject): Boolean
}

class StepDetectors(
    val carBuilt: StepDetector,
    val documentsSent: StepDetector,
    val vehicleRegistered: StepDetector,
) {
    companion object {
        /** The rules in use (see [PayloadStepDetectors]). */
        val Default = StepDetectors(
            carBuilt = PayloadStepDetectors.CarBuilt,
            documentsSent = PayloadStepDetectors.DocumentsSent,
            vehicleRegistered = PayloadStepDetectors.VehicleRegistered,
        )
    }
}

/**
 * Rules for the registration steps, guessed from the fields Tesla's payloads carry. Not documented by Tesla: the
 * paths and values below are hypotheses, not taken from a payload where they changed.
 */
object PayloadStepDetectors {

    /**
     * Registration paperwork has been sent: an alert reports that the proof of registration or the appointment is
     * pending, or that the registration is complete. Whether a registered car also counts depends on the country's
     * order of the steps, so [OrderMapper] decides that.
     */
    val DocumentsSent = StepDetector { _, tasks -> DOCUMENTS_SIGNALS.anyIn(tasks) }

    /**
     * A plate exists, an alert says the registration is complete, the pre-delivery validation is complete, or Tesla's
     * `isRegComplete` flag is set.
     */
    val VehicleRegistered = StepDetector { _, tasks -> REGISTERED_SIGNALS.anyIn(tasks) }

    /**
     * The factory gate says whether the car left the factory: not blocking means built. When the payload has
     * no gate yet, the odometer decides: Tesla seeds it with 30 until the car is built.
     */
    val CarBuilt = StepDetector { _, tasks ->
        when (val blocker = factoryGateBlocker(tasks)) {
            null -> odometerIsReal(tasks)
            else -> !blocker
        }
    }

    private fun odometerIsReal(tasks: JsonObject): Boolean {
        val km = tasks.deepFind("vehicleOdometer")?.toDoubleOrNull() ?: return false
        return km > 0 && abs(km - PLACEHOLDER_ODOMETER) > 0.01
    }

    private fun factoryGateBlocker(tasks: JsonObject): Boolean? {
        for (root in READINESS_ROOTS) {
            (tasks.at("$root.formattedGates.factory_gate.isBlocker") as? JsonPrimitive)?.booleanOrNull?.let { return it }
        }
        return GATE_LISTS.firstNotNullOfOrNull { gateBlocker(tasks.at(it)) }
    }

    /** `gates` is either a list of `{gateName|gateType|name, isBlocker}` or an object keyed by gate name. */
    private fun gateBlocker(gates: JsonElement?): Boolean? = when (gates) {
        is JsonArray -> gates.filterIsInstance<JsonObject>()
            .firstOrNull { gate -> GATE_NAME_KEYS.any { (gate.at(it) as? JsonPrimitive)?.contentOrNull.equals(FACTORY_GATE, ignoreCase = true) } }
            ?.let { (it.at("isBlocker") as? JsonPrimitive)?.booleanOrNull }
        is JsonObject -> ((gates.at(FACTORY_GATE) as? JsonObject)?.at("isBlocker") as? JsonPrimitive)?.booleanOrNull
        else -> null
    }

    private const val FACTORY_GATE = "FACTORY_GATE"
    private val GATE_NAME_KEYS = listOf("gateName", "gateType", "name")
    private const val PLACEHOLDER_ODOMETER = 30.0
    private val READINESS_ROOTS = listOf("finalPayment.data.deliveryReadiness", "finalPayment.data.deliveryReadinessDetail")
    private val GATE_LISTS = READINESS_ROOTS.map { "$it.gates" } + "deliveryAcceptance.gates"

    private fun Map<String, (String) -> Boolean>.anyIn(tasks: JsonObject) =
        any { (path, test) -> tasks.textAt(path)?.let(test) == true }

    /** A non-blank scalar of any type (`isRegComplete` may come as a boolean). */
    internal fun JsonObject.textAt(path: String): String? = (at(path) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

    private const val ALERT_COMPLETE = "COMPLETE"
    /** Tesla's registration alert goes PREPARE_DOCS, DOCS_MAILED, APPT_PENDING, REVIEW_PENDING, PROOF_OF_REG_PENDING, COMPLETE. */
    private val PAPERS_SHIPPED_ALERTS = setOf("DOCS_MAILED", "APPT_PENDING", "REVIEW_PENDING", "PROOF_OF_REG_PENDING", ALERT_COMPLETE)
    private const val PRE_DELIVERY_VALIDATION_COMPLETE = "PRE-DELIVERY VALIDATION COMPLETE"

    private fun String.normalised() = trim().uppercase()

    /** The plate written in [value], trimmed; Tesla sometimes writes a missing one as `null`. */
    internal fun plate(value: String?): String? = value?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

    /**
     * Where the sync puts the registration task's details (`GET tasks/registration/details`) among the tasks: the one
     * place the Tesla app reads the assigned plate from.
     */
    const val REGISTRATION_DETAILS = "registrationDetails"

    /** Tesla's name for the proof of registration it uploads (in France the CPI, `DOC_CPI_<plate>_<VIN>.pdf`). */
    internal const val PROOF_OF_REGISTRATION_FILE = "$REGISTRATION_DETAILS.documentData.PROOF_OF_REGISTRATION.fileName"
    internal const val PROOF_OF_REGISTRATION_UPLOADED = "$REGISTRATION_DETAILS.documentData.PROOF_OF_REGISTRATION.uploadDateTime"

    /** The plate a proof of registration's [fileName] carries, between `CPI_` and the VIN. */
    internal fun plateInProof(fileName: String?): String? =
        fileName?.let { PROOF_PLATE.find(it) }?.groupValues?.get(1)?.uppercase()?.let(::plate)

    private val PROOF_PLATE = Regex("""(?:^|_)CPI_([A-Za-z0-9]+(?:-[A-Za-z0-9]+)*)_""")

    /**
     * Of the registration task's details, only what the steps read: the full answer holds the buyer's identity, birth
     * date, addresses and documents, which have no place in the saved orders, their history or an export.
     */
    fun keptRegistrationDetails(details: JsonObject): JsonObject = buildJsonObject {
        details["alertStatuses"]?.let { put("alertStatuses", it) }
        details["plateDetails"]?.let { put("plateDetails", it) }
        val proof = (details["documentData"] as? JsonObject)?.get(PROOF_OF_REGISTRATION) as? JsonObject
        if (proof != null) {
            put("documentData", buildJsonObject {
                put(PROOF_OF_REGISTRATION, buildJsonObject {
                    proof["fileName"]?.let { put("fileName", it) }
                    proof["uploadDateTime"]?.let { put("uploadDateTime", it) }
                })
            })
        }
    }

    private const val PROOF_OF_REGISTRATION = "PROOF_OF_REGISTRATION"

    /** Paths below `details.tasks`. */
    internal val PLATE_PATHS = listOf(
        "$REGISTRATION_DETAILS.plateDetails.licensePlateNumber",
        "registration.regData.reggieLicensePlate",
        "deliveryDetails.regData.reggieLicensePlate",
        "registration.orderDetails.licenseNumber",
        "registration.orderDetails.licensePlate",
        "finalPayment.data.vehicleRegistration.licenseNumber",
    )
    private val ALERT_PATHS = listOf(
        "$REGISTRATION_DETAILS.alertStatuses.registration",
        "$REGISTRATION_DETAILS.alertStatuses.regDelivery",
        "registration.alertStatuses.registration",
        "registration.alertStatuses.regDelivery",
        "registration.regData.regAlerts.registration",
        "registration.regData.regAlerts.regDelivery",
        "deliveryDetails.regData.regAlerts.registration",
        "deliveryDetails.regData.regAlerts.regDelivery",
    )
    private val STATUS_PATHS = listOf(
        "registration.regData.reggieRegistrationStatus",
        "deliveryDetails.regData.reggieRegistrationStatus",
    )
    private val REG_COMPLETE_PATHS = listOf(
        "registration.regData.isRegComplete",
        "registration.isRegComplete",
        "registration.orderDetails.isRegComplete",
        "deliveryDetails.regData.isRegComplete",
    )

    /** Day the registration was made (or its proof uploaded), read only once the car counts as registered. */
    internal val REGISTRATION_START_PATHS = listOf(
        "registration.regData.registrationStartDate",
        "registration.registrationStartDate",
        "registration.orderDetails.registrationStartDate",
        PROOF_OF_REGISTRATION_UPLOADED,
    )

    /** Each path below `details.tasks` that marks the papers sent, with the test its value must pass. */
    internal val DOCUMENTS_SIGNALS: Map<String, (String) -> Boolean> =
        ALERT_PATHS.associateWith { { value: String -> value.normalised() in PAPERS_SHIPPED_ALERTS } }

    /** Each path below `details.tasks` that marks the car registered, with the test its value must pass. */
    internal val REGISTERED_SIGNALS: Map<String, (String) -> Boolean> =
        PLATE_PATHS.associateWith { { value: String -> plate(value) != null } } +
            ALERT_PATHS.associateWith { { value: String -> value.normalised() == ALERT_COMPLETE } } +
            STATUS_PATHS.associateWith { { value: String -> value.normalised() == PRE_DELIVERY_VALIDATION_COMPLETE } } +
            REG_COMPLETE_PATHS.associateWith { { value: String -> value.equals("true", ignoreCase = true) } } +
            (PROOF_OF_REGISTRATION_FILE to { _: String -> true })
}
