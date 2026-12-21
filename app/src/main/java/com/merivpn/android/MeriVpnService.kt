package com.merivpn.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat

class MeriVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTunnel()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val label = intent?.getStringExtra(EXTRA_SERVER_LABEL) ?: "MeriVpn"
                startForeground(NOTIF_ID, buildNotification(label))
                if (vpnInterface == null) {
                    vpnInterface = Builder()
                        .setSession("MeriVpn")
                        .addAddress("10.8.0.2", 32)
                        .addDnsServer("1.1.1.1")
                        .setMtu(1400)
                        .establish()
                }
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }

    private fun stopTunnel() {
        runCatching { vpnInterface?.close() }
        vpnInterface = null
    }

    private fun buildNotification(serverText: String): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "MeriVpn Connection",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_meri_shield)
            .setContentTitle("MeriVpn")
            .setContentText(serverText)
            .setContentIntent(pi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "merivpn_status_channel"
        const val NOTIF_ID = 1042
        const val ACTION_START = "com.merivpn.android.action.START"
        const val ACTION_STOP = "com.merivpn.android.action.STOP"
        const val EXTRA_SERVER_LABEL = "extra_server_label"
    }
}
