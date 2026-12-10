package app.tostrr.domain.history

import app.tostrr.domain.order.Change
import app.tostrr.domain.order.OrderMapper
import app.tostrr.domain.order.PayloadStepDetectors
import app.tostrr.domain.order.PayloadStepDetectors.textAt
import app.tostrr.domain.order.StepKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Day of the earliest entry of [changes] that set one of the fields marking [kind] done (a papers or registration step,
 * read as [PayloadStepDetectors] reads them), or null when none did. For an order already past the step before the app
 * kept its day.
 */
fun firstDoneIn(kind: StepKind, countryCode: String?, changes: List<Change>, zone: ZoneId = ZoneId.systemDefault()): LocalDate? {
    val signals = signalsOf(kind, countryCode).mapKeys { (path, _) -> "$TASKS.$path" }
    return changes.filter { change -> signals.any { (path, test) -> change.sets(path, test) } }
        .minOfOrNull { it.timestampEpochMs }
        ?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
}

private fun signalsOf(kind: StepKind, countryCode: String?): Map<String, (String) -> Boolean> = when (kind) {
    StepKind.REGISTERED -> PayloadStepDetectors.REGISTERED_SIGNALS
    StepKind.DOCUMENTS_SENT ->
        if (OrderMapper.registeredBeforeDocuments(countryCode)) PayloadStepDetectors.DOCUMENTS_SIGNALS
        else PayloadStepDetectors.DOCUMENTS_SIGNALS + PayloadStepDetectors.REGISTERED_SIGNALS
    else -> emptyMap()
}

/** The entry is on [path] with a value passing [test], or on a parent that came whole with such a value inside. */
private fun Change.sets(path: String, test: (String) -> Boolean): Boolean {
    val value = newValue ?: return false
    if (key == path) return value.isNotBlank() && test(value)
    if (!structured || !path.startsWith("$key.")) return false
    // The value may have been cut short in the history: then it can't be read.
    val parent = runCatching { Json.parseToJsonElement(value) }.getOrNull() as? JsonObject ?: return false
    return parent.textAt(path.removePrefix("$key."))?.let(test) == true
}

private const val TASKS = "details.tasks"
