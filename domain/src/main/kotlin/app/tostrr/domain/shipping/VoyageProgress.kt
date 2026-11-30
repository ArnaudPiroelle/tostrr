package app.tostrr.domain.shipping

/**
 * How far a ship is on its whole route, and on the leg it sails between two ports. The tracking site's own figure covers
 * now the one, now the other, so both are worked out from where the ship is.
 */
object VoyageProgress {
    /**
     * The share of [ship]'s route sailed (0 to 1), from its first port to its last: the legs before its next port,
     * weighed by their lanes' lengths, and its share of the one it is on. Null when its next port or its position isn't
     * known.
     */
    fun of(ship: Ship): Double? {
        val route = knownRoute(ship)
        val next = nextPort(ship, route)
        if (next < 0 || route.size < 2) return null
        if (next == 0) return 0.0
        val leg = leg(ship) ?: return null
        val lengths = route.zipWithNext { from, to -> SeaLanes.length(from, to) }
        return (lengths.take(next - 1).sum() + leg * lengths[next - 1]) / lengths.sum()
    }

    /**
     * The share of the leg to its next port [ship] has sailed (0 to 1): how far it is from the port before against how
     * far it is from the next one. Null when either port or its position isn't known.
     */
    fun leg(ship: Ship): Double? {
        val route = knownRoute(ship)
        val next = nextPort(ship, route)
        if (next < 1) return null
        val position = ship.position ?: return if (ship.atBerth) 1.0 else null
        val sailed = SeaLanes.arc(SeaLanes.ports.getValue(route[next - 1]), position)
        val ahead = SeaLanes.arc(position, SeaLanes.ports.getValue(route[next]))
        return if (sailed + ahead == 0.0) 1.0 else sailed / (sailed + ahead)
    }

    /** How many legs [ship]'s route has between the ports we can place: one fewer than its ports. */
    fun legs(ship: Ship): Int = (knownRoute(ship).size - 1).coerceAtLeast(0)

    /**
     * How many legs [ship] has sailed, every leg counting the same whatever its length: those before its next port, plus
     * its share of the one it is on ([leg]). Null when its next port or its position isn't known.
     */
    fun legsSailed(ship: Ship): Double? {
        val route = knownRoute(ship)
        val next = nextPort(ship, route)
        if (next < 0 || route.size < 2) return null
        if (next == 0) return 0.0
        return leg(ship)?.let { next - 1 + it }
    }

    private fun knownRoute(ship: Ship) = ship.route.map { it.uppercase() }.filter { it in SeaLanes.ports }

    private fun nextPort(ship: Ship, route: List<String>) = route.indexOf(ship.nextPort?.uppercase())
}
