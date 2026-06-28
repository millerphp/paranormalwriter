package com.paranormalwriter.feature.session

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/**
 * Foreground service that hosts the live Writer Session loop (ADR 007, F-001).
 *
 * THIN Android lifecycle adapter — EXCLUDED from the JaCoCo gate (exercised by
 * the on-device instrumented test). It owns only framework glue: the persistent
 * notification + channel, `startForeground` with the microphone service type, and
 * forwarding start/stop to the pure [SessionCoordinator] obtained from the
 * [SessionServiceHost]. ALL Session logic (selection, Drawing accumulation, lull
 * detection, Capture writing) lives in the gated pure classes.
 *
 * Start/stop only (ADR 007 — no pause/resume). Started **non-sticky**: if the OS
 * kills the service mid-Session it is NOT auto-restarted; the in-progress Session
 * is finalized at its last activity on next launch (F-001 crash/OS-kill recovery
 * via [SessionRecovery]).
 */
class SessionService : Service() {

    private val host: SessionServiceHost
        get() = application as SessionServiceHost

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stop()
                return START_NOT_STICKY
            }
            else -> start()
        }
        // Non-sticky: do not resurrect an abandoned Session (F-001).
        return START_NOT_STICKY
    }

    private fun start() {
        startInForeground()
        host.sessionCoordinator.start(host.sessionScope)
    }

    private fun stop() {
        host.sessionCoordinator.stop(host.sessionScope)
        stopForegroundCompat()
        stopSelf()
    }

    override fun onDestroy() {
        // Abandon the in-progress Session if the OS tears us down (F-001).
        host.sessionCoordinator.stop(host.sessionScope)
        super.onDestroy()
    }

    private fun startInForeground() {
        ensureChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW,
        ).apply { description = CHANNEL_DESCRIPTION }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle(NOTIFICATION_TITLE)
            .setContentText(NOTIFICATION_TEXT)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setOngoing(true)
            .build()
    }

    @Suppress("DEPRECATION")
    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            stopForeground(true)
        }
    }

    companion object {
        /** Intent action that stops the live Session and the service. */
        const val ACTION_STOP: String = "com.paranormalwriter.feature.session.STOP"

        private const val NOTIFICATION_ID = 0xC0DE
        private const val CHANNEL_ID = "paranormal_writer_session"
        private const val CHANNEL_NAME = "Session"
        private const val CHANNEL_DESCRIPTION =
            "Shows while Paranormal Writer is running a live Session."
        private const val NOTIFICATION_TITLE = "Paranormal Writer"
        private const val NOTIFICATION_TEXT = "Session running"

        /** Intent that starts (or no-ops if already running) the live Session. */
        fun startIntent(context: Context): Intent =
            Intent(context, SessionService::class.java)

        /** Intent that stops the live Session and tears the service down. */
        fun stopIntent(context: Context): Intent =
            Intent(context, SessionService::class.java).setAction(ACTION_STOP)
    }
}
