package app.tostrr.domain.notification

import app.tostrr.domain.order.Order
import app.tostrr.domain.order.OrderStep
import app.tostrr.domain.order.StepKind
import app.tostrr.domain.shipping.GeoPosition
import app.tostrr.domain.shipping.Ship
import app.tostrr.domain.shipping.ShipSnapshot
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class LiveUpdatesTest {
    private val paris = ZoneId.of("Europe/Paris")
    private val now = ZonedDateTime.of(2026, 11, 30, 12, 0, 0, 0, paris).toInstant().toEpochMilli()

    private fun order(
        status: String = "BOOKED",
        vin: String? = "LRW3E7EU8VC052692",
        appointmentInDays: Long? = null,
        done: Int = 3,
    ) = Order(
        reference = "RN1", status = status, vin = vin, modelName = "Model 3", optionCodes = emptyList(), imageUrl = null,
        steps = StepKind.entries.mapIndexed { i, kind -> OrderStep(kind, null, i < done) },
        deliveryCenter = "Tesla Paris-Ouest", deliveryWindow = null, deliverySlot = null,
        appointment = appointmentInDays?.let { "rendez-vous" }, etaToDeliveryCenter = null, expectedRegistration = null,
        fetchedAtEpochMs = 0L, raw = JsonObject(emptyMap()),
        appointmentAtEpochMs = appointmentInDays?.let { now + it * 86_400_000L },
    )

    private fun ship(name: String, atBerth: Boolean = false) = Ship(
        name = name, route = listOf("NANGANG", "SINGAPORE", "MAURITIUS", "ZEEBRUGGE"), nextPort = "ZEEBRUGGE",
        eta = LocalDate.of(2026, 12, 2), position = GeoPosition(29.8, -18.3), headingDeg = null,
        vinBlocks = listOf("052"), done = false, atBerth = atBerth,
    )

    private val snapshot = ShipSnapshot(0L, listOf(ship("GLOVIS LIGHTHOUSE"), ship("CMA CGM MONACO")))

    private fun of(order: Order, mode: LiveUpdateMode, snapshot: ShipSnapshot? = this.snapshot) =
        LiveUpdates.of(order, snapshot, mode, now, paris)

    @Test fun `the order mode follows the steps, the next one ahead`() {
        val update = of(order(done = 3), LiveUpdateMode.ORDER) as LiveUpdate.Steps
        assertEquals(StepKind.entries, update.steps)
        assertEquals(3, update.reached)
        assertEquals(StepKind.DOCUMENTS_SENT, update.next)
    }

    @Test fun `the transport mode follows the first candidate ship, and says how many others there are`() {
        val update = of(order(), LiveUpdateMode.TRANSPORT) as LiveUpdate.Transport
        assertEquals("GLOVIS LIGHTHOUSE", update.ship)
        assertEquals("ZEEBRUGGE", update.nextPort)
        assertEquals(1, update.otherShips)
        assertEquals(0.85, update.progress!!, 0.05)
        assertEquals(3, update.legs)
        assertEquals(2.7, update.legsSailed!!, 0.1)
    }

    @Test fun `the transport mode shows nothing without a ship`() {
        assertNull(of(order(), LiveUpdateMode.TRANSPORT, snapshot = null))
        assertNull(of(order(vin = null), LiveUpdateMode.TRANSPORT))
    }

    @Test fun `the delivery week starts seven days before the appointment`() {
        assertEquals(
            LiveUpdate.Delivery("RN1", "Model 3", 3, now + 3 * 86_400_000L, "rendez-vous", "Tesla Paris-Ouest"),
            of(order(appointmentInDays = 3), LiveUpdateMode.DELIVERY_WEEK),
        )
        assertEquals(7, (of(order(appointmentInDays = 7), LiveUpdateMode.DELIVERY_WEEK) as LiveUpdate.Delivery).daysLeft)
        assertNull(of(order(appointmentInDays = 8), LiveUpdateMode.DELIVERY_WEEK))
        assertNull(of(order(appointmentInDays = -1), LiveUpdateMode.DELIVERY_WEEK))
        assertNull(of(order(), LiveUpdateMode.DELIVERY_WEEK))
    }

    @Test fun `auto takes the delivery week, else the ship, else the steps`() {
        assertTrue(of(order(appointmentInDays = 2), LiveUpdateMode.AUTO) is LiveUpdate.Delivery)
        assertTrue(of(order(appointmentInDays = 20), LiveUpdateMode.AUTO) is LiveUpdate.Transport)
        assertTrue(of(order(), LiveUpdateMode.AUTO, snapshot = null) is LiveUpdate.Steps)
    }

    @Test fun `nothing once the order is delivered or cancelled`() {
        LiveUpdateMode.entries.forEach { mode ->
            assertNull(of(order(status = "DELIVERED", appointmentInDays = 0), mode))
            assertNull(of(order(status = "CANCELLED", appointmentInDays = 0), mode))
        }
    }

    @Test fun `nothing at all while turned off`() {
        val orders = listOf(order())
        assertEquals(1, LiveUpdates.of(orders, snapshot, NotificationSettings(), now, paris).size)
        assertEquals(emptyList<LiveUpdate>(), LiveUpdates.of(orders, snapshot, NotificationSettings(setOf(NotificationKind.LIVE_UPDATE)), now, paris))
    }

    @Test fun `auto leaves the ship once it has arrived, for the steps until the delivery week`() {
        val arrived = ShipSnapshot(0L, listOf(ship("GLOVIS LIGHTHOUSE", atBerth = true)))
        assertTrue(of(order(), LiveUpdateMode.AUTO, snapshot = arrived) is LiveUpdate.Steps)
        assertTrue(of(order(appointmentInDays = 20), LiveUpdateMode.AUTO, snapshot = arrived) is LiveUpdate.Steps)
        assertTrue(of(order(appointmentInDays = 5), LiveUpdateMode.AUTO, snapshot = arrived) is LiveUpdate.Delivery)
        // The transport mode still follows it.
        assertTrue(of(order(), LiveUpdateMode.TRANSPORT, snapshot = arrived) is LiveUpdate.Transport)
    }

    @Test fun `a call at a port on the way keeps the ship`() {
        val onTheWay = ShipSnapshot(0L, listOf(ship("GLOVIS LIGHTHOUSE").copy(nextPort = "MAURITIUS", atBerth = true)))
        assertTrue(of(order(), LiveUpdateMode.AUTO, snapshot = onTheWay) is LiveUpdate.Transport)
    }
}
