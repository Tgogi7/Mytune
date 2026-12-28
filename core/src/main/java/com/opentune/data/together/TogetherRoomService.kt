package com.opentune.data.together

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.opentune.i18n.Tr

/**
 * Keeps a room alive with the screen off. A listening session is nothing but
 * an open connection to public relays, and once the app's window is gone the
 * system sees no reason to keep the process around: the phone falls out of
 * the room, and coming back means joining again, without the conversation.
 *
 * So while a room runs, this service stands in front of it — a foreground
 * service is what the system (and MIUI's own killer) treats as "in use" —
 * and holds a wake lock and a Wi-Fi lock, so the relays' heartbeats keep
 * flowing while the screen is dark. The call service
 * ([TogetherCallService]) does the same for the microphone; this one is the
 * room itself, and goes as soon as the room is left.
 *
 * The service holds no state of its own: the room lives in [Together], this
 * only keeps the phone listening. The notification says so, with the way
 * out on it.
 */
class TogetherRoomService : Service() {

    private var wake: PowerManager.WakeLock? = null
    private var wifi: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Started with startForegroundService, which expects a foreground
        // start within seconds whatever happens: shown first, decided after.
        show()
        if (intent?.action == ACTION_LEAVE) Together.leave()
        if (Together.room.value == null) { stopSelf(); return START_NOT_STICKY }
        hold()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        wake?.let { if (it.isHeld) it.release() }
        wifi?.let { if (it.isHeld) it.release() }
        wake = null
        wifi = null
        super.onDestroy()
    }

    private fun show() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, Tr.t("Listening together"), NotificationManager.IMPORTANCE_LOW))
        }
        val open = packageManager.getLaunchIntentForPackage(packageName)
        val content = PendingIntent.getActivity(
            this, 0, open ?: Intent(),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val room = Together.room.value
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(com.opentune.core.R.drawable.ic_stat_opentune)
            .setContentTitle(Tr.t("In the room's jam"))
            .setContentText(
                Tr.t(if (room?.hosting == true) "The room keeps going with the screen off" else "Still listening together, screen off or on")
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(content)
            .addAction(
                NotificationCompat.Action(
                    0, Tr.t("Leave the room"),
                    PendingIntent.getService(
                        this, 1, Intent(this, TogetherRoomService::class.java).setAction(ACTION_LEAVE),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            )
            .build()
        ServiceCompat.startForeground(this, ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    /** The CPU, and with it the relays, and the Wi-Fi they ride on. */
    private fun hold() {
        if (wake?.isHeld != true) {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "opentune:together-room").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
        if (wifi?.isHeld != true) {
            // The Wi-Fi stays on while the room does, but not at full power: the
            // high-performance mode kept the radio from ever resting between the
            // room's small messages, and that is a large part of what a jam used
            // to cost. Low latency (29+) is held only while the screen is on, which
            // is when anyone is pressing buttons; otherwise the plain lock, which
            // lets the radio doze between messages and wakes it for each one.
            @Suppress("DEPRECATION")
            val mode = if (android.os.Build.VERSION.SDK_INT >= 29) WifiManager.WIFI_MODE_FULL_LOW_LATENCY else WifiManager.WIFI_MODE_FULL
            val wm = getSystemService(WIFI_SERVICE) as? WifiManager
            wifi = wm?.createWifiLock(mode, "opentune:together-room")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    companion object {
        private const val CHANNEL = "together-room"
        private const val ID = 43
        private const val ACTION_LEAVE = "leave"

        /** Started while the app is on screen (the room is joined from it), which is when Android allows it. */
        fun start(context: Context?) {
            context ?: return
            runCatching { context.startForegroundService(Intent(context, TogetherRoomService::class.java)) }
        }

        fun stop(context: Context?) {
            context ?: return
            runCatching { context.stopService(Intent(context, TogetherRoomService::class.java)) }
        }
    }
}
