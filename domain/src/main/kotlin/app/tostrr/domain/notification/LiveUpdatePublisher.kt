package app.tostrr.domain.notification

/** Shows the ongoing progress notifications. */
interface LiveUpdatePublisher {
    /** Posts or updates one notification per update, and takes away those of the orders no longer in [updates]. */
    fun publish(updates: List<LiveUpdate>)
}
