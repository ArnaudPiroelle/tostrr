package app.tostrr.domain.order

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.time.LocalDate

/**
 * What the app finds out about an order beyond Tesla's order payloads. It is kept in [Order.local], apart from
 * [Order.raw], which holds only what Tesla sent: saved next to it, never diffed into the history.
 */
data class LocalSignals(
    /**
     * Day Tesla's public parts catalogue was first found for the VIN. It only lists cars that exist, so the car is
     * built; a VIN merely assigned, or an unknown one, gets "not available".
     */
    val partsCatalogSince: LocalDate? = null,
    /** The catalogue's id for this car, which a link to its parts on parts.tesla.com needs along with the VIN. */
    val partsCatalogReference: String? = null,
    /**
     * Day the VIN was first seen among the vehicles of the Tesla account (`/api/1/products`): Tesla adds the car there
     * at the handover, so it is delivered even while the order's status says otherwise.
     */
    val inAccountSince: LocalDate? = null,
    /**
     * Day the registration papers were first seen sent, kept so the step stays done once Tesla's alert moves on, and
     * dated though Tesla gives no date.
     */
    val documentsSentSince: LocalDate? = null,
    /** Day the car was first seen registered, kept like [documentsSentSince]. */
    val registeredSince: LocalDate? = null,
) {
    /** Null when there is nothing to keep, so an order the app knows nothing more about has no `local` node. */
    fun toJson(): JsonObject? =
        if (this == LocalSignals()) null else buildJsonObject {
            partsCatalogSince?.let { put(PARTS_CATALOG_SINCE, it.toString()) }
            partsCatalogReference?.let { put(PARTS_CATALOG_REFERENCE, it) }
            inAccountSince?.let { put(IN_ACCOUNT_SINCE, it.toString()) }
            documentsSentSince?.let { put(DOCUMENTS_SENT_SINCE, it.toString()) }
            registeredSince?.let { put(REGISTERED_SINCE, it.toString()) }
        }

    companion object {
        private const val PARTS_CATALOG_SINCE = "partsCatalogSince"
        private const val PARTS_CATALOG_REFERENCE = "partsCatalogReference"
        private const val IN_ACCOUNT_SINCE = "inAccountSince"
        private const val DOCUMENTS_SENT_SINCE = "documentsSentSince"
        private const val REGISTERED_SINCE = "registeredSince"

        fun fromJson(json: JsonObject?): LocalSignals = LocalSignals(
            partsCatalogSince = json.date(PARTS_CATALOG_SINCE),
            partsCatalogReference = (json?.get(PARTS_CATALOG_REFERENCE) as? JsonPrimitive)?.contentOrNull,
            inAccountSince = json.date(IN_ACCOUNT_SINCE),
            documentsSentSince = json.date(DOCUMENTS_SENT_SINCE),
            registeredSince = json.date(REGISTERED_SINCE),
        )

        private fun JsonObject?.date(key: String): LocalDate? =
            (this?.get(key) as? JsonPrimitive)?.contentOrNull?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    }
}
