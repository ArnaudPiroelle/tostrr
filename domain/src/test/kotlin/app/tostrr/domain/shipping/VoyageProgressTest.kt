package app.tostrr.domain.shipping

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoyageProgressTest {
    private fun ship(nextPort: String?, position: GeoPosition?, atBerth: Boolean = false, route: List<String> = ROUTE) = Ship(
        name = "GLOVIS LIGHTHOUSE",
        route = route,
        nextPort = nextPort,
        eta = null,
        position = position,
        headingDeg = null,
        vinBlocks = emptyList(),
        done = false,
        atBerth = atBerth,
    )

    @Test fun `grows over the whole route, across the ports of call`() {
        // Glovis Lighthouse's positions, October to November 2026.
        val shares = listOf(
            ship("SINGAPORE", GeoPosition(15.8, 113.9)),
            ship("MAURITIUS", GeoPosition(5.2, 94.0)),
            ship("MAURITIUS", GeoPosition(-16.6, 63.6)),
            ship("ZEEBRUGGE", GeoPosition(-20.2, 56.5)),
            ship("ZEEBRUGGE", GeoPosition(-18.6, 0.0)),
            ship("Zeebrugge", GeoPosition(29.8, -18.3)),
        ).map { VoyageProgress.of(it)!! }
        assertEquals(shares.sorted(), shares)
        assertEquals(0.09, shares.first(), 0.05)
        assertEquals(0.85, shares.last(), 0.05)
    }

    @Test fun `a leg starts again from zero at its port of call, the whole route doesn't`() {
        val arriving = ship("MAURITIUS", GeoPosition(-19.5, 57.6))
        val leaving = ship("ZEEBRUGGE", GeoPosition(-20.2, 56.5))
        assertTrue(VoyageProgress.leg(arriving)!! > 0.95)
        assertTrue(VoyageProgress.leg(leaving)!! < 0.05)
        assertTrue(VoyageProgress.of(leaving)!! >= VoyageProgress.of(arriving)!!)
        assertEquals(0.77, VoyageProgress.leg(ship("ZEEBRUGGE", GeoPosition(29.8, -18.3)))!!, 0.01)
    }

    @Test fun `runs from the first port to the last`() {
        assertEquals(0.0, VoyageProgress.of(ship("NANGANG", SeaLanes.ports.getValue("NANGANG"), atBerth = true))!!, 0.0)
        assertEquals(0.0, VoyageProgress.of(ship("SINGAPORE", SeaLanes.ports.getValue("NANGANG")))!!, 1e-6)
        assertEquals(1.0, VoyageProgress.of(ship("ZEEBRUGGE", SeaLanes.ports.getValue("ZEEBRUGGE"), atBerth = true))!!, 1e-6)
    }

    @Test fun `a ship said to be in port without a position has sailed up to it`() {
        val share = VoyageProgress.of(ship("MAURITIUS", null, atBerth = true))!!
        assertTrue(share in 0.3..0.5)
    }

    @Test fun `a port it can't place is skipped`() {
        val position = GeoPosition(-18.6, 0.0)
        assertEquals(
            VoyageProgress.of(ship("ZEEBRUGGE", position)),
            VoyageProgress.of(ship("ZEEBRUGGE", position, route = listOf("NANGANG", "SINGAPORE", "ATLANTIS", "MAURITIUS", "ZEEBRUGGE"))),
        )
    }

    @Test fun `no leg before the first port, or without the next one or the position`() {
        assertNull(VoyageProgress.leg(ship("NANGANG", SeaLanes.ports.getValue("NANGANG"))))
        assertNull(VoyageProgress.leg(ship(null, GeoPosition(0.0, 80.0))))
        assertNull(VoyageProgress.leg(ship("ZEEBRUGGE", null)))
    }

    @Test fun `unknown without the next port or the position`() {
        assertNull(VoyageProgress.of(ship(null, GeoPosition(0.0, 80.0))))
        assertNull(VoyageProgress.of(ship("ROTTERDAM", GeoPosition(0.0, 80.0))))
        assertNull(VoyageProgress.of(ship("ZEEBRUGGE", null)))
        assertNull(VoyageProgress.of(ship("ZEEBRUGGE", GeoPosition(0.0, 80.0), route = listOf("ZEEBRUGGE"))))
    }

    private companion object {
        val ROUTE = listOf("NANGANG", "SINGAPORE", "MAURITIUS", "ZEEBRUGGE")
    }

    @Test fun `legs count the same whatever their length`() {
        assertEquals(3, VoyageProgress.legs(ship("SINGAPORE", null)))
        // Just off Mauritius: two legs sailed, the long one to Zeebrugge barely begun.
        assertEquals(2.0, VoyageProgress.legsSailed(ship("ZEEBRUGGE", GeoPosition(-20.2, 56.5)))!!, 0.05)
        assertEquals(3.0, VoyageProgress.legsSailed(ship("ZEEBRUGGE", null, atBerth = true))!!, 0.0)
        assertEquals(0.0, VoyageProgress.legsSailed(ship("NANGANG", null))!!, 0.0)
        assertNull(VoyageProgress.legsSailed(ship("ZEEBRUGGE", null)))
        assertEquals(0, VoyageProgress.legs(ship("SINGAPORE", null, route = listOf("SINGAPORE"))))
    }
}
