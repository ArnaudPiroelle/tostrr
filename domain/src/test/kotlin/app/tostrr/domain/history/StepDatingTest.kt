package app.tostrr.domain.history

import app.tostrr.domain.order.Change
import app.tostrr.domain.order.StepKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StepDatingTest {
    private val utc = ZoneOffset.UTC
    private fun at(day: Int) = LocalDate.of(2026, 11, day).atStartOfDay(utc).toInstant().toEpochMilli()

    @Test fun `the earliest entry that set a registration field dates the step`() {
        val changes = listOf(
            Change(at(20), "details.tasks.registration.regData.reggieLicensePlate", null, "AB-123-CD"),
            Change(at(10), "details.tasks.registration.alertStatuses.registration", "PREPAREDOCS", "COMPLETE"),
            Change(at(5), "details.tasks.registration.alertStatuses.registration", "INCOMPLETE", "PREPAREDOCS"),
        )
        assertEquals(LocalDate.of(2026, 11, 10), firstDoneIn(StepKind.REGISTERED, "DE", changes, utc))
    }

    @Test fun `a value that doesn't mark the step is no date`() {
        val changes = listOf(Change(at(5), "details.tasks.registration.alertStatuses.registration", null, "PREPAREDOCS"))
        assertNull(firstDoneIn(StepKind.REGISTERED, "DE", changes, utc))
        assertNull(firstDoneIn(StepKind.DOCUMENTS_SENT, "DE", changes, utc))
    }

    @Test fun `a parent that came whole with the field inside counts`() {
        val changes = listOf(
            Change(at(7), "details.tasks.registration.regData", null, """{"isRegComplete":true}""", structured = true),
        )
        assertEquals(LocalDate.of(2026, 11, 7), firstDoneIn(StepKind.REGISTERED, "DE", changes, utc))
    }

    @Test fun `the papers are dated by the registration too, except in France`() {
        val changes = listOf(Change(at(3), "details.tasks.registration.regData.reggieLicensePlate", null, "AB-123-CD"))
        assertEquals(LocalDate.of(2026, 11, 3), firstDoneIn(StepKind.DOCUMENTS_SENT, "DE", changes, utc))
        assertNull(firstDoneIn(StepKind.DOCUMENTS_SENT, "FR", changes, utc))
    }
}
