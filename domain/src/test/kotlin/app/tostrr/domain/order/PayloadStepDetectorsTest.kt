package app.tostrr.domain.order

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PayloadStepDetectorsTest {
    private fun tasks(json: String) = Json.parseToJsonElement(json).jsonObject
    private val noOrder = tasks("{}")

    @Test fun `empty tasks mean nothing is done`() {
        val t = tasks("{}")
        assertFalse(PayloadStepDetectors.DocumentsSent.isDone(noOrder, t))
        assertFalse(PayloadStepDetectors.VehicleRegistered.isDone(noOrder, t))
    }

    @Test fun `current real shape is not done`() {
        val t = tasks("""{"registration":{"regData":{"reggieLicensePlate":"","regDetails":{}},"status":null,"agreementsStatus":null}}""")
        assertFalse(PayloadStepDetectors.DocumentsSent.isDone(noOrder, t))
        assertFalse(PayloadStepDetectors.VehicleRegistered.isDone(noOrder, t))
    }

    @Test fun `pending proof alert means documents sent but not registered`() {
        val t = tasks("""{"registration":{"alertStatuses":{"registration":"proof_of_reg_pending"}}}""")
        assertTrue(PayloadStepDetectors.DocumentsSent.isDone(noOrder, t))
        assertFalse(PayloadStepDetectors.VehicleRegistered.isDone(noOrder, t))
    }

    @Test fun `other alert value is ignored`() {
        val t = tasks("""{"registration":{"regData":{"regAlerts":{"regDelivery":"SOMETHING_ELSE"}}}}""")
        assertFalse(PayloadStepDetectors.DocumentsSent.isDone(noOrder, t))
    }

    @Test fun `pending appointment alert means documents sent but not registered`() {
        val t = tasks("""{"deliveryDetails":{"regData":{"regAlerts":{"registration":"appt_pending"}}}}""")
        assertTrue(PayloadStepDetectors.DocumentsSent.isDone(noOrder, t))
        assertFalse(PayloadStepDetectors.VehicleRegistered.isDone(noOrder, t))
    }

    @Test fun `complete alert means registered without a plate`() {
        val t = tasks("""{"registration":{"alertStatuses":{"regDelivery":"Complete"}}}""")
        assertTrue(PayloadStepDetectors.VehicleRegistered.isDone(noOrder, t))
        assertTrue(PayloadStepDetectors.DocumentsSent.isDone(noOrder, t))
    }

    @Test fun `plate means registered, the papers being left to the mapper`() {
        val t = tasks("""{"deliveryDetails":{"regData":{"reggieLicensePlate":"AB-123-CD"}}}""")
        assertTrue(PayloadStepDetectors.VehicleRegistered.isDone(noOrder, t))
        assertFalse(PayloadStepDetectors.DocumentsSent.isDone(noOrder, t))
    }

    @Test fun `the registration complete flag means registered, as a boolean or a string`() {
        assertTrue(PayloadStepDetectors.VehicleRegistered.isDone(noOrder, tasks("""{"registration":{"regData":{"isRegComplete":true}}}""")))
        assertTrue(PayloadStepDetectors.VehicleRegistered.isDone(noOrder, tasks("""{"registration":{"isRegComplete":"true"}}""")))
        assertFalse(PayloadStepDetectors.VehicleRegistered.isDone(noOrder, tasks("""{"registration":{"isRegComplete":false}}""")))
    }

    @Test fun `pre-delivery validation complete means registered`() {
        val t = tasks("""{"registration":{"regData":{"reggieRegistrationStatus":" Pre-Delivery Validation Complete "}}}""")
        assertTrue(PayloadStepDetectors.VehicleRegistered.isDone(noOrder, t))
    }

    @Test fun `plate in the registration's order details counts`() {
        val t = tasks("""{"registration":{"orderDetails":{"licensePlate":"AB-123-CD"}}}""")
        assertTrue(PayloadStepDetectors.VehicleRegistered.isDone(noOrder, t))
    }

    @Test fun `plate in the registration task's details counts`() {
        val t = tasks("""{"registrationDetails":{"plateDetails":{"licensePlateNumber":"AB-123-CD"}}}""")
        assertTrue(PayloadStepDetectors.VehicleRegistered.isDone(noOrder, t))
    }

    @Test fun `mailed papers and a pending review mean documents sent`() {
        for (alert in listOf("DOCS_MAILED", "REVIEW_PENDING")) {
            val t = tasks("""{"registration":{"alertStatuses":{"registration":"$alert"}}}""")
            assertTrue(alert, PayloadStepDetectors.DocumentsSent.isDone(noOrder, t))
            assertFalse(alert, PayloadStepDetectors.VehicleRegistered.isDone(noOrder, t))
        }
        assertFalse(PayloadStepDetectors.DocumentsSent.isDone(noOrder, tasks("""{"registration":{"alertStatuses":{"registration":"PREPARE_DOCS"}}}""")))
    }

    @Test fun `plate in the final payment data counts`() {
        val t = tasks("""{"finalPayment":{"data":{"vehicleRegistration":{"licenseNumber":"AB-123-CD"}}}}""")
        assertTrue(PayloadStepDetectors.VehicleRegistered.isDone(noOrder, t))
    }

    @Test fun `mapper uses the injected detectors`() {
        val always = StepDetector { _, _ -> true }
        val order = OrderMapper.map(tasks("""{"referenceNumber":"RN1","vin":"LRWYGCEK1TC000101"}"""), tasks("{}"), 0L, StepDetectors(always, always, always))
        assertTrue(order.steps.first { it.kind == StepKind.DOCUMENTS_SENT }.done)
        assertTrue(order.steps.first { it.kind == StepKind.REGISTERED }.done)
    }

    @Test fun `a parts catalogue found makes the car built from that day, whatever the payload says`() {
        val never = StepDetector { _, _ -> false }
        val since = LocalDate.of(2026, 11, 12)
        val order = OrderMapper.map(
            tasks("""{"referenceNumber":"RN1"}"""), tasks("{}"), 0L, StepDetectors(never, never, never),
            local = LocalSignals(partsCatalogSince = since),
        )
        val built = order.steps.first { it.kind == StepKind.BUILT }
        assertTrue(built.done)
        assertEquals(since.format(LocalDateFormats.date()), built.date)
        assertEquals(LocalSignals(since), order.local)
        assertEquals(setOf("order", "details"), order.raw.keys)
    }

    @Test fun `without local signals the built step has no date`() {
        val order = OrderMapper.map(tasks("""{"referenceNumber":"RN1"}"""), tasks("{}"), 0L)
        assertNull(order.steps.first { it.kind == StepKind.BUILT }.date)
    }

    @Test fun `no gate and placeholder odometer means not built`() {
        assertFalse(PayloadStepDetectors.CarBuilt.isDone(noOrder, tasks("""{"registration":{"orderDetails":{"vehicleOdometer":30}}}""")))
        assertFalse(PayloadStepDetectors.CarBuilt.isDone(noOrder, tasks("{}")))
    }

    @Test fun `no gate and a real odometer means built`() {
        assertTrue(PayloadStepDetectors.CarBuilt.isDone(noOrder, tasks("""{"registration":{"orderDetails":{"vehicleOdometer":"12.4"}}}""")))
    }

    @Test fun `factory gate not blocking means built even without odometer`() {
        val t = tasks("""{"finalPayment":{"data":{"deliveryReadiness":{"formattedGates":{"FACTORY_GATE":{"isBlocker":false}}}}}}""")
        assertTrue(PayloadStepDetectors.CarBuilt.isDone(noOrder, t))
    }

    @Test fun `factory gate blocking beats the odometer`() {
        val t = tasks("""{"deliveryAcceptance":{"gates":[{"gateName":"FACTORY_GATE","isBlocker":true}]},"registration":{"orderDetails":{"vehicleOdometer":50}}}""")
        assertFalse(PayloadStepDetectors.CarBuilt.isDone(noOrder, t))
    }

    @Test fun `factory gate is also found by gate type or name`() {
        val byType = tasks("""{"deliveryAcceptance":{"gates":[{"gateType":"FACTORY_GATE","isBlocker":false}]}}""")
        val byName = tasks("""{"finalPayment":{"data":{"deliveryReadiness":{"gates":[{"name":"factory_gate","isBlocker":false}]}}}}""")
        assertTrue(PayloadStepDetectors.CarBuilt.isDone(noOrder, byType))
        assertTrue(PayloadStepDetectors.CarBuilt.isDone(noOrder, byName))
    }

    @Test fun `gates keyed by name are read`() {
        val t = tasks("""{"finalPayment":{"data":{"deliveryReadinessDetail":{"gates":{"factory_gate":{"isBlocker":false}}}}}}""")
        assertTrue(PayloadStepDetectors.CarBuilt.isDone(noOrder, t))
    }
}
