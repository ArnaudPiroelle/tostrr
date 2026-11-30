package app.tostrr.domain.notification

import kotlinx.coroutines.flow.StateFlow

/** Shows the ongoing progress notifications. */
interface LiveUpdatePublisher {
    /**
     * Whether Android lets them be promoted to Live Updates (status bar chip, lock screen, and on some phones the pill
     * around the camera). False only where Live Updates exist (Android 16) and the user, or the phone's maker by default,
     * turned them off for the app.
     */
    val promotionAllowed: StateFlow<Boolean>

    /** Posts or updates one notification per update, and takes away those of the orders no longer in [updates]. */
    fun publish(updates: List<LiveUpdate>)

    /**
     * Reads [promotionAllowed] again, the user having maybe changed it in the system settings; once it is allowed again,
     * posts the notifications again, since Android only promotes a notification when it is posted.
     */
    fun recheckPromotion()
}
