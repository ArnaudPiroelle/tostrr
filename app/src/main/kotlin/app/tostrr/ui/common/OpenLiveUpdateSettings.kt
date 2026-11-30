package app.tostrr.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

/**
 * The system screen that lets the app's notifications be promoted (Android 16); where a phone hasn't it, the app's
 * notification settings, where makers put their own switch (OnePlus: "Show Live Updates on Live Alerts").
 */
internal fun openLiveUpdateSettings(context: Context) {
    val promotion = Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
    val notifications = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    listOfNotNull(promotion.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA }, notifications).firstOrNull { intent ->
        try {
            context.startActivity(intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
