package com.opentune.data.together

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.opentune.i18n.Tr

/**
 * Keeps the room's call alive with the screen off. A foreground service of the
 * microphone kind is what Android 11 and later ask for before an app in the
 * background may keep recording: without it, the moment the screen goes dark the
 * system silences the microphone and the others stop hearing you. It also holds
 * a partial wake lock, so the CPU — and with it the microphone and the relays —
 * isn't put to sleep between songs.
 *
 * The service holds no state of its own: the call itself lives in [Together],
 * started when it starts and stopped when it ends or the room is left. The
 * notification says who's in it, with Mute and Leave on it.
 */
class TogetherCallService : Service() {

    private var wake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Started with startForegroundService, which expects a foreground start
        // within seconds whatever happens: shown first, then decided about.
        show()
        when (intent?.action) {
            ACTION_MUTE -> {
                Together.setCallMuted(!Together.callMuted.value)
                show()
            }
            ACTION_LEAVE -> Together.endCall()
        }
        if (!Together.inCall.value) { stopSelf(); return START_NOT_STICKY }
        hold()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        wake?.let { if (it.isHeld) it.release() }
        wake = null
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
        fun action(name: String, act: String, extra: Int) = NotificationCompat.Action(
            0, Tr.t(name),
            PendingIntent.getService(
                this, extra, Intent(this, TogetherCallService::class.java).setAction(act),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )
        val muted = Together.callMuted.value
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(com.opentune.core.R.drawable.ic_stat_opentune)
            .setContentTitle(Tr.t("In the room's call"))
            .setContentText(if (muted) Tr.t("Microphone muted") else Tr.t("They can hear you with the screen off"))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(content)
            .addAction(action(if (muted) "Unmute" else "Mute", ACTION_MUTE, 1))
            .addAction(action("Leave the call", ACTION_LEAVE, 2))
            .build()
        ServiceCompat.startForeground(
            this, ID, notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
        )
    }

    private fun hold() {
        if (wake?.isHeld == true) return
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "opentune:together-call").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    companion object {
        private const val CHANNEL = "together-call"
        private const val ID = 42
        private const val ACTION_MUTE = "mute"
        private const val ACTION_LEAVE = "leave"

        /** Started while the app is on screen (the call is joined from it), which is when Android allows a microphone service. */
        fun start(context: Context) {
            runCatching { context.startForegroundService(Intent(context, TogetherCallService::class.java)) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, TogetherCallService::class.java)) }
        }
    }
}
