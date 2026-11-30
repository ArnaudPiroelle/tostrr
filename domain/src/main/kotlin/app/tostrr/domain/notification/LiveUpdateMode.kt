package app.tostrr.domain.notification

/** What the ongoing progress notification (a Live Update from Android 16) follows. */
enum class LiveUpdateMode {
    /** The whole order, step by step, until the delivery. */
    ORDER,

    /** The ship that may carry the car, while there is one; nothing otherwise. */
    TRANSPORT,

    /** A countdown in the last [LiveUpdates.DELIVERY_WEEK_DAYS] days before a confirmed appointment; nothing otherwise. */
    DELIVERY_WEEK,

    /**
     * The countdown to the delivery in its last week; else the ship while it sails (no longer once it has arrived, in
     * port at the end of its route); else the order's steps.
     */
    AUTO,
}
