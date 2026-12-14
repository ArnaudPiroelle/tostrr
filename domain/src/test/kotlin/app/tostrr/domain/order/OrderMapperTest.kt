package app.tostrr.domain.order

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OrderMapperTest {
    private fun obj(json: String) = Json.parseToJsonElement(json).jsonObject
    private fun map(order: String, tasks: String) =
        OrderMapper.map(obj(order), obj("""{"tasks":$tasks}"""), 0L)

    @Test fun `booking day is read from the booked date, wherever it sits`() {
        val o = map("""{"referenceNumber":"RN1"}""", """{"registration":{"orderDetails":{"orderBookedDate":"2026-07-14T09:12:00.000Z"}}}""")
        assertEquals(LocalDate.of(2026, 7, 14), o.bookedOn)
        assertNull(map("""{"referenceNumber":"RN1"}""", "{}").bookedOn)
    }

    @Test fun `the model comes from Tesla's model code, else from the MT option`() {
        assertEquals(VehicleModel.MODEL_Y, map("""{"referenceNumber":"RN1","modelCode":"MY"}""", "{}").model)
        assertEquals(VehicleModel.MODEL_3, map("""{"referenceNumber":"RN1","mktOptions":"MT369,PPSW"}""", "{}").model)
        assertEquals(VehicleModel.CYBERTRUCK, map("""{"referenceNumber":"RN1","modelCode":"ct"}""", "{}").model)
        assertEquals(VehicleModel.UNKNOWN, map("""{"referenceNumber":"RN1"}""", "{}").model)
    }

    @Test fun `a vin only found in the insurance task is ignored`() {
        val o = map("""{"referenceNumber":"RN1"}""", """{"insurance":{"vin":"OTHERCARVIN0000001"}}""")
        assertNull(o.vin)
    }

    @Test fun `vin from the order wins, then the registration paths`() {
        assertEquals("LRWYGCEK1TC000101", map("""{"referenceNumber":"RN1","vin":"LRWYGCEK1TC000101"}""", "{}").vin)
        assertEquals("LRWYGCEK1TC000102", map("""{"referenceNumber":"RN1"}""", """{"registration":{"orderDetails":{"vin":"LRWYGCEK1TC000102"}}}""").vin)
        assertEquals("LRWYGCEK1TC000103", map("""{"referenceNumber":"RN1"}""", """{"finalPayment":{"data":{"vin":"LRWYGCEK1TC000103"}}}""").vin)
    }

    @Test fun `placeholders are no vin, and the next path is tried`() {
        for (placeholder in listOf("VIN ##vin##", "##VIN##", "pending", "N/A", "null", "LRW000")) {
            val o = map("""{"referenceNumber":"RN1","vin":"$placeholder"}""", "{}")
            assertNull(placeholder, o.vin)
            assertEquals(placeholder, false, o.steps.first { it.kind == StepKind.VIN_ASSIGNED }.done)
        }
        assertEquals(
            "LRWYGCEK1TC000102",
            map("""{"referenceNumber":"RN1","vin":"VIN ##vin##"}""", """{"registration":{"orderDetails":{"vin":"LRWYGCEK1TC000102"}}}""").vin,
        )
    }

    @Test fun `a vin is read out of a label, in upper case`() {
        assertEquals("LRWYGCEK1TC000101", map("""{"referenceNumber":"RN1","vin":"VIN: lrwygcek1tc000101"}""", "{}").vin)
    }

    @Test fun `seventeen characters with I, O or Q, or more than seventeen, are no vin`() {
        assertNull(map("""{"referenceNumber":"RN1","vin":"LRWYGCEK1TC00000O"}""", "{}").vin)
        assertNull(map("""{"referenceNumber":"RN1","vin":"LRWYGCEK1TC0000011"}""", "{}").vin)
    }

    @Test fun `scheduling appointment is kept as the display string`() {
        val o = map("""{"referenceNumber":"RN1"}""", """{"scheduling":{"deliveryAppointmentDate":"  29  novembre  à 10:00 "}}""")
        assertEquals("29 novembre à 10:00", o.appointment)
    }

    @Test fun `the delivery step shows the appointment's day only, as the other steps do`() {
        val fetched = LocalDate.of(2026, 12, 1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val o = OrderMapper.map(
            obj("""{"referenceNumber":"RN1"}"""),
            obj("""{"tasks":{"scheduling":{"deliveryAppointmentDate":"Mardi 15 Décembre à 11:30"}}}"""),
            fetched,
        )
        assertEquals("Mardi 15 Décembre à 11:30", o.appointment)
        assertEquals("15/12/26", o.steps.last().date)
    }

    @Test fun `a dated field gives the delivery step's day before the shown text`() {
        val o = map(
            """{"referenceNumber":"RN1"}""",
            """{"scheduling":{"deliveryAppointmentDate":"Mardi 15 Décembre à 11:30"},"deliveryAcceptance":{"appointmentDate":"2026-12-16T11:30:00"}}""",
        )
        assertEquals("16/12/26", o.steps.last().date)
    }

    @Test fun `a day is read out of an appointment text`() {
        val today = LocalDate.of(2026, 12, 1)
        assertEquals(LocalDate.of(2026, 12, 15), OrderMapper.dayIn("Mardi 15 Décembre à 11:30", today))
        assertEquals(LocalDate.of(2026, 12, 1), OrderMapper.dayIn("1er déc. à 9h", today))
        assertEquals(LocalDate.of(2027, 1, 5), OrderMapper.dayIn("mardi 5 janvier à 10:00", today))
        assertEquals(LocalDate.of(2026, 11, 28), OrderMapper.dayIn("28 novembre à 10:00", today))
        assertEquals(LocalDate.of(2027, 12, 15), OrderMapper.dayIn("15 décembre 2027 à 10:00", today))
        assertEquals(LocalDate.of(2026, 12, 15), OrderMapper.dayIn("Tuesday, December 15 at 11:30 AM", today, java.util.Locale.US))
        assertEquals(LocalDate.of(2026, 12, 15), OrderMapper.dayIn("Dienstag, 15. Dezember um 11:30 Uhr", today, java.util.Locale.GERMANY))
        assertNull(OrderMapper.dayIn("bientôt à 11:30", today))
    }

    @Test fun `appointment falls back to the other sources`() {
        val o = map("""{"referenceNumber":"RN1"}""", """{"scheduling":{"deliveryAppointmentDate":""},"deliveryAcceptance":{"appointmentDate":"2026-11-30T10:30:00"}}""")
        assertEquals("30/11/2026 10:30", o.appointment)
        assertEquals(true, o.steps.last().booked)
    }

    @Test fun `an appointment needs a time to count`() {
        for (shown in listOf("29 novembre à 10:00", "29 novembre à 10h30", "Nov 29, 10 AM", "29.11.2026, 10 Uhr")) {
            val o = map("""{"referenceNumber":"RN1"}""", """{"scheduling":{"deliveryAppointmentDate":"$shown"}}""")
            assertEquals(shown, o.appointment)
            assertEquals(shown, true, o.steps.last().booked)
            assertEquals(shown, false, o.steps.last().done)
        }
    }

    @Test fun `the delivery step is done once delivered, not by its appointment`() {
        val booked = map("""{"referenceNumber":"RN1","orderStatus":"BOOKED"}""", """{"scheduling":{"deliveryAppointmentDate":"29 novembre à 10:00"}}""")
        assertFalse(booked.steps.last().done)
        assertTrue(booked.steps.last().underWay(current = false))
        val delivered = map("""{"referenceNumber":"RN1","orderStatus":"DELIVERED"}""", """{"scheduling":{"deliveryAppointmentDate":"29 novembre à 10:00"}}""")
        assertTrue(delivered.steps.last().done)
        assertFalse(delivered.steps.last().underWay(current = true))
    }

    @Test fun `a day without a time is no appointment but shows as the slot`() {
        val o = map(
            """{"referenceNumber":"RN1"}""",
            """{"scheduling":{"deliveryAppointmentDate":"29 novembre 2026","deliveryWindowDisplay":"29 Novembre - 29 Décembre"}}""",
        )
        assertNull(o.appointment)
        assertEquals(false, o.hasAppointment)
        assertEquals(false, o.steps.last().done)
        assertEquals(false, o.steps.last().booked)
        assertEquals("29 novembre 2026", o.deliverySlot)
    }

    @Test fun `a time-less day leaves room for a dated appointment from another source`() {
        val o = map(
            """{"referenceNumber":"RN1"}""",
            """{"scheduling":{"deliveryAppointmentDate":"29 novembre"},"deliveryAcceptance":{"appointmentDate":"2026-11-30T10:30:00"}}""",
        )
        assertEquals("30/11/2026 10:30", o.appointment)
    }

    @Test fun `an iso day without a time is shown as a date, not as an appointment`() {
        val o = map("""{"referenceNumber":"RN1"}""", """{"deliveryAcceptance":{"appointmentDate":"2026-11-30"}}""")
        assertNull(o.appointment)
        assertNull(o.appointmentAtEpochMs)
        assertEquals(OrderMapper.formatDate("2026-11-30"), o.deliverySlot)
    }

    @Test fun `a car in the account delivers the order, dated that day without an appointment`() {
        val day = LocalDate.of(2026, 12, 20)
        val o = OrderMapper.map(obj("""{"referenceNumber":"RN1","orderStatus":"BOOKED"}"""), obj("""{"tasks":{}}"""), 0L, local = LocalSignals(inAccountSince = day))
        assertEquals(true, o.delivered)
        assertEquals(false, o.awaitingDelivery)
        assertEquals(OrderMapper.formatDate("2026-12-20"), o.steps.last().date)
        assertEquals(true, o.steps.last().done)
        assertEquals(day, o.inAccountSince)
        assertEquals(setOf("order", "details"), o.raw.keys)
    }

    @Test fun `tesla's delivered status also closes the delivery step`() {
        val o = map("""{"referenceNumber":"RN1","orderStatus":"DELIVERED"}""", "{}")
        assertEquals(true, o.delivered)
        assertEquals(true, o.steps.last().done)
        assertNull(o.steps.last().date)
    }

    @Test fun `no appointment anywhere leaves the step open`() {
        val o = map("""{"referenceNumber":"RN1"}""", """{"scheduling":{"deliveryAppointmentDate":""}}""")
        assertNull(o.appointment)
        assertEquals(false, o.steps.last().done)
    }

    @Test fun `a utc appointment is shown in local time`() {
        val shown = OrderMapper.formatAppointment("2026-11-30T09:30:00Z")
        // Device time zone dependent, but always the same shape.
        assertEquals(true, Regex("30/11/2026 \\d{2}:30|01/12/2026 \\d{2}:30|30/11/2026 \\d{2}:\\d{2}").matches(shown))
    }

    @Test fun `an unparseable appointment is kept as is and has no instant`() {
        assertEquals("bientôt", OrderMapper.formatAppointment("bientôt"))
        assertNull(OrderMapper.appointmentInstant("bientôt"))
    }

    @Test fun `a utc appointment gives its exact instant`() {
        assertEquals(1_796_031_000_000L, OrderMapper.appointmentInstant("2026-11-30T09:30:00Z"))
    }

    @Test fun `visible option codes are normalised and leave out the model markers`() {
        val o = map("""{"referenceNumber":"RN1","mktOptions":"${'$'}W38A, MDLY,pbsb,${'$'}W38A,APBS"}""", "{}")
        assertEquals(listOf("APBS", "PBSB", "W38A"), o.visibleOptionCodes)
    }
}
