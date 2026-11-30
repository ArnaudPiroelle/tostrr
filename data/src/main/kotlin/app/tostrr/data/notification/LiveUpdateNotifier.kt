package app.tostrr.data.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import app.tostrr.data.R
import app.tostrr.domain.notification.LiveUpdate
import app.tostrr.domain.notification.LiveUpdatePublisher
import app.tostrr.domain.shipping.portDisplayName
import app.tostrr.domain.shipping.shipDisplayName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.annotation.Single
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The ongoing progress notification of each order, in Android's progress style, asking to be promoted to a Live Update
 * (Android 16: shown on the lock screen and as a chip in the status bar). Older versions show it as an ongoing
 * notification with a progress bar. A tap opens the order.
 */
@Single
class LiveUpdateNotifier(private val context: Context) : LiveUpdatePublisher {

    private val _promotionAllowed = MutableStateFlow(canPromote())
    override val promotionAllowed: StateFlow<Boolean> = _promotionAllowed.asStateFlow()

    /** The last updates posted, to post again once promotion is allowed. */
    private var published: List<LiveUpdate> = emptyList()

    @Synchronized
    override fun publish(updates: List<LiveUpdate>) {
        published = updates
        _promotionAllowed.value = canPromote()
        val manager = NotificationManagerCompat.from(context)
        val shown = updates.map { id(it.reference) }.toSet()
        runCatching {
            manager.activeNotifications.filter { it.notification.channelId == CHANNEL_ID && it.id !in shown }.forEach { manager.cancel(it.id) }
        }
        if (updates.isEmpty() || !canNotify()) return
        ensureChannel()
        updates.forEach { runCatching { manager.notify(id(it.reference), build(it)) } }
    }

    @Synchronized
    override fun recheckPromotion() {
        val was = _promotionAllowed.value
        _promotionAllowed.value = canPromote()
        if (!was && _promotionAllowed.value) publish(published)
    }

    /** Before Android 16 there is nothing to allow: the notification is a plain ongoing one. */
    private fun canPromote(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA || NotificationManagerCompat.from(context).canPostPromotedNotifications()

    private fun build(update: LiveUpdate) = NotificationCompat.Builder(context, CHANNEL_ID)
        .apply {
            when (update) {
                is LiveUpdate.Steps -> steps(update)
                is LiveUpdate.Transport -> transport(update)
                is LiveUpdate.Delivery -> delivery(update)
            }
        }
        .setContentIntent(open(update.reference))
        .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setRequestPromotedOngoing(true)
        .build()

    private fun NotificationCompat.Builder.steps(update: LiveUpdate.Steps) {
        // A car in the status bar chip, and on the bar at the last step done.
        setSmallIcon(R.drawable.ic_stat_car)
        setContentTitle(update.next?.let { context.getString(R.string.live_steps_next, context.getString(it.labelRes)) } ?: context.getString(R.string.live_steps_all_done))
        setContentText(orderLine(update))
        setShortCriticalText(context.getString(R.string.live_steps_chip, update.reached, update.steps.size))
        // The steps as points on the bar, as the ship's ports of call: the first at its start, the last at its end, the
        // others in between (Android draws at most 4 points, which this fits for 6 steps). It fills up to the last step done.
        val gaps = (update.steps.size - 1).coerceAtLeast(1)
        setStyle(
            NotificationCompat.ProgressStyle()
                .setProgressSegments(List(gaps) { NotificationCompat.ProgressStyle.Segment(LEG) })
                .setProgressPoints((1 until gaps).map { NotificationCompat.ProgressStyle.Point(it * LEG) })
                .setProgressTrackerIcon(IconCompat.createWithResource(context, R.drawable.ic_stat_car))
                .setStyledByProgress(true)
                .setProgress((update.reached - 1).coerceIn(0, gaps) * LEG),
        )
    }

    private fun NotificationCompat.Builder.transport(update: LiveUpdate.Transport) {
        // A ship in the status bar chip, and on the bar where the ship stands.
        setSmallIcon(R.drawable.ic_stat_ship)
        val ship = shipDisplayName(update.ship)
        val port = update.nextPort?.let(::portDisplayName)
        setContentTitle(
            when {
                port == null -> ship
                update.atBerth -> context.getString(R.string.live_transport_in_port, ship, port)
                else -> context.getString(R.string.live_transport_heading, ship, port)
            },
        )
        setContentText(
            listOfNotNull(
                update.eta?.let { context.getString(R.string.live_transport_eta, it.format(dayMonth())) },
                update.otherShips.takeIf { it > 0 }?.let { context.resources.getQuantityString(R.plurals.live_transport_others, it, it) },
            ).joinToString(" · ").ifEmpty { orderLine(update) },
        )
        update.progress?.let { setShortCriticalText(context.getString(R.string.live_transport_chip, (it * 100).roundToInt())) }
        // One segment per leg, all the same length whatever the distance, and a point at each port of call on the way:
        // the bar moves on by a segment at each port. Android draws only the first 4 points, enough for 6 ports.
        val legs = update.legs.coerceAtLeast(1)
        val style = NotificationCompat.ProgressStyle()
            .setProgressSegments(List(legs) { NotificationCompat.ProgressStyle.Segment(LEG) })
            .setProgressPoints((1 until legs).map { NotificationCompat.ProgressStyle.Point(it * LEG) })
            .setProgressTrackerIcon(IconCompat.createWithResource(context, R.drawable.ic_stat_ship))
            .setStyledByProgress(true)
        val sailed = update.legsSailed
        if (sailed == null) style.setProgressIndeterminate(true) else style.setProgress((sailed * LEG).roundToInt())
        setStyle(style)
    }

    /** A countdown in words, no bar: the days left in the title and the chip, the hour in the chip on the day. */
    private fun NotificationCompat.Builder.delivery(update: LiveUpdate.Delivery) {
        // The keys to be handed over, in the status bar chip.
        setSmallIcon(R.drawable.ic_stat_key)
        val title = when (update.daysLeft) {
            0 -> context.getString(R.string.live_week_today)
            1 -> context.getString(R.string.live_week_tomorrow)
            else -> context.resources.getQuantityString(R.plurals.live_week_days, update.daysLeft, update.daysLeft)
        }
        val text = listOfNotNull(update.appointment, update.deliveryCenter).joinToString(" · ").ifEmpty { orderLine(update) }
        setContentTitle(title)
        setContentText(text)
        setStyle(NotificationCompat.BigTextStyle().bigText(text))
        val at = update.appointmentAtEpochMs
        setShortCriticalText(
            when {
                update.daysLeft > 0 -> context.getString(R.string.live_week_chip_days, update.daysLeft)
                at != null -> DateFormat.getTimeFormat(context).format(Date(at))
                else -> context.getString(R.string.live_week_chip_today)
            },
        )
    }

    private fun orderLine(update: LiveUpdate) = context.getString(R.string.live_order, update.modelName, update.reference)

    /** "2 Dec", "2 déc.": the day and the month, as the device's language writes them. */
    private fun dayMonth(): DateTimeFormatter {
        val locale = Locale.getDefault()
        return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
    }

    /** Opens the order: the launcher's activity reads the app's internal `tostrr://order/<reference>` link. */
    private fun open(reference: String): PendingIntent {
        val launch = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName))
            .setAction(Intent.ACTION_VIEW)
            .setData(Uri.parse("tostrr://order/$reference"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(context, id(reference), launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun id(reference: String) = ("live" + reference).hashCode()

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun ensureChannel() {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.channel_live), NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null) },
            )
        }
    }

    private companion object {
        const val CHANNEL_ID = "order_live"
        /** A leg's (or a step's) length on the bar: fine enough for the ship's share of it. */
        const val LEG = 100
    }
}
