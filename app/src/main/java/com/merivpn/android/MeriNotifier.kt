package com.merivpn.android

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import kotlin.random.Random

object MeriNotifier {
    const val CHANNEL_ID = "merivpn_smart_alerts"
    private const val PREFS_NAME = "meri_prefs"
    private const val KEY_CONNECTED = "is_vpn_connected"
    private const val KEY_LAST_MSG_INDEX = "last_spin_message_index"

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
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info) // آیکون برنامه را جایگزین کن
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(id, notification)
    }

    // وقتی اتصال قطع شد یا از برنامه خارج شد
    fun onDisconnected(context: Context) {
        setConnectionState(context, false)
        val body = spinMessage(context, connected = false)
        showNow(
            context = context,
            id = 101,
            title = "MeriVpn",
            body = body
        )
    }

    // وقتی وصل شد، نیم‌ساعت یا یک ساعت بعد اعلان بدهد
    fun onConnected(context: Context, delayMinutes: Long = 30) {
        setConnectionState(context, true)
        schedulePostConnectUpdate(context, delayMinutes)
    }

    // ارسال فوریِ یک پیام شانسی از چرخ‌گردونه
    fun showSpunNotification(context: Context, id: Int = Random.nextInt(200, 999)) {
        val body = spinMessage(context)
        showNow(
            context = context,
            id = id,
            title = "MeriVpn",
            body = body
        )
    }

    fun schedulePostConnectUpdate(context: Context, delayMinutes: Long = 30) {
        val req = OneTimeWorkRequestBuilder<PostConnectAlertWorker>()
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork("meri_post_connect", ExistingWorkPolicy.REPLACE, req)
    }

    fun scheduleSmartReminders(context: Context) {
        val req = PeriodicWorkRequestBuilder<SmartReminderWorker>(6, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(
                "meri_smart_reminders",
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
    }
}

class PostConnectAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {
    override fun doWork(): Result {
        val body = MeriNotifier.spinMessage(applicationContext, connected = true)
        MeriNotifier.showNow(
            context = applicationContext,
            id = 102,
            title = "MeriVpn",
            body = body
        )
        return Result.success()
    }
}

class SmartReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {
    override fun doWork(): Result {
        val connected = MeriNotifier.isConnected(applicationContext)
        val shouldShow = if (!connected) Random.nextBoolean() else Random.nextInt(100) < 40
        if (shouldShow) {
            MeriNotifier.showSpunNotification(
                context = applicationContext,
                id = Random.nextInt(300, 900)
            )
        }
        return Result.success()
    }
}
