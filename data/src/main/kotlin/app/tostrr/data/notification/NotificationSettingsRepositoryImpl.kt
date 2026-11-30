package app.tostrr.data.notification

import android.content.Context
import app.tostrr.domain.notification.LiveUpdateMode
import app.tostrr.domain.notification.NotificationKind
import app.tostrr.domain.notification.NotificationSettings
import app.tostrr.domain.notification.NotificationSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.annotation.Single

/**
 * Keeps the turned-off kinds and the live update mode in shared preferences, next to the other settings; the defaults
 * (all on, the order's steps) are stored as nothing at all.
 */
@Single
class NotificationSettingsRepositoryImpl(context: Context) : NotificationSettingsRepository {
    private val prefs = context.getSharedPreferences("tostrr_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(
        NotificationSettings(
            disabled = prefs.getStringSet(KEY_DISABLED, emptySet()).orEmpty()
                .mapNotNull { name -> NotificationKind.entries.firstOrNull { it.name == name } }
                .toSet(),
            liveUpdateMode = prefs.getString(KEY_LIVE_UPDATE_MODE, null)
                ?.let { name -> LiveUpdateMode.entries.firstOrNull { it.name == name } }
                ?: LiveUpdateMode.ORDER,
        ),
    )
    override val settings: StateFlow<NotificationSettings> = _settings.asStateFlow()

    override fun save(settings: NotificationSettings) {
        _settings.value = settings
        prefs.edit().apply {
            if (settings.disabled.isEmpty()) remove(KEY_DISABLED)
            else putStringSet(KEY_DISABLED, settings.disabled.map { it.name }.toSet())
            if (settings.liveUpdateMode == LiveUpdateMode.ORDER) remove(KEY_LIVE_UPDATE_MODE)
            else putString(KEY_LIVE_UPDATE_MODE, settings.liveUpdateMode.name)
        }.apply()
    }

    private companion object {
        const val KEY_DISABLED = "notifications_disabled"
        const val KEY_LIVE_UPDATE_MODE = "live_update_mode"
    }
}
