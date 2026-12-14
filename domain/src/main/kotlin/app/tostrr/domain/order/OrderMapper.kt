package app.tostrr.domain.order

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale

/**
 * Builds an [Order] from the two raw payloads returned by Tesla:
 *  - `order`   : one entry of `GET /api/1/users/orders`
 *  - `details` : the `/tasks` response for that order
 *
 * Both payloads are undocumented, so every access is defensive.
 */
object OrderMapper {

    fun map(
        order: JsonObject,
        details: JsonObject,
        fetchedAtEpochMs: Long,
        detectors: StepDetectors = StepDetectors.Default,
        local: LocalSignals = LocalSignals(),
    ): Order {
        val tasks = details.obj("tasks")
        val scheduling = tasks.obj("scheduling")

        val reference = order.str("referenceNumber") ?: "?"
        val vin = vinIn(order.str("vin")) ?: VIN_PATHS.firstNotNullOfOrNull { vinIn(tasks.stringAt(it)) }
        val optionCodes = order.str("mktOptions").orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val modelCode = order.str("modelCode")?.lowercase() ?: modelFromOptions(optionCodes)

        // The payload layout moves around between Tesla app versions, so dates are looked up by key name.
        val booked = tasks.deepFind("orderBookedDate") ?: tasks.deepFind("orderPlacedDate")
        val announced = announcedAppointments(tasks)
        // Only an appointment with a time is confirmed; a bare day still beats the window on the cards.
        val appointment = announced.firstOrNull { TIME_OF_DAY.containsMatchIn(it) }
        val window = deliveryWindowFrom(tasks)
        val eta = ETA_PATHS.firstNotNullOfOrNull { tasks.stringAt(it) } ?: tasks.deepFind("etaToDeliveryCenter")
        val licensePlate = PayloadStepDetectors.PLATE_PATHS.firstNotNullOfOrNull { PayloadStepDetectors.plate(tasks.stringAt(it)) }
            ?: PayloadStepDetectors.plateInProof(tasks.stringAt(PayloadStepDetectors.PROOF_OF_REGISTRATION_FILE))
        // Not looked up by name: Tesla's display strings have an `expectedRegistrationDate` label.
        val expectedReg = tasks.deepFind("expectedRegDate") ?: tasks.stringAt("registration.regData.regDetails.expectedRegistrationDate")

        val countryCode = order.str("countryCode") ?: scheduling.str("countryCode")
        val steps = listOf(
            OrderStep(StepKind.ORDERED, formatDate(booked), booked != null),
            OrderStep(StepKind.VIN_ASSIGNED, null, vin != null),
            // The parts catalogue is the surer sign, and the only one that gives a day.
            OrderStep(
                StepKind.BUILT,
                local.partsCatalogSince?.format(LocalDateFormats.date()),
                local.partsCatalogSince != null || detectors.carBuilt.isDone(order, tasks),
            ),
        ) + registrationSteps(order, tasks, vin, countryCode, expectedReg, detectors, local) + listOf(
            // Done only once delivered; a confirmed appointment books it and dates it, by its day like the others (the
            // delivery window lives in Order.deliverySlot). Without one, the day the car reached the account dates it.
            OrderStep(
                StepKind.DELIVERY,
                (appointment?.let { appointmentDay(tasks, it, fetchedAtEpochMs) } ?: local.inAccountSince)
                    ?.format(LocalDateFormats.date())
                    ?: appointment,
                isDelivered(order.str("orderStatus").orEmpty(), local.inAccountSince),
                booked = appointment != null,
            ),
        )

        return Order(
            reference = reference,
            status = order.str("orderStatus").orEmpty(),
            vin = vin,
            modelName = modelName(modelCode),
            model = vehicleModel(modelCode),
            optionCodes = optionCodes,
            imageUrl = imageUrl(modelCode, optionCodes),
            steps = steps,
            deliveryCenter = scheduling.str("deliveryAddressTitle"),
            deliveryWindow = window,
            deliverySlot = appointment ?: announced.firstOrNull() ?: window?.let(::shortWindow)?.replace("\n", " – "),
            appointment = appointment,
            etaToDeliveryCenter = formatDate(eta),
            expectedRegistration = formatDate(expectedReg),
            fetchedAtEpochMs = fetchedAtEpochMs,
            raw = JsonObject(mapOf("order" to order, "details" to details)),
            licensePlate = licensePlate,
            appointmentAtEpochMs = APPOINTMENT_PATHS.firstNotNullOfOrNull { tasks.stringAt(it) }?.let(::appointmentInstant),
            finalInvoiceReady = tasks.flag("finalPayment.data.hasFinalInvoice") || tasks.flag("finalPayment.data.hasActiveInvoice"),
            finalPaymentDone = tasks.flag("finalPayment.complete"),
            countryCode = countryCode,
            bookedOn = booked?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() },
            deliveryMethod = deliveryMethodFrom(tasks),
            vehicleInfo = OrderInfoMapper.vehicle(tasks, booked),
            paymentInfo = OrderInfoMapper.payment(tasks),
            tradeInInfo = OrderInfoMapper.tradeIn(tasks),
            registrationInfo = OrderInfoMapper.registration(
                tasks, licensePlate, registered = steps.any { it.kind == StepKind.REGISTERED && it.done },
            ),
            local = local,
        )
    }

    /**
     * The papers and registration steps, which only count once the car has a VIN: an alert or a status seen before is
     * taken for noise. A step seen done stays so ([LocalSignals.documentsSentSince], [LocalSignals.registeredSince]).
     * Where the car is registered before its papers are sent ([registeredBeforeDocuments]) the two come in that order and
     * are read apart; elsewhere a registered car had its papers sent.
     */
    private fun registrationSteps(
        order: JsonObject,
        tasks: JsonObject,
        vin: String?,
        countryCode: String?,
        expectedReg: String?,
        detectors: StepDetectors,
        local: LocalSignals,
    ): List<OrderStep> {
        val registered = vin != null && detectors.vehicleRegistered.isDone(order, tasks) || local.registeredSince != null
        val papers = vin != null && detectors.documentsSent.isDone(order, tasks) || local.documentsSentSince != null
        val reversed = registeredBeforeDocuments(countryCode)
        val documents = OrderStep(
            StepKind.DOCUMENTS_SENT,
            local.documentsSentSince?.format(LocalDateFormats.date()),
            papers || (!reversed && registered),
        )
        // Tesla's own registration day once registered, else the day it was first seen; the expected one until then.
        val registeredOn = if (!registered) null else {
            PayloadStepDetectors.REGISTRATION_START_PATHS.firstNotNullOfOrNull { formatDate(tasks.stringAt(it)) }
                ?: local.registeredSince?.format(LocalDateFormats.date())
        }
        val registration = OrderStep(StepKind.REGISTERED, registeredOn ?: formatDate(expectedReg), registered)
        return if (reversed) listOf(registration, documents) else listOf(documents, registration)
    }

    /** In France the registration comes before the papers are sent. */
    fun registeredBeforeDocuments(countryCode: String?): Boolean = countryCode.equals("FR", ignoreCase = true)

    private fun JsonObject.flag(path: String): Boolean =
        (at(path) as? JsonPrimitive)?.let { it.booleanOrNull ?: it.contentOrNull.equals("true", ignoreCase = true) } ?: false

    /** The appointment's day: from Tesla's dated fields, else read out of the [shown] text. */
    private fun appointmentDay(tasks: JsonObject, shown: String, fetchedAtEpochMs: Long): LocalDate? =
        APPOINTMENT_PATHS.firstNotNullOfOrNull { path ->
            tasks.stringAt(path)?.let { raw ->
                parseAppointment(raw)?.toLocalDate() ?: runCatching { LocalDate.parse(raw.take(10)) }.getOrNull()
            }
        } ?: dayIn(shown, Instant.ofEpochMilli(fetchedAtEpochMs).atZone(ZoneId.systemDefault()).toLocalDate())

    /**
     * The day named in a text Tesla wrote in the device's language (`Mardi 15 Décembre à 11:30`, `Tuesday, December 15
     * at 11:30 AM`, `15. Dezember`). Without a year, the first such day from a few months before [today] on, so a day
     * just passed stays in its year and December's day read in January isn't moved to the next one.
     */
    internal fun dayIn(text: String, today: LocalDate, locale: Locale = Locale.getDefault()): LocalDate? {
        val months = monthNames(locale)
        val (day, month) = DAY_MONTH.findAll(text).firstNotNullOfOrNull { m ->
            months[normalize(m.groupValues[2])]?.let { m.groupValues[1].toInt() to it }
        } ?: MONTH_DAY.findAll(text).firstNotNullOfOrNull { m ->
            months[normalize(m.groupValues[1])]?.let { m.groupValues[2].toInt() to it }
        } ?: return null
        YEAR_IN_TEXT.find(text)?.value?.toInt()?.let { return runCatching { LocalDate.of(it, month, day) }.getOrNull() }
        val sameYear = runCatching { LocalDate.of(today.year, month, day) }.getOrNull()
            ?: return runCatching { LocalDate.of(today.year + 1, month, day) }.getOrNull()
        return if (sameYear.isBefore(today.minusMonths(PAST_MONTHS))) sameYear.plusYears(1) else sameYear
    }

    private fun monthNames(locale: Locale): Map<String, Month> =
        Month.entries.flatMap { month ->
            listOf(TextStyle.FULL, TextStyle.FULL_STANDALONE, TextStyle.SHORT, TextStyle.SHORT_STANDALONE)
                .map { normalize(month.getDisplayName(it, locale)) to month }
        }.toMap()

    private fun normalize(word: String): String =
        Normalizer.normalize(word.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(MARKS, "").trimEnd('.')

    private val DAY_MONTH = Regex("""(?<!\d)(\d{1,2})(?:er|st|nd|rd|th)?\.?\s+(\p{L}+)""", RegexOption.IGNORE_CASE)
    private val MONTH_DAY = Regex("""(\p{L}+)\.?\s+(\d{1,2})(?!\d)""")
    private val YEAR_IN_TEXT = Regex("""(?<!\d)20\d{2}(?!\d)""")
    private val MARKS = Regex("""\p{M}+""")
    private const val PAST_MONTHS = 3L

    internal fun appointmentInstant(raw: String): Long? =
        parseAppointment(raw)?.toInstant()?.toEpochMilli()

    /** ISO instant, or local date-time read in the device time zone; null for anything else. */
    private fun parseAppointment(raw: String): ZonedDateTime? = runCatching {
        runCatching { OffsetDateTime.parse(raw).atZoneSameInstant(ZoneId.systemDefault()) }
            .getOrElse { LocalDateTime.parse(raw).atZone(ZoneId.systemDefault()) }
    }.getOrNull()

    private fun modelFromOptions(codes: List<String>): String? =
        codes.map { it.removePrefix("\$") }.firstOrNull { it.startsWith("MT") }?.let {
            when (it.getOrNull(2)) {
                '3' -> "m3"
                'Y' -> "my"
                'S' -> "ms"
                'X' -> "mx"
                else -> null
            }
        }

    private fun vehicleModel(code: String?): VehicleModel = when (code) {
        "m3" -> VehicleModel.MODEL_3
        "my" -> VehicleModel.MODEL_Y
        "ms" -> VehicleModel.MODEL_S
        "mx" -> VehicleModel.MODEL_X
        "ct" -> VehicleModel.CYBERTRUCK
        else -> VehicleModel.UNKNOWN
    }

    private fun modelName(code: String?): String = when (code) {
        "m3" -> "Model 3"
        "my" -> "Model Y"
        "ms" -> "Model S"
        "mx" -> "Model X"
        "ct" -> "Cybertruck"
        else -> "Tesla"
    }

    private fun imageUrl(modelCode: String?, options: List<String>): String? {
        if (modelCode == null || options.isEmpty()) return null
        return "https://static-assets.tesla.com/configurator/compositor".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("context", "design_studio_2")
            ?.addQueryParameter("model", modelCode)
            ?.addQueryParameter("view", "STUD_3QTR")
            ?.addQueryParameter("size", "1200")
            ?.addQueryParameter("bkba_opt", "1")
            ?.addQueryParameter("options", options.joinToString(","))
            ?.build()?.toString()
    }

    /** Formats an ISO date/datetime as a short date in the device's language; returns the input untouched if it isn't ISO. */
    fun formatDate(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return runCatching { LocalDate.parse(raw.take(10)).format(LocalDateFormats.date()) }.getOrDefault(raw)
    }

    /** "29 Novembre - 29 Décembre" -> "29 Nov\n29 Déc" so it fits under a stepper dot. */
    private fun shortWindow(window: String): String =
        // Split on the dash, then trimmed: a regex with spaces around it backtracks on a long run of spaces.
        window.split('-', '–').map(String::trim).joinToString("\n") { part ->
            part.split(' ').joinToString(" ") { if (it.length > 4 && it.all(Char::isLetter)) it.take(3) else it }
        }

    /**
     * First place that holds the VIN. A bare `vin` key elsewhere (the insurance
     * task has one) can hold another car's VIN, so it is not used.
     */
    private val VIN_PATHS = listOf(
        "deliveryDetails.regData.orderDetails.vin",
        "registration.orderDetails.vin",
        "registration.regData.orderDetails.vin",
        "finalPayment.data.vin",
    )

    /**
     * The VIN held by [raw], upper case, or null when it holds none: Tesla fills VIN fields with placeholders
     * (`VIN ##vin##`, `pending`) or a `VIN:` label before the car is matched, and a VIN never has I, O or Q.
     */
    internal fun vinIn(raw: String?): String? = raw?.uppercase()?.let { VIN.find(it) }?.value

    private val VIN = Regex("""(?<![A-Z0-9])[A-HJ-NPR-Z0-9]{17}(?![A-Z0-9])""")

    /** Where the VIN is read, in the same order, as paths of [Order.raw] and of the history. */
    internal val VIN_KEYS = listOf("order.vin") + VIN_PATHS.map { "details.tasks.$it" }

    /** Where the ETA is read first, before any other `etaToDeliveryCenter` in the tree. */
    private val ETA_PATHS = listOf("scheduling.etaToDeliveryCenter", "finalPayment.data.etaToDeliveryCenter")

    /** Start and end of the delivery window in the self-scheduling data, used when there is no display string. */
    private val WINDOW_RANGES = listOf(
        "Display.startDate" to "Display.endDate",
        "SelfScheduleDisplay.startDate" to "SelfScheduleDisplay.endDate",
        "deliveryWindow.startDate" to "deliveryWindow.endDate",
        "selfScheduleDetails.deliveryWindowStartDate" to "selfScheduleDetails.deliveryWindowEndDate",
    ).map { (start, end) -> "finalPayment.data.selfSchedulingDetails.$start" to "finalPayment.data.selfSchedulingDetails.$end" }

    private fun deliveryWindowFrom(tasks: JsonObject): String? =
        listOf("scheduling.deliveryWindowDisplay", "scheduling.Display").firstNotNullOfOrNull { tasks.stringAt(it)?.trim() }
            ?: WINDOW_RANGES.firstNotNullOfOrNull { (start, end) ->
                val from = formatDate(tasks.stringAt(start)) ?: return@firstNotNullOfOrNull null
                formatDate(tasks.stringAt(end))?.let { "$from – $it" } ?: from
            }

    /** Home delivery or pick-up, from the delivery type Tesla gives the handover. */
    private fun deliveryMethodFrom(tasks: JsonObject): DeliveryMethod? {
        val type = listOf("deliveryAcceptance.deliveryType", "scheduling.deliveryType").firstNotNullOfOrNull { tasks.stringAt(it) }?.uppercase()
        val toAddress = (tasks.at("deliveryAcceptance.isDeliveryToAddress") as? JsonPrimitive)?.booleanOrNull
        return when {
            type == DELIVERY_TO_ADDRESS || toAddress == true -> DeliveryMethod.HOME
            type?.startsWith("PICKUP") == true || toAddress == false -> DeliveryMethod.PICKUP
            else -> null
        }
    }

    private const val DELIVERY_TO_ADDRESS = "DELIVERY_TO_ADDRESS"

    /** Fallback sources for the appointment, local time before UTC; `scheduling` is tried first. */
    private val APPOINTMENT_PATHS = listOf(
        "registration.regData.deliveryAppointment.appointmentDate",
        "deliveryAcceptance.appointmentDate",
        "registration.regData.deliveryAppointment.appointmentDateUtc",
        "deliveryAcceptance.appointmentDateUtc",
    )

    private val WHITESPACE = Regex("""\s+""")

    /** What Tesla gives about the appointment, as shown, `scheduling` first: its display string is kept as is. */
    private fun announcedAppointments(tasks: JsonObject): List<String> =
        listOfNotNull(tasks.obj("scheduling").str("deliveryAppointmentDate")?.trim()?.takeIf { it.isNotEmpty() }?.replace(WHITESPACE, " ")) +
            APPOINTMENT_PATHS.mapNotNull { tasks.stringAt(it)?.trim()?.takeIf(String::isNotEmpty)?.let(::formatAppointment) }

    /**
     * A time of day in a date in any language: `10:30`, `10h30`, `10 h`, `10 AM`, `10 Uhr`. Unverified: no real
     * payload had an appointment yet, and Tesla may give the day before the hour.
     */
    private val TIME_OF_DAY = Regex("""(?<!\d)\d{1,2}\s?(:\d{2}|h\d{0,2}|[ap]\.?m\.?|uhr)(?![\p{L}\d])""", RegexOption.IGNORE_CASE)

    /** ISO instants and local date-times become a date and time in the device's language and time zone, an ISO day a date; anything else is kept. */
    internal fun formatAppointment(raw: String): String =
        parseAppointment(raw)?.format(LocalDateFormats.dateTime()) ?: formatDate(raw) ?: raw
}

internal fun JsonObject?.obj(key: String): JsonObject =
    (this?.get(key) as? JsonObject) ?: JsonObject(emptyMap())

internal fun JsonObject?.str(key: String): String? =
    (this?.get(key) as? JsonPrimitive)?.contentOrNull

/** Element at a dotted [path], matching keys case-insensitively. */
internal fun JsonObject.at(path: String): JsonElement? {
    var node: JsonElement = this
    for (part in path.split('.')) {
        val obj = node as? JsonObject ?: return null
        node = obj.entries.firstOrNull { it.key.equals(part, ignoreCase = true) }?.value ?: return null
    }
    return node
}

/** Non-blank string at a dotted [path], or null. */
internal fun JsonObject.stringAt(path: String): String? =
    ((at(path) as? JsonPrimitive)?.takeIf { it.isString })?.content?.takeIf { it.isNotBlank() }

/** First non-blank scalar stored under [key] anywhere in the tree (depth-first). */
internal fun JsonElement.deepFind(key: String): String? = when (this) {
    is JsonObject -> (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        ?: values.firstNotNullOfOrNull { it.deepFind(key) }
    is JsonArray -> firstNotNullOfOrNull { it.deepFind(key) }
    else -> null
}
