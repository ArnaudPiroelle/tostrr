package app.tostrr.data.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import app.tostrr.data.R
import app.tostrr.domain.notification.LiveUpdate
import app.tostrr.domain.order.StepKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class LiveUpdateNotifierTest {
    private val context = RuntimeEnvironment.getApplication()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val notifier = LiveUpdateNotifier(context)

    @Before fun setUp() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        // The notification opens whatever the launcher opens, which the library alone doesn't have.
        val launcher = ComponentName(context.packageName, "Launcher")
        shadowOf(context.packageManager).apply {
            addActivityIfNotPresent(launcher)
            addIntentFilterForActivity(launcher, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
        }
    }

    private val posted get() = shadowOf(manager).allNotifications
    private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()
    private fun Notification.text() = extras.getCharSequence(Notification.EXTRA_TEXT).toString()

    private val steps = LiveUpdate.Steps("RN1", "Model 3", StepKind.entries, 3, StepKind.DOCUMENTS_SENT)

    @Test fun `the steps show the next one, as an ongoing notification with its progress`() {
        notifier.publish(listOf(steps))

        val notification = posted.single()
        assertEquals("Next step: Documents sent", notification.title())
        assertEquals(R.drawable.ic_stat_car, notification.smallIcon.resId)
        assertEquals("Model 3 · Order RN1", notification.text())
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        // Order placed at the start, delivery at the end, the steps between as points: filled up to the third step.
        assertEquals(200, notification.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(500, notification.extras.getInt(Notification.EXTRA_PROGRESS_MAX))
    }

    @Test fun `the ship says where it heads, when it arrives and how many others may carry the car`() {
        notifier.publish(
            listOf(LiveUpdate.Transport("RN1", "Model 3", "GLOVIS LIGHTHOUSE", "ZEEBRUGGE", LocalDate.of(2026, 12, 2), false, 3, 2.5, 0.62, 1)),
        )

        val notification = posted.single()
        assertEquals("Glovis Lighthouse heading for Zeebrugge", notification.title())
        assertEquals("Arrival on Dec 2 · 1 other ship may carry it", notification.text())
        assertEquals(R.drawable.ic_stat_ship, notification.smallIcon.resId)
        // Three legs of the same length, the ship halfway through the last one.
        assertEquals(250, notification.extras.getInt(Notification.EXTRA_PROGRESS))
        assertEquals(300, notification.extras.getInt(Notification.EXTRA_PROGRESS_MAX))
    }

    @Test fun `the delivery week counts the days down`() {
        notifier.publish(listOf(LiveUpdate.Delivery("RN1", "Model 3", 2, null, "04/12/2026 10:00", "Tesla Paris-Ouest")))

        val notification = posted.single()
        assertEquals("Delivery in 2 days", notification.title())
        assertEquals(R.drawable.ic_stat_key, notification.smallIcon.resId)
        assertEquals("04/12/2026 10:00 · Tesla Paris-Ouest", notification.text())
        assertEquals("D-2", notification.extras.getString("android.shortCriticalText"))
        // A countdown in words: no progress bar.
        assertEquals(0, notification.extras.getInt(Notification.EXTRA_PROGRESS_MAX))
    }

    @Test fun `an order no longer followed loses its notification, and an update replaces it`() {
        notifier.publish(listOf(steps, steps.copy(reference = "RN2")))
        assertEquals(2, manager.activeNotifications.size)

        notifier.publish(listOf(steps.copy(reached = 4, next = StepKind.REGISTERED)))
        assertEquals(listOf("Next step: Vehicle registered"), manager.activeNotifications.map { it.notification.title() })

        notifier.publish(emptyList())
        assertTrue(manager.activeNotifications.isEmpty())
    }

    @Test fun `before Android 16 there is nothing to allow`() {
        notifier.recheckPromotion()
        assertTrue(notifier.promotionAllowed.value)
    }
}
