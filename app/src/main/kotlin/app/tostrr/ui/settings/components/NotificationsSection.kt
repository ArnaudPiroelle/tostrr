package app.tostrr.ui.settings.components

import androidx.annotation.StringRes
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.tostrr.R
import app.tostrr.domain.notification.LiveUpdateMode
import app.tostrr.domain.notification.NotificationKind
import app.tostrr.domain.notification.NotificationSettings
import app.tostrr.ui.theme.TostrrColors

@Composable
internal fun NotificationsSection(
    notifications: NotificationSettings,
    onChange: (NotificationKind, Boolean) -> Unit,
    onLiveUpdateModeChange: (LiveUpdateMode) -> Unit,
    liveUpdatePromotionAllowed: Boolean = true,
    onAllowLiveUpdates: () -> Unit = {},
) {
    SettingsSection(stringResource(R.string.settings_notifications_section)) {
        NotificationKind.entries.forEachIndexed { index, kind ->
            if (index > 0) HorizontalDivider(color = TostrrColors.Border)
            SwitchRow(
                title = stringResource(kind.titleRes),
                summary = stringResource(kind.summaryRes),
                checked = notifications.isEnabled(kind),
                onCheckedChange = { onChange(kind, it) },
            )
            if (kind == NotificationKind.LIVE_UPDATE) {
                if (notifications.isEnabled(kind) && !liveUpdatePromotionAllowed) LiveUpdateBlockedRow(onAllowLiveUpdates)
                HorizontalDivider(color = TostrrColors.Border)
                // Always shown, so the screen doesn't change shape; only usable while the live update is on.
                val labels = LiveUpdateMode.entries.associateWith { stringResource(it.labelRes) }
                ChoiceRow(
                    title = stringResource(R.string.settings_live_update_mode),
                    summary = stringResource(R.string.settings_live_update_mode_summary),
                    selected = notifications.liveUpdateMode,
                    options = LiveUpdateMode.entries,
                    label = labels::getValue,
                    enabled = notifications.isEnabled(NotificationKind.LIVE_UPDATE),
                    onSelect = onLiveUpdateModeChange,
                )
            }
        }
    }
}

@get:StringRes
private val LiveUpdateMode.labelRes: Int
    get() = when (this) {
        LiveUpdateMode.ORDER -> R.string.settings_live_update_mode_order
        LiveUpdateMode.TRANSPORT -> R.string.settings_live_update_mode_transport
        LiveUpdateMode.DELIVERY_WEEK -> R.string.settings_live_update_mode_delivery_week
        LiveUpdateMode.AUTO -> R.string.settings_live_update_mode_auto
    }

@get:StringRes
private val NotificationKind.titleRes: Int
    get() = when (this) {
        NotificationKind.PROGRESS -> R.string.settings_notifications_progress
        NotificationKind.LIVE_UPDATE -> R.string.settings_notifications_live
        NotificationKind.ALERTS -> R.string.settings_notifications_alerts
        NotificationKind.REMINDERS -> R.string.settings_notifications_reminders
        NotificationKind.SHIPPING -> R.string.settings_notifications_shipping
        NotificationKind.MINOR_UPDATES -> R.string.settings_notifications_minor
        NotificationKind.DIGEST -> R.string.settings_notifications_digest
        NotificationKind.SYNC_PROBLEMS -> R.string.settings_notifications_sync
    }

@get:StringRes
private val NotificationKind.summaryRes: Int
    get() = when (this) {
        NotificationKind.PROGRESS -> R.string.settings_notifications_progress_summary
        NotificationKind.LIVE_UPDATE -> R.string.settings_notifications_live_summary
        NotificationKind.ALERTS -> R.string.settings_notifications_alerts_summary
        NotificationKind.REMINDERS -> R.string.settings_notifications_reminders_summary
        NotificationKind.SHIPPING -> R.string.settings_notifications_shipping_summary
        NotificationKind.MINOR_UPDATES -> R.string.settings_notifications_minor_summary
        NotificationKind.DIGEST -> R.string.settings_notifications_digest_summary
        NotificationKind.SYNC_PROBLEMS -> R.string.settings_notifications_sync_summary
    }
