package com.merivpn.android

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlin.random.Random

object MeriNotifier {
    const val CHANNEL_ID = "merivpn_smart_alerts"
    private const val PREFS_NAME = "meri_prefs"
    private const val KEY_CONNECTED = "is_vpn_connected"
    private const val KEY_LAST_MSG_INDEX = "last_spin_message_index"
    private const val ACTION_POST_CONNECT = "com.merivpn.android.ACTION_POST_CONNECT"
    private const val ACTION_SMART_REMINDER = "com.merivpn.android.ACTION_SMART_REMINDER"

    private val disconnectedPool = listOf(
        "مشکل قطعی و افت سرعت حل شد.",
        "داداش بیا روی برنامه، سازنده برنامه دلش برات تنگ میشه ها، باید ازش استفاده کنی.",
        "بهترین سرورها رو برات بروز کردم، چرا به من سر نمیزنی؟",
        "حله داداش، هر وقت که خواستی من الان آماده هستم، آماده متصل.",
        "میای با هم یکم گوگل رو سرچ کنیم، تحقیقاتی انجام بدیم؟ پس بیا متصل شو.",
        "امروز سر نزدی به من، بیا با هم اینترنت‌گردی کنیم؛ متصل شو."
    )

    private val connectedPool = listOf(
        "سرور با موفقیت به‌روزرسانی شد. از سرعت فیلترشکن لذت ببرید.",
        "حله داداش، هر وقت که خواستی من الان آماده هستم، آماده متصل.",
        "میای با هم یکم گوگل رو سرچ کنیم، تحقیقاتی انجام بدیم؟ پس بیا متصل شو.",
        "اتصال پایدار است؛ بدون افت سرعت ادامه بده."
    )

    fun setConnectionState(context: Context, connected: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CONNECTED, connected)
            .apply()
    }

    fun isConnected(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_CONNECTED, false)
    }

    fun spinMessage(context: Context, connected: Boolean = isConnected(context)): String {
        val pool = if (connected) connectedPool else disconnectedPool
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastIndex = prefs.getInt(KEY_LAST_MSG_INDEX, -1)

        val nextIndex = if (pool.size <= 1) {
            0
        } else {
            var candidate = Random.nextInt(pool.size)
            if (candidate == lastIndex) {
                candidate = (candidate + 1) % pool.size
            }
            candidate
        }

        prefs.edit().putInt(KEY_LAST_MSG_INDEX, nextIndex).apply()
        return pool[nextIndex]
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "اعلان‌های هوشمند MeriVpn",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "وضعیت اتصال، به‌روزرسانی سرور و یادآورها"
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun pendingIntentFlags(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
    }

    fun showNow(context: Context, id: Int, title: String, body: String) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(context, id, intent, pendingIntentFlags())

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(id, notification)
    }

    fun onDisconnected(context: Context) {
        setConnectionState(context, false)
        showNow(
            context = context,
            id = 101,
            title = "MeriVpn",
            body = spinMessage(context, connected = false)
        )
    }

    fun onConnected(context: Context, delayMinutes: Long = 30) {
        setConnectionState(context, true)
        schedulePostConnectUpdate(context, delayMinutes)
    }

    fun showSpunNotification(context: Context, id: Int = Random.nextInt(200, 999)) {
        showNow(
            context = context,
            id = id,
            title = "MeriVpn",
            body = spinMessage(context)
        )
    }

    fun schedulePostConnectUpdate(context: Context, delayMinutes: Long = 30) {
        val delayMs = delayMinutes.coerceAtLeast(1L) * 60_000L
        val appCtx = context.applicationContext

        Handler(Looper.getMainLooper()).postDelayed({
            showNow(
                context = appCtx,
                id = 102,
                title = "MeriVpn",
                body = spinMessage(appCtx, connected = true)
            )
        }, delayMs.coerceAtMost(3_600_000L))

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, MeriAlertReceiver::class.java).apply {
            action = ACTION_POST_CONNECT
        }
        val pi = PendingIntent.getBroadcast(context, 2001, intent, pendingIntentFlags())
        alarmManager.set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + delayMs, pi)
    }

    fun scheduleSmartReminders(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, MeriAlertReceiver::class.java).apply {
            action = ACTION_SMART_REMINDER
        }
        val pi = PendingIntent.getBroadcast(context, 2002, intent, pendingIntentFlags())
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + AlarmManager.INTERVAL_HALF_HOUR,
            AlarmManager.INTERVAL_HALF_HOUR * 12,
            pi
        )
    }

    internal fun handleReceiverAction(context: Context, action: String?) {
        when (action) {
            ACTION_POST_CONNECT -> {
                showNow(
                    context = context,
                    id = 102,
                    title = "MeriVpn",
                    body = spinMessage(context, connected = true)
                )
            }
            ACTION_SMART_REMINDER -> {
                val connected = isConnected(context)
                val shouldShow = if (!connected) Random.nextBoolean() else Random.nextInt(100) < 40
                if (shouldShow) {
                    showSpunNotification(context, id = Random.nextInt(300, 900))
                }
            }
        }
    }
}

class MeriAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        MeriNotifier.handleReceiverAction(context.applicationContext, intent?.action)
    }
}
