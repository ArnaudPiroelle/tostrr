package app.tostrr.domain.notification

/**
 * Which notifications are posted: all of them, except the [disabled] kinds; and what the ongoing progress notification
 * follows.
 */
data class NotificationSettings(
    val disabled: Set<NotificationKind> = emptySet(),
    val liveUpdateMode: LiveUpdateMode = LiveUpdateMode.ORDER,
) {
    fun isEnabled(kind: NotificationKind) = kind !in disabled

    fun with(kind: NotificationKind, enabled: Boolean) = copy(disabled = if (enabled) disabled - kind else disabled + kind)
}
