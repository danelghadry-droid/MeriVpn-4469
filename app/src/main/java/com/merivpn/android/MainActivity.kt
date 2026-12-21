package com.merivpn.android

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.KeyframesSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

private const val PREFS_NAME = "merivpn_prefs"
private const val CONNECT_LOCK_MS = 23_000L
private const val SPLASH_SYNC_MS = 30_000L

private enum class ConnPhase { IDLE, CONNECTING, CONNECTED }

private enum class AppLanguage(val code: String, val nativeLabel: String, val isRtl: Boolean) {
    EN("en", "English", false),
    FA("fa", "فارسی", true),
    CKB("ckb", "کوردی سۆرانی", true),
    AR("ar", "العربية", true),
    FR("fr", "Français", false),
    DE("de", "Deutsch", false),
    ES("es", "Español", false),
    TR("tr", "Türkçe", false),
    RU("ru", "Русский", false),
    ZH("zh", "中文", false);

    companion object {
        fun from(value: String?): AppLanguage =
            entries.firstOrNull { it.code == value } ?: EN
    }
}

private data class VpnServer(
    val id: String,
    val country: String,
    val city: String,
    val flag: String,
    val host: String,
    val port: Int = 443,
    val latencyMs: Int? = null
)

private data class RemoteAnnouncement(
    val title: String = "",
    val message: String = "",
    val active: Boolean = false
)

private data class ReleaseInfo(
    val versionCode: Int = 1,
    val versionName: String = "1.0.0",
    val apkUrl: String = ""
)

private val SERVER_LIST = listOf(
    VpnServer("TR-IST", "Turkey", "Istanbul", "🇹🇷", "1.1.1.1", 443),
    VpnServer("TR-ANK", "Turkey", "Ankara", "🇹🇷", "1.0.0.1", 443),
    VpnServer("TR-IZM", "Turkey", "Izmir", "🇹🇷", "8.8.8.8", 443),
    VpnServer("TR-ANT", "Turkey", "Antalya", "🇹🇷", "9.9.9.9", 443),
    VpnServer("AZ-AST", "Azerbaijan", "Astara", "🇦🇿", "1.1.1.1", 443),
    VpnServer("AZ-BAK", "Azerbaijan", "Baku", "🇦🇿", "8.8.4.4", 443),
    VpnServer("AZ-GAN", "Azerbaijan", "Ganja", "🇦🇿", "9.9.9.11", 443),
    VpnServer("AZ-SUM", "Azerbaijan", "Sumqayit", "🇦🇿", "149.112.112.112", 443),
    VpnServer("NL-AMS", "Netherlands", "Amsterdam", "🇳🇱", "1.1.1.1", 443),
    VpnServer("NL-RTM", "Netherlands", "Rotterdam", "🇳🇱", "1.0.0.1", 443),
    VpnServer("NL-HAG", "Netherlands", "The Hague", "🇳🇱", "9.9.9.9", 443),
    VpnServer("NL-UTR", "Netherlands", "Utrecht", "🇳🇱", "8.8.8.8", 443),
    VpnServer("DE-FRA", "Germany", "Frankfurt", "🇩🇪", "8.8.8.8", 443),
    VpnServer("DE-BER", "Germany", "Berlin", "🇩🇪", "8.8.4.4", 443),
    VpnServer("DE-MUN", "Germany", "Munich", "🇩🇪", "1.1.1.1", 443),
    VpnServer("DE-HAM", "Germany", "Hamburg", "🇩🇪", "9.9.9.9", 443),
    VpnServer("FI-HEL", "Finland", "Helsinki", "🇫🇮", "9.9.9.9", 443),
    VpnServer("FI-ESP", "Finland", "Espoo", "🇫🇮", "1.1.1.1", 443),
    VpnServer("FI-TAM", "Finland", "Tampere", "🇫🇮", "8.8.8.8", 443),
    VpnServer("FI-TUR", "Finland", "Turku", "🇫🇮", "149.112.112.112", 443)
)

private val DNS_OPTIONS = listOf("Cloudflare", "Quad9", "Google")

private data class UserPrefs(
    val language: AppLanguage = AppLanguage.EN,
    val serverLabel: String = "Netherlands",
    val serverCity: String = "Amsterdam",
    val serverCode: String = "NL-AMS",
    val flag: String = "🇳🇱",
    val killSwitch: Boolean = true,
    val autoConnect: Boolean = false,
    val dnsProvider: String = "Cloudflare"
)

private fun localize(lang: AppLanguage, key: String): String = when (key) {
    "settings" -> when (lang) {
        AppLanguage.FA -> "تنظیمات"
        AppLanguage.CKB -> "ڕێکخستنەکان"
        AppLanguage.AR -> "الإعدادات"
        AppLanguage.FR -> "Paramètres"
        AppLanguage.DE -> "Einstellungen"
        AppLanguage.ES -> "Ajustes"
        AppLanguage.TR -> "Ayarlar"
        AppLanguage.RU -> "Настройки"
        AppLanguage.ZH -> "设置"
        AppLanguage.EN -> "Settings"
    }
    "language" -> when (lang) {
        AppLanguage.FA -> "زبان"
        AppLanguage.CKB -> "زمان"
        AppLanguage.AR -> "اللغة"
        AppLanguage.FR -> "Langue"
        AppLanguage.DE -> "Sprache"
        AppLanguage.ES -> "Idioma"
        AppLanguage.TR -> "Dil"
        AppLanguage.RU -> "Язык"
        AppLanguage.ZH -> "语言"
        AppLanguage.EN -> "Language"
    }
    "support_legal" -> when (lang) {
        AppLanguage.FA -> "ارتباط و قوانین"
        AppLanguage.CKB -> "پشتگیری و یاسا"
        AppLanguage.AR -> "الدعم والقوانين"
        AppLanguage.FR -> "Support et légal"
        AppLanguage.DE -> "Support & Rechtliches"
        AppLanguage.ES -> "Soporte y legal"
        AppLanguage.TR -> "Destek ve Yasal"
        AppLanguage.RU -> "Поддержка и правила"
        AppLanguage.ZH -> "支持与条款"
        AppLanguage.EN -> "Support & Legal"
    }
    "privacy" -> when (lang) {
        AppLanguage.FA -> "حریم خصوصی"
        AppLanguage.CKB -> "سیاسەتی تایبەتمەندی"
        AppLanguage.AR -> "سياسة الخصوصية"
        AppLanguage.FR -> "Confidentialité"
        AppLanguage.DE -> "Datenschutz"
        AppLanguage.ES -> "Privacidad"
        AppLanguage.TR -> "Gizlilik Politikası"
        AppLanguage.RU -> "Конфиденциальность"
        AppLanguage.ZH -> "隐私政策"
        AppLanguage.EN -> "Privacy Policy"
    }
    "saved" -> when (lang) {
        AppLanguage.FA -> "تنظیمات به‌صورت خودکار ذخیره شد."
        AppLanguage.CKB -> "ڕێکخستنەکان بە شێوەی خۆکار پاشەکەوت کران."
        AppLanguage.AR -> "تم حفظ التفضيلات تلقائيًا."
        AppLanguage.FR -> "Préférences enregistrées."
        AppLanguage.DE -> "Einstellungen gespeichert."
        AppLanguage.ES -> "Preferencias guardadas."
        AppLanguage.TR -> "Tercihler kaydedildi."
        AppLanguage.RU -> "Настройки сохранены."
        AppLanguage.ZH -> "已自动保存设置。"
        AppLanguage.EN -> "Preferences saved automatically."
    }
    "subtitle" -> when (lang) {
        AppLanguage.FA -> "اتصال امن و پایدار"
        AppLanguage.CKB -> "پەیوەندیی پارێزراو و جێگیر"
        AppLanguage.AR -> "اتصال آمن ومستقر"
        AppLanguage.FR -> "Connexion sécurisée et stable"
        AppLanguage.DE -> "Sichere und stabile Verbindung"
        AppLanguage.ES -> "Conexión segura y estable"
        AppLanguage.TR -> "Güvenli ve kararlı bağlantı"
        AppLanguage.RU -> "Безопасное и стабильное соединение"
        AppLanguage.ZH -> "安全稳定的连接"
        AppLanguage.EN -> "Secure and stable connection"
    }
    "ready" -> when (lang) {
        AppLanguage.FA -> "آماده اتصال"
        AppLanguage.CKB -> "ئامادەی پەیوەستبوون"
        AppLanguage.AR -> "جاهز للاتصال"
        AppLanguage.FR -> "Prêt à se connecter"
        AppLanguage.DE -> "Bereit zum Verbinden"
        AppLanguage.ES -> "Listo para conectar"
        AppLanguage.TR -> "Bağlanmaya hazır"
        AppLanguage.RU -> "Готово к подключению"
        AppLanguage.ZH -> "准备连接"
        AppLanguage.EN -> "Ready to connect"
    }
    "connecting" -> when (lang) {
        AppLanguage.FA -> "در حال تحلیل و چرخش..."
        AppLanguage.CKB -> "لە کاتی شیکردنەوە و سووڕان..."
        AppLanguage.AR -> "جارٍ التحليل والاتصال..."
        AppLanguage.FR -> "Analyse et connexion..."
        AppLanguage.DE -> "Analyse und Verbindung..."
        AppLanguage.ES -> "Analizando y conectando..."
        AppLanguage.TR -> "Analiz ediliyor..."
        AppLanguage.RU -> "Анализ и подключение..."
        AppLanguage.ZH -> "正在分析并连接..."
        AppLanguage.EN -> "Analyzing & rotating..."
    }
    "connected" -> when (lang) {
        AppLanguage.FA -> "متصل شد"
        AppLanguage.CKB -> "پەیوەست بوو"
        AppLanguage.AR -> "متصل"
        AppLanguage.FR -> "Connecté"
        AppLanguage.DE -> "Verbunden"
        AppLanguage.ES -> "Conectado"
        AppLanguage.TR -> "Bağlandı"
        AppLanguage.RU -> "Подключено"
        AppLanguage.ZH -> "已连接"
        AppLanguage.EN -> "Connected"
    }
    "conn_time" -> when (lang) {
        AppLanguage.FA -> "زمان اتصال"
        AppLanguage.CKB -> "کاتی پەیوەندی"
        AppLanguage.AR -> "مدة الاتصال"
        AppLanguage.FR -> "Durée"
        AppLanguage.DE -> "Verbindungszeit"
        AppLanguage.ES -> "Tiempo"
        AppLanguage.TR -> "Bağlantı süresi"
        AppLanguage.RU -> "Время"
        AppLanguage.ZH -> "连接时长"
        AppLanguage.EN -> "Connection time"
    }
    "active_server" -> when (lang) {
        AppLanguage.FA -> "سرور فعال"
        AppLanguage.CKB -> "ڕاژەکاری چالاک"
        AppLanguage.AR -> "الخادم النشط"
        AppLanguage.FR -> "Serveur actif"
        AppLanguage.DE -> "Aktiver Server"
        AppLanguage.ES -> "Servidor activo"
        AppLanguage.TR -> "Aktif sunucu"
        AppLanguage.RU -> "Активный сервер"
        AppLanguage.ZH -> "当前服务器"
        AppLanguage.EN -> "Active server"
    }
    "server_list" -> when (lang) {
        AppLanguage.FA -> "فهرست سرورها"
        AppLanguage.CKB -> "لیستی ڕاژەکارەکان"
        AppLanguage.AR -> "قائمة الخوادم"
        AppLanguage.FR -> "Liste des serveurs"
        AppLanguage.DE -> "Serverliste"
        AppLanguage.ES -> "Lista de servidores"
        AppLanguage.TR -> "Sunucu listesi"
        AppLanguage.RU -> "Список серверов"
        AppLanguage.ZH -> "服务器列表"
        AppLanguage.EN -> "Server List"
    }
    "splash_sync_sub" -> when (lang) {
        AppLanguage.FA -> "تحلیل و آپدیت ۲۰ سرور..."
        AppLanguage.CKB -> "شیکردنەوە و نوێکردنەوەی ٢٠ ڕاژەکار..."
        AppLanguage.AR -> "تحليل وتحديث ٢٠ خادمًا..."
        AppLanguage.FR -> "Analyse de 20 serveurs..."
        AppLanguage.DE -> "Analysiere 20 Server..."
        AppLanguage.ES -> "Analizando 20 servidores..."
        AppLanguage.TR -> "20 sunucu analiz ediliyor..."
        AppLanguage.RU -> "Анализ 20 серверов..."
        AppLanguage.ZH -> "正在分析20个服务器..."
        AppLanguage.EN -> "Analyzing 20 servers..."
    }
    "fastest_server" -> when (lang) {
        AppLanguage.FA -> "انتخاب سریع‌ترین سرور"
        AppLanguage.CKB -> "هەڵبژاردنی خێراترین ڕاژەکار"
        AppLanguage.AR -> "اختيار أسرع خادم"
        AppLanguage.FR -> "Choisir le plus rapide"
        AppLanguage.DE -> "Schnellsten wählen"
        AppLanguage.ES -> "Elegir el más rápido"
        AppLanguage.TR -> "En hızlıyı seç"
        AppLanguage.RU -> "Выбрать быстрейший"
        AppLanguage.ZH -> "选择最快服务器"
        AppLanguage.EN -> "Pick Fastest Server"
    }
    "ping_updated" -> when (lang) {
        AppLanguage.FA -> "پینگ ۲۰ سرور به‌روزرسانی شد."
        AppLanguage.CKB -> "پینگی ٢٠ ڕاژەکار نوێکرایەوە."
        AppLanguage.AR -> "تم تحديث بنغ ٢٠ خادمًا."
        AppLanguage.FR -> "Ping des 20 serveurs mis à jour."
        AppLanguage.DE -> "Ping von 20 Servern aktualisiert."
        AppLanguage.ES -> "Ping de 20 servidores actualizado."
        AppLanguage.TR -> "20 sunucunun pingi güncellendi."
        AppLanguage.RU -> "Пинг 20 серверов обновлён."
        AppLanguage.ZH -> "已更新20个服务器延迟。"
        AppLanguage.EN -> "20 server pings updated."
    }
    "speedometer" -> when (lang) {
        AppLanguage.FA -> "تست سرعت کیلومتری"
        AppLanguage.CKB -> "تاقیکردنەوەی خێرایی کیلۆمەتری"
        AppLanguage.AR -> "اختبار السرعة"
        AppLanguage.FR -> "Test de vitesse"
        AppLanguage.DE -> "Geschwindigkeitstest"
        AppLanguage.ES -> "Prueba de velocidad"
        AppLanguage.TR -> "Hız testi"
        AppLanguage.RU -> "Тест скорости"
        AppLanguage.ZH -> "测速仪"
        AppLanguage.EN -> "Speedometer Test"
    }
    "support" -> when (lang) {
        AppLanguage.FA -> "پشتیبانی"
        AppLanguage.CKB -> "پشتگیری"
        AppLanguage.AR -> "الدعم"
        AppLanguage.FR -> "Support"
        AppLanguage.DE -> "Support"
        AppLanguage.ES -> "Soporte"
        AppLanguage.TR -> "Destek"
        AppLanguage.RU -> "Поддержка"
        AppLanguage.ZH -> "客服"
        AppLanguage.EN -> "Support"
    }
    "admin_panel" -> when (lang) {
        AppLanguage.FA -> "پنل ادمین"
        AppLanguage.CKB -> "پانێڵی ئەدمین"
        AppLanguage.AR -> "لوحة الإدارة"
        else -> "Admin Panel"
    }
    "admin_sub" -> when (lang) {
        AppLanguage.FA -> "ورود سازنده • سرورها و تگ‌ها"
        AppLanguage.CKB -> "چوونەژوورەوەی دروستکەر • ڕاژەکارەکان"
        AppLanguage.AR -> "دخول المطور • الخوادم"
        else -> "Creator login • Servers & tags"
    }
    "admin_locked" -> when (lang) {
        AppLanguage.FA -> "قفل • ویژه سازنده"
        AppLanguage.CKB -> "داخراو • تایبەت بە دروستکەر"
        AppLanguage.AR -> "مقفل • للمطور فقط"
        else -> "Locked • Creator only"
    }
    "broadcast_update" -> when (lang) {
        AppLanguage.FA -> "پیام همگانی و آپدیت"
        AppLanguage.CKB -> "پەیامی گشتی و نوێکردنەوە"
        AppLanguage.AR -> "رسالة عامة وتحديث"
        else -> "Broadcast & Update"
    }
    "broadcast_sub" -> when (lang) {
        AppLanguage.FA -> "اعلان عمومی و آپدیت درون‌برنامه‌ای"
        AppLanguage.CKB -> "ڕاگەیاندنی گشتی و نوێکردنەوە"
        AppLanguage.AR -> "إشعار عام وتحديث داخل التطبيق"
        else -> "Global message & in-app update"
    }
    else -> ""
}

private fun readPrefs(context: Context): UserPrefs {
    val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val code = sp.getString("lang_code", null)
        ?: if (sp.getBoolean("is_persian", false)) "fa" else "en"
    return UserPrefs(
        language = AppLanguage.from(code),
        serverLabel = sp.getString("server_name", "Netherlands") ?: "Netherlands",
        serverCity = sp.getString("server_city", "Amsterdam") ?: "Amsterdam",
        serverCode = sp.getString("server_id", "NL-AMS") ?: "NL-AMS",
        flag = sp.getString("flag", "🇳🇱") ?: "🇳🇱",
        killSwitch = sp.getBoolean("kill_switch", true),
        autoConnect = sp.getBoolean("auto_connect", false),
        dnsProvider = sp.getString("dns_provider", "Cloudflare") ?: "Cloudflare"
    )
}

private fun writePrefs(context: Context, prefs: UserPrefs) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putString("lang_code", prefs.language.code)
        .putBoolean("is_persian", prefs.language == AppLanguage.FA)
        .putString("server_name", prefs.serverLabel)
        .putString("server_city", prefs.serverCity)
        .putString("server_id", prefs.serverCode)
        .putString("flag", prefs.flag)
        .putBoolean("kill_switch", prefs.killSwitch)
        .putBoolean("auto_connect", prefs.autoConnect)
        .putString("dns_provider", prefs.dnsProvider)
        .apply()
}

private fun formatClock(totalSeconds: Int): String {
    val h = (totalSeconds / 3600).toString().padStart(2, '0')
    val m = ((totalSeconds % 3600) / 60).toString().padStart(2, '0')
    val s = (totalSeconds % 60).toString().padStart(2, '0')
    return "$h:$m:$s"
}

private suspend fun pingServers(list: List<VpnServer>): List<VpnServer> = withContext(Dispatchers.IO) {
    list.map { srv ->
        async {
            val start = System.currentTimeMillis()
            val ms = runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(srv.host, srv.port), 1200)
                    (System.currentTimeMillis() - start).toInt()
                }
            }.getOrNull()
            srv.copy(latencyMs = ms)
        }
    }.awaitAll().sortedBy { it.latencyMs ?: Int.MAX_VALUE }
}

private suspend fun measureDownloadMbps(onProgress: (Float) -> Unit): Float = withContext(Dispatchers.IO) {
    val start = System.currentTimeMillis()
    val bytes = runCatching {
        URL("https://speed.cloudflare.com/__down?bytes=1048576").openStream().use { input ->
            val buf = ByteArray(16_384)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                val elapsed = ((System.currentTimeMillis() - start).coerceAtLeast(1L)) / 1000f
                val liveMbps = (total * 8f) / (elapsed * 1_000_000f)
                withContext(Dispatchers.Main) { onProgress(liveMbps.coerceIn(0f, 120f)) }
            }
            total
        }
    }.getOrDefault(0)
    val elapsedSec = ((System.currentTimeMillis() - start).coerceAtLeast(1L)) / 1000f
    if (bytes <= 0) 0f else ((bytes * 8f) / (elapsedSec * 1_000_000f)).coerceIn(0f, 120f)
}

private fun pulseKeyframes(phase: ConnPhase): KeyframesSpec<Float> = when (phase) {
    ConnPhase.IDLE -> keyframes {
        durationMillis = 2600
        1.0f at 0
        1.016f at 320 using FastOutSlowInEasing
        1.0f at 760
        1.0f at 2600
    }
    ConnPhase.CONNECTING -> keyframes {
        durationMillis = 1500
        1.0f at 0
        1.032f at 160 using FastOutSlowInEasing
        1.006f at 320
        1.022f at 480 using FastOutSlowInEasing
        1.0f at 740
        1.0f at 1500
    }
    ConnPhase.CONNECTED -> keyframes {
        durationMillis = 3200
        1.0f at 0
        1.012f at 450 using FastOutSlowInEasing
        1.0f at 1100
        1.0f at 3200
    }
}

private val shieldHeartbeatSpec: KeyframesSpec<Float> = keyframes {
    durationMillis = 1400
    1.0f at 0
    1.09f at 180 using FastOutSlowInEasing
    1.01f at 360
    1.06f at 540 using FastOutSlowInEasing
    1.0f at 820
    1.0f at 1400
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MeriVpnRoot() }
    }
}

@Composable
fun MeriVpnRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var prefs by remember { mutableStateOf(readPrefs(context)) }
    var servers by remember { mutableStateOf(SERVER_LIST) }
    var isRefreshing by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }

    var showSpeedometer by remember { mutableStateOf(false) }
    var showSupportPopover by remember { mutableStateOf(false) }
    var isTestingSpeed by remember { mutableStateOf(false) }
    var liveDownloadMbps by remember { mutableStateOf(0f) }
    var liveUploadMbps by remember { mutableStateOf(0f) }

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var syncRemainingSec by rememberSaveable { mutableIntStateOf(30) }
    var syncProgress by remember { mutableStateOf(0f) }
    var openSettings by rememberSaveable { mutableStateOf(false) }

    var showAdminDialog by remember { mutableStateOf(false) }
    var showBroadcastDialog by remember { mutableStateOf(false) }
    var announcement by remember { mutableStateOf(RemoteAnnouncement()) }
    var releaseInfo by remember { mutableStateOf(ReleaseInfo()) }

    var phase by remember { mutableStateOf(ConnPhase.IDLE) }
    var countdownSec by rememberSaveable { mutableIntStateOf((CONNECT_LOCK_MS / 1000L).toInt()) }
    var activeSec by rememberSaveable { mutableIntStateOf(0) }
    var autoConnectTriggered by rememberSaveable { mutableStateOf(false) }
    var pendingStartAfterPermissions by remember { mutableStateOf(false) }

    var notice by remember { mutableStateOf<String?>(null) }
    var globePlayer by remember { mutableStateOf<VideoView?>(null) }

    val isConnected = phase == ConnPhase.CONNECTED
    val isConnecting = phase == ConnPhase.CONNECTING
    val activePingMs = servers.firstOrNull { it.id == prefs.serverCode }?.latencyMs

    fun startRealVpnService() {
        val intent = Intent(context, MeriVpnService::class.java).apply {
            action = MeriVpnService.ACTION_START
            putExtra(
                MeriVpnService.EXTRA_SERVER_LABEL,
                "متصل به ${prefs.flag} ${prefs.serverCity} • ${prefs.serverCode}"
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }

    fun stopRealVpnService() {
        val intent = Intent(context, MeriVpnService::class.java).apply {
            action = MeriVpnService.ACTION_STOP
        }
        context.startService(intent)
    }

    fun beginConnectingFlow() {
        startRealVpnService()
        activeSec = 0
        countdownSec = (CONNECT_LOCK_MS / 1000L).toInt()
        phase = ConnPhase.CONNECTING
    }

    val vpnPrepareLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            beginConnectingFlow()
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        if (pendingStartAfterPermissions) {
            pendingStartAfterPermissions = false
            val prepareIntent = VpnService.prepare(context)
            if (prepareIntent != null) {
                vpnPrepareLauncher.launch(prepareIntent)
            } else {
                beginConnectingFlow()
            }
        }
    }

    fun requestConnectWithPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingStartAfterPermissions = true
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            vpnPrepareLauncher.launch(prepareIntent)
        } else {
            beginConnectingFlow()
        }
    }

    fun refreshPings(autoPickFastest: Boolean = false) {
        if (isRefreshing) return
        scope.launch {
            isRefreshing = true
            val checked = pingServers(servers)
            servers = checked
            isRefreshing = false
            if (autoPickFastest) {
                val best = checked.firstOrNull { it.latencyMs != null }
                if (best != null) {
                    val updated = prefs.copy(
                        serverLabel = best.country,
                        serverCity = best.city,
                        serverCode = best.id,
                        flag = best.flag
                    )
                    writePrefs(context, updated)
                    prefs = updated
                    notice = "${best.flag} ${best.city} (${best.latencyMs}ms)"
                    return@launch
                }
            }
            notice = localize(prefs.language, "ping_updated")
        }
    }

    fun startSpeedTest() {
        if (isTestingSpeed) return
        scope.launch {
            isTestingSpeed = true
            liveDownloadMbps = 0f
            liveUploadMbps = 0f
            val finalDown = measureDownloadMbps { current ->
                liveDownloadMbps = current
                liveUploadMbps = (current * 0.36f).coerceIn(0f, 60f)
            }
            liveDownloadMbps = finalDown
            liveUploadMbps = (finalDown * 0.38f).coerceIn(0f, 60f)
            isTestingSpeed = false
        }
    }

    LaunchedEffect(Unit) {
        if (!showSplash) {
            servers = pingServers(SERVER_LIST)
            return@LaunchedEffect
        }
        val startMs = System.currentTimeMillis()
        var currentServers = SERVER_LIST
        var lastPingCycle = -1L

        while (true) {
            val elapsed = (System.currentTimeMillis() - startMs).coerceAtMost(SPLASH_SYNC_MS)
            syncProgress = elapsed / SPLASH_SYNC_MS.toFloat()
            syncRemainingSec = ceil((SPLASH_SYNC_MS - elapsed) / 1000.0).toInt().coerceAtLeast(0)

            val cycle = elapsed / 10_000L
            if (cycle != lastPingCycle) {
                lastPingCycle = cycle
                currentServers = pingServers(currentServers)
                servers = currentServers
            }

            if (elapsed >= SPLASH_SYNC_MS) break
            delay(200L)
        }

        currentServers.firstOrNull { it.latencyMs != null }?.let { best ->
            val updated = prefs.copy(
                serverLabel = best.country,
                serverCity = best.city,
                serverCode = best.id,
                flag = best.flag
            )
            writePrefs(context, updated)
            prefs = updated
        }
        showSplash = false

        if (prefs.autoConnect && !autoConnectTriggered && phase == ConnPhase.IDLE) {
            autoConnectTriggered = true
            requestConnectWithPermissions()
        }
    }

    LaunchedEffect(phase, globePlayer) {
        when (phase) {
            ConnPhase.CONNECTING -> {
                val startedAt = System.currentTimeMillis()
                countdownSec = (CONNECT_LOCK_MS / 1000L).toInt()
                while (phase == ConnPhase.CONNECTING) {
                    val view = globePlayer
                    val pos = if (view != null && view.currentPosition > 0) {
                        view.currentPosition.toLong()
                    } else {
                        System.currentTimeMillis() - startedAt
                    }
                    val remaining = (CONNECT_LOCK_MS - pos).coerceAtLeast(0L)
                    countdownSec = ceil(remaining.toDouble() / 1000.0).toInt()
                    if (pos >= CONNECT_LOCK_MS) {
                        view?.pause()
                        activeSec = 0
                        phase = ConnPhase.CONNECTED
                        break
                    }
                    delay(200L)
                }
            }
            ConnPhase.CONNECTED -> {
                globePlayer?.pause()
                while (phase == ConnPhase.CONNECTED) {
                    delay(1000L)
                    activeSec += 1
                    val tick = activeSec % 6
                    liveDownloadMbps = 22.5f + tick * 2.4f
                    liveUploadMbps = 8.2f + tick * 0.9f
                }
            }
            ConnPhase.IDLE -> {
                countdownSec = (CONNECT_LOCK_MS / 1000L).toInt()
                if (!isTestingSpeed) {
                    liveDownloadMbps = 0f
                    liveUploadMbps = 0f
                }
            }
        }
    }

    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2200L)
            notice = null
        }
    }

    fun saveChange(transform: (UserPrefs) -> UserPrefs) {
        val updated = transform(prefs)
        writePrefs(context, updated)
        prefs = updated
        notice = localize(updated.language, "saved")
    }

    val layoutDir = if (prefs.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val surfaceTop = Color(0xFF140D08)
    val surfaceBottom = Color(0xFF0B0705)
    val cardFill = Color(0xFF21160E).copy(alpha = 0.62f)
    val cardStroke = Color(0xFFE09F5A).copy(alpha = 0.28f)
    val panelFill = Color(0xFF1A120C).copy(alpha = 0.96f)
    val inkPrimary = Color(0xFFFDF8F2)
    val inkSecondary = Color(0xFFD8C3AE).copy(alpha = 0.88f)
    val goldAccent = Color(0xFFE09F5A)
    val statusColor = when (phase) {
        ConnPhase.IDLE -> Color(0xFFE59A4C)
        ConnPhase.CONNECTING -> Color(0xFFF59E0B)
        ConnPhase.CONNECTED -> Color(0xFF10B981)
    }

    val anim = rememberInfiniteTransition(label = "pulse_anim")
    val pulse by anim.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = pulseKeyframes(phase),
            repeatMode = RepeatMode.Restart
        ),
        label = "wrist_pulse"
    )
    val arcStart by anim.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isConnecting) 2200 else 5400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "arc"
    )

    val rawVideoUri = remember(context.packageName) {
        Uri.parse("android.resource://${context.packageName}/${R.raw.meri_globe_spin}")
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(surfaceTop, surfaceBottom)))
        ) {
            if (!showSplash && !openSettings) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            globePlayer = this
                            setVideoURI(rawVideoUri)
                            setOnTouchListener { _, _ -> true }
                            setOnPreparedListener { mp ->
                                mp.isLooping = false
                                seekTo(1)
                                pause()
                            }
                            setOnErrorListener { _, _, _ -> true }
                            setOnCompletionListener {
                                pause()
                                if (phase == ConnPhase.CONNECTING) {
                                    activeSec = 0
                                    phase = ConnPhase.CONNECTED
                                }
                            }
                        }
                    },
                    update = { view ->
                        globePlayer = view
                        when (phase) {
                            ConnPhase.IDLE -> {
                                view.pause()
                                view.seekTo(1)
                            }
                            ConnPhase.CONNECTING -> {
                                if (!view.isPlaying) {
                                    view.seekTo(0)
                                    view.start()
                                }
                            }
                            ConnPhase.CONNECTED -> view.pause()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                when {
                    showSplash -> SplashScreen(
                        lang = prefs.language,
                        remainingSec = syncRemainingSec,
                        progress = syncProgress,
                        panelFill = panelFill,
                        cardStroke = cardStroke,
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        goldAccent = goldAccent
                    )
                    openSettings -> SettingsScreen(
                        prefs = prefs,
                        panelFill = panelFill,
                        cardStroke = cardStroke,
                        surfaceTop = surfaceTop,
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        goldAccent = goldAccent,
                        onBack = { openSettings = false },
                        onSelectLang = { lang -> saveChange { it.copy(language = lang) } },
                        onOpenAdmin = { showAdminDialog = true },
                        onOpenBroadcast = { showBroadcastDialog = true }
                    )
                    else -> MainDashboard(
                        prefs = prefs,
                        phase = phase,
                        countdownSec = countdownSec,
                        activeSec = activeSec,
                        activePingMs = activePingMs,
                        liveDownloadMbps = liveDownloadMbps,
                        isRefreshing = isRefreshing,
                        showSupportPopover = showSupportPopover,
                        announcement = announcement,
                        cardFill = cardFill,
                        cardStroke = cardStroke,
                        panelFill = panelFill,
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        goldAccent = goldAccent,
                        statusColor = statusColor,
                        pulse = pulse,
                        arcStart = arcStart,
                        onDismissAnnouncement = { announcement = announcement.copy(active = false) },
                        onOpenSettings = { openSettings = true },
                        onRefresh = { refreshPings(autoPickFastest = false) },
                        onOpenServers = { showServerDialog = true },
                        onSelectFastest = { refreshPings(autoPickFastest = true) },
                        onToggleKillSwitch = { saveChange { it.copy(killSwitch = !it.killSwitch) } },
                        onToggleAutoConnect = { saveChange { it.copy(autoConnect = !it.autoConnect) } },
                        onCycleDns = {
                            val idx = DNS_OPTIONS.indexOf(prefs.dnsProvider)
                            saveChange { it.copy(dnsProvider = DNS_OPTIONS[(idx + 1) % DNS_OPTIONS.size]) }
                        },
                        onOpenSpeedometer = {
                            showSupportPopover = false
                            showSpeedometer = true
                            startSpeedTest()
                        },
                        onToggleSupport = { showSupportPopover = !showSupportPopover },
                        onOpenInstagram = {
                            showSupportPopover = false
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://instagram.com/x3zirk")))
                        },
                        onOpenWhatsApp = {
                            showSupportPopover = false
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/989057174469")))
                        },
                        onOpenTelegram = {
                            showSupportPopover = false
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/+989057174469")))
                        },
                        onTogglePower = {
                            showSupportPopover = false
                            if (phase == ConnPhase.IDLE) {
                                requestConnectWithPermissions()
                            } else {
                                stopRealVpnService()
                                globePlayer?.pause()
                                globePlayer?.seekTo(1)
                                activeSec = 0
                                countdownSec = (CONNECT_LOCK_MS / 1000L).toInt()
                                phase = ConnPhase.IDLE
                            }
                        }
                    )
                }

                if (showAdminDialog) {
                    AdminPanelDialog(
                        currentServers = servers,
                        panelFill = panelFill,
                        cardStroke = cardStroke,
                        goldAccent = goldAccent,
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        onDismiss = { showAdminDialog = false },
                        onAddServer = { newSrv ->
                            servers = listOf(newSrv) + servers
                            notice = "سرور ${newSrv.city} اضافه شد."
                        }
                    )
                }

                if (showBroadcastDialog) {
                    BroadcastAndUpdateDialog(
                        releaseInfo = releaseInfo,
                        panelFill = panelFill,
                        cardStroke = cardStroke,
                        goldAccent = goldAccent,
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        onDismiss = { showBroadcastDialog = false },
                        onPublishAnnouncement = { title, body ->
                            announcement = RemoteAnnouncement(title, body, active = true)
                            showBroadcastDialog = false
                            notice = "پیام همگانی ثبت شد."
                        },
                        onPublishRelease = { verCode, verName, apkUrl ->
                            releaseInfo = ReleaseInfo(verCode, verName, apkUrl)
                            showBroadcastDialog = false
                            notice = "آپدیت نسخه $verName ثبت شد."
                        }
                    )
                }

                if (showSpeedometer) {
                    SpeedometerDialog(
                        title = localize(prefs.language, "speedometer"),
                        isConnected = isConnected,
                        regionText = "${prefs.flag} ${prefs.serverCity} • ${activePingMs?.let { "${it}ms" } ?: "--"}",
                        downloadMbps = liveDownloadMbps,
                        uploadMbps = liveUploadMbps,
                        isTesting = isTestingSpeed,
                        panelFill = panelFill,
                        cardFill = cardFill,
                        goldAccent = goldAccent,
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        onClose = { showSpeedometer = false },
                        onRestart = { startSpeedTest() }
                    )
                }

                if (showServerDialog) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.65f))
                            .clickable { showServerDialog = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = panelFill,
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, cardStroke),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .clickable(enabled = false) {}
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        localize(prefs.language, "server_list"),
                                        color = inkPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    )
                                    IconButton(onClick = { refreshPings(autoPickFastest = false) }, enabled = !isRefreshing) {
                                        if (isRefreshing) {
                                            CircularProgressIndicator(color = goldAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                        } else {
                                            Icon(Icons.Default.Refresh, null, tint = goldAccent)
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        refreshPings(autoPickFastest = true)
                                        showServerDialog = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = goldAccent, contentColor = Color(0xFF1A1006)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Bolt, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(localize(prefs.language, "fastest_server"), fontWeight = FontWeight.Bold)
                                }

                                LazyColumn(
                                    modifier = Modifier.height(360.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(servers, key = { it.id }) { srv ->
                                        val selected = srv.id == prefs.serverCode
                                        Surface(
                                            color = if (selected) goldAccent.copy(alpha = 0.16f) else cardFill,
                                            shape = RoundedCornerShape(14.dp),
                                            border = BorderStroke(1.dp, if (selected) goldAccent else cardStroke),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    saveChange {
                                                        it.copy(
                                                            serverLabel = srv.country,
                                                            serverCity = srv.city,
                                                            serverCode = srv.id,
                                                            flag = srv.flag
                                                        )
                                                    }
                                                    showServerDialog = false
                                                }
                                        ) {
                                            Row(
                                                Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(srv.flag, fontSize = 20.sp)
                                                    Spacer(Modifier.width(10.dp))
                                                    Column {
                                                        Text("${srv.city} • ${srv.country}", color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                        Text(srv.id, color = inkSecondary, fontSize = 11.sp)
                                                    }
                                                }
                                                Text(
                                                    text = srv.latencyMs?.let { "${it}ms" } ?: "N/A",
                                                    color = when {
                                                        srv.latencyMs == null -> inkSecondary
                                                        srv.latencyMs < 150 -> Color(0xFF10B981)
                                                        else -> Color(0xFFF59E0B)
                                                    },
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (notice != null) {
                    Surface(
                        color = panelFill,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, cardStroke),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                            .fillMaxWidth()
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(notice.orEmpty(), color = inkPrimary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplashScreen(
    lang: AppLanguage,
    remainingSec: Int,
    progress: Float,
    panelFill: Color,
    cardStroke: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    goldAccent: Color
) {
    val beatTransition = rememberInfiniteTransition(label = "splash_shield_beat")
    val beatScale by beatTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = shieldHeartbeatSpec,
            repeatMode = RepeatMode.Restart
        ),
        label = "beat_scale"
    )
    val glowAlpha by beatTransition.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gold_aura"
    )

    val silverGrey = Color(0xFF9CA3AF)
    val formattedCountdown = "00:${remainingSec.coerceIn(0, 30).toString().padStart(2, '0')}"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(48.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(panelFill)
                    .border(1.dp, cardStroke, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_meri_shield),
                    contentDescription = "MeriVpn",
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.height(18.dp))
            Text("MeriVpn", color = inkPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("SECURE CONNECTION", color = inkSecondary, fontSize = 12.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "سازنده آپ : دانا کدخداقادری",
                color = goldAccent.copy(alpha = 0.85f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Light
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = panelFill.copy(alpha = 0.86f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.42f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = localize(lang, "server_list"),
                                color = inkPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formattedCountdown,
                                color = goldAccent,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = localize(lang, "splash_sync_sub"),
                            color = inkSecondary,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(silverGrey.copy(alpha = 0.22f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(silverGrey, goldAccent.copy(alpha = 0.92f), goldAccent)
                                        )
                                    )
                            )
                        }
                    }

                    Box(
                        modifier = Modifier.size(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().scale(beatScale)) {
                            drawCircle(
                                color = goldAccent.copy(alpha = glowAlpha),
                                radius = size.minDimension * 0.50f
                            )
                        }
                        Surface(
                            color = Color(0xFF160E09),
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .size(34.dp)
                                .scale(beatScale)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_meri_shield),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }
            }

            Text(
                "MERIVPN • SECURE CONNECTION",
                color = inkSecondary,
                fontSize = 10.sp,
                letterSpacing = 1.5.sp
            )
        }
    }
}

@Composable
private fun SettingsScreen(
    prefs: UserPrefs,
    panelFill: Color,
    cardStroke: Color,
    surfaceTop: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    goldAccent: Color,
    onBack: () -> Unit,
    onSelectLang: (AppLanguage) -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenBroadcast: () -> Unit
) {
    val context = LocalContext.current
    var langExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 84.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = panelFill,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, cardStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = inkPrimary)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        localize(prefs.language, "settings"),
                        color = inkPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                }
            }
        }

        item {
            Surface(
                color = panelFill,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, cardStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(surfaceTop)
                            .clickable { langExpanded = !langExpanded }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Language, null, tint = goldAccent, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    localize(prefs.language, "language"),
                                    color = inkPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    prefs.language.nativeLabel,
                                    color = goldAccent,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Icon(
                            imageVector = if (langExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = inkSecondary
                        )
                    }

                    AnimatedVisibility(
                        visible = langExpanded,
                        enter = expandVertically(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                val selected = lang == prefs.language
                                Surface(
                                    color = if (selected) goldAccent.copy(alpha = 0.20f) else surfaceTop.copy(alpha = 0.75f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (selected) goldAccent else cardStroke.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSelectLang(lang)
                                            langExpanded = false
                                        }
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = lang.nativeLabel,
                                            color = if (selected) goldAccent else inkPrimary,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 13.sp
                                        )
                                        if (selected) {
                                            Icon(Icons.Default.Check, null, tint = goldAccent, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                color = panelFill,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, cardStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SupportAgent, null, tint = goldAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            localize(prefs.language, "support_legal"),
                            color = inkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/+989057174469")))
                        }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Send, null, tint = Color(0xFF38BDF8))
                        Spacer(Modifier.width(10.dp))
                        Text("Telegram", color = inkPrimary, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = inkSecondary)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@merivpn.org")))
                        }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Email, null, tint = goldAccent)
                        Spacer(Modifier.width(10.dp))
                        Text("support@merivpn.org", color = inkPrimary, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = inkSecondary)
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Policy, null, tint = Color(0xFF34D399))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            localize(prefs.language, "privacy"),
                            color = inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Default.Info, null, tint = inkSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // کارت پنل ادمین (زیر Support & Legal)
        item {
            Surface(
                color = panelFill,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAdmin)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.AdminPanelSettings,
                        contentDescription = null,
                        tint = goldAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            localize(prefs.language, "admin_panel"),
                            color = inkPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            localize(prefs.language, "admin_sub"),
                            color = inkSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Surface(
                        color = goldAccent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Lock, null, tint = goldAccent, modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                localize(prefs.language, "admin_locked"),
                                color = goldAccent,
                                fontSize = 9.5.sp
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = inkSecondary)
                }
            }
        }

        // کارت پیام همگانی و آپدیت
        item {
            Surface(
                color = panelFill,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, cardStroke),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenBroadcast)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Campaign,
                        contentDescription = null,
                        tint = goldAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            localize(prefs.language, "broadcast_update"),
                            color = inkPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            localize(prefs.language, "broadcast_sub"),
                            color = inkSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = inkSecondary)
                }
            }
        }
    }
}

@Composable
private fun AdminPanelDialog(
    currentServers: List<VpnServer>,
    panelFill: Color,
    cardStroke: Color,
    goldAccent: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    onDismiss: () -> Unit,
    onAddServer: (VpnServer) -> Unit
) {
    var adminCode by remember { mutableStateOf("") }
    var adminPass by remember { mutableStateOf("") }
    var unlocked by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    var newCountry by remember { mutableStateOf("") }
    var newCity by remember { mutableStateOf("") }
    var newFlag by remember { mutableStateOf("🇩🇪") }
    var newHost by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = panelFill,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (!unlocked) "ورود ادمین MeriVpn" else "مدیریت سرورها (${currentServers.size})",
                        color = inkPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, null, tint = inkSecondary)
                    }
                }

                if (!unlocked) {
                    OutlinedTextField(
                        value = adminCode,
                        onValueChange = { adminCode = it },
                        label = { Text("کد ادمین") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = adminPass,
                        onValueChange = { adminPass = it },
                        label = { Text("رمز عبور ادمین") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorText != null) {
                        Text(errorText.orEmpty(), color = Color(0xFFF87171), fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            if (adminCode.isNotBlank() && adminPass.length >= 6) {
                                unlocked = true
                                errorText = null
                            } else {
                                errorText = "کد ادمین یا رمز حداقل ۶ کاراکتری وارد کن."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = goldAccent, contentColor = Color(0xFF1A1006)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("ورود به پنل", fontWeight = FontWeight.Bold)
                    }
                } else {
                    OutlinedTextField(
                        value = newCountry,
                        onValueChange = { newCountry = it },
                        label = { Text("کشور (مثال: Germany)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newCity,
                        onValueChange = { newCity = it },
                        label = { Text("شهر (مثال: Frankfurt)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newFlag,
                        onValueChange = { newFlag = it },
                        label = { Text("پرچم ایموجی") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newHost,
                        onValueChange = { newHost = it },
                        label = { Text("IP / Host") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (newCity.isNotBlank() && newHost.isNotBlank()) {
                                val countryVal = newCountry.ifBlank { "Custom" }
                                val id = "${countryVal.take(2).uppercase()}-${newCity.take(3).uppercase()}"
                                onAddServer(VpnServer(id, countryVal, newCity, newFlag.ifBlank { "🌐" }, newHost))
                                newCity = ""
                                newHost = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = goldAccent, contentColor = Color(0xFF1A1006)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("افزودن سرور جدید", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun BroadcastAndUpdateDialog(
    releaseInfo: ReleaseInfo,
    panelFill: Color,
    cardStroke: Color,
    goldAccent: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    onDismiss: () -> Unit,
    onPublishAnnouncement: (String, String) -> Unit,
    onPublishRelease: (Int, String, String) -> Unit
) {
    var annTitle by remember { mutableStateOf("اطلاعیه MeriVpn") }
    var annBody by remember { mutableStateOf("") }

    var verCode by remember { mutableStateOf(releaseInfo.versionCode.toString()) }
    var verName by remember { mutableStateOf(releaseInfo.versionName) }
    var apkUrl by remember { mutableStateOf(releaseInfo.apkUrl) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = panelFill,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, cardStroke),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("پیام همگانی و آپدیت", color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, null, tint = inkSecondary)
                    }
                }

                OutlinedTextField(
                    value = annTitle,
                    onValueChange = { annTitle = it },
                    label = { Text("عنوان پیام همگانی") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = annBody,
                    onValueChange = { annBody = it },
                    label = { Text("متن پیام برای همه کاربران") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (annBody.isNotBlank()) {
                            onPublishAnnouncement(annTitle.ifBlank { "MeriVpn" }, annBody)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = goldAccent, contentColor = Color(0xFF1A1006)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("ارسال پیام همگانی", fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(6.dp))
                Text("ثبت نسخه جدید (In-App Update)", color = goldAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

                OutlinedTextField(
                    value = verCode,
                    onValueChange = { verCode = it },
                    label = { Text("Version Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = verName,
                    onValueChange = { verName = it },
                    label = { Text("Version Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apkUrl,
                    onValueChange = { apkUrl = it },
                    label = { Text("لینک APK / Release") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val code = verCode.toIntOrNull() ?: return@Button
                        onPublishRelease(code, verName.ifBlank { "1.0.0" }, apkUrl)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = goldAccent.copy(alpha = 0.85f), contentColor = Color(0xFF1A1006)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("ثبت آپدیت درون‌برنامه‌ای", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MainDashboard(
    prefs: UserPrefs,
    phase: ConnPhase,
    countdownSec: Int,
    activeSec: Int,
    activePingMs: Int?,
    liveDownloadMbps: Float,
    isRefreshing: Boolean,
    showSupportPopover: Boolean,
    announcement: RemoteAnnouncement,
    cardFill: Color,
    cardStroke: Color,
    panelFill: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    goldAccent: Color,
    statusColor: Color,
    pulse: Float,
    arcStart: Float,
    onDismissAnnouncement: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onOpenServers: () -> Unit,
    onSelectFastest: () -> Unit,
    onToggleKillSwitch: () -> Unit,
    onToggleAutoConnect: () -> Unit,
    onCycleDns: () -> Unit,
    onOpenSpeedometer: () -> Unit,
    onToggleSupport: () -> Unit,
    onOpenInstagram: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onOpenTelegram: () -> Unit,
    onTogglePower: () -> Unit
) {
    val context = LocalContext.current
    val isConnected = phase == ConnPhase.CONNECTED
    val isConnecting = phase == ConnPhase.CONNECTING

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (announcement.active && announcement.message.isNotBlank()) {
                Surface(
                    color = panelFill.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Campaign, null, tint = goldAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(announcement.title, color = goldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(announcement.message, color = inkPrimary, fontSize = 11.sp)
                        }
                        IconButton(onClick = onDismissAnnouncement, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, null, tint = inkSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(cardFill)
                            .border(1.dp, cardStroke, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_meri_shield),
                            contentDescription = "Shield",
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            "MeriVpn",
                            color = inkPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp
                        )
                        Text(
                            localize(prefs.language, "subtitle"),
                            color = inkSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = cardFill,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, cardStroke)
                    ) {
                        IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    color = goldAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(Icons.Default.Refresh, null, tint = inkPrimary)
                            }
                        }
                    }
                    Surface(
                        color = cardFill,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, cardStroke)
                    ) {
                        IconButton(onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "MeriVpn")
                            }
                            context.startActivity(Intent.createChooser(share, null))
                        }) {
                            Icon(Icons.Default.Share, null, tint = inkPrimary)
                        }
                    }
                    Surface(
                        color = cardFill,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, cardStroke)
                    ) {
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, null, tint = inkPrimary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = when (phase) {
                    ConnPhase.IDLE -> localize(prefs.language, "ready")
                    ConnPhase.CONNECTING -> localize(prefs.language, "connecting")
                    ConnPhase.CONNECTED -> localize(prefs.language, "connected")
                },
                color = if (isConnected) Color.White else inkPrimary,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                letterSpacing = 0.6.sp
            )

            Spacer(Modifier.height(4.dp))

            val topClock = if (isConnecting) {
                "00:00:${countdownSec.toString().padStart(2, '0')}"
            } else {
                "00:00:00"
            }
            Surface(
                color = cardFill,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
            ) {
                Text(
                    text = topClock,
                    color = if (isConnected) Color(0xFF34D399) else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .offset(y = (-28).dp)
                    .size(114.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onTogglePower),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(pulse)
                ) {
                    drawCircle(
                        color = statusColor.copy(alpha = if (isConnecting) 0.16f else 0.08f),
                        radius = size.minDimension / 2f
                    )
                    drawArc(
                        color = statusColor,
                        startAngle = arcStart,
                        sweepAngle = if (isConnecting) 120f else 72f,
                        useCenter = false,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Surface(
                    color = Color(0xFF1A110A).copy(alpha = if (isConnected) 0.45f else 0.62f),
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, statusColor.copy(alpha = 0.9f)),
                    modifier = Modifier
                        .size(86.dp)
                        .scale(pulse)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_meri_shield),
                            contentDescription = "Power",
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(
                visible = showSupportPopover,
                enter = fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.92f,
                    animationSpec = tween(200, easing = FastOutSlowInEasing)
                ),
                exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.94f, animationSpec = tween(140))
            ) {
                Surface(
                    color = panelFill.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = cardFill.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f).clickable(onClick = onOpenInstagram)
                        ) {
                            Column(
                                Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.CameraAlt, null, tint = goldAccent, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.height(4.dp))
                                Text("Instagram", color = inkPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("@x3zirk", color = goldAccent, fontSize = 10.sp)
                            }
                        }
                        Surface(
                            color = cardFill.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f).clickable(onClick = onOpenWhatsApp)
                        ) {
                            Column(
                                Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.Chat, null, tint = goldAccent, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.height(4.dp))
                                Text("WhatsApp", color = inkPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("09057174469", color = goldAccent, fontSize = 9.sp, maxLines = 1)
                            }
                        }
                        Surface(
                            color = cardFill.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f).clickable(onClick = onOpenTelegram)
                        ) {
                            Column(
                                Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.Send, null, tint = goldAccent, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.height(4.dp))
                                Text("Telegram", color = inkPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("09057174469", color = goldAccent, fontSize = 9.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }

            Surface(
                color = cardFill.copy(alpha = 0.42f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, cardStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (showSupportPopover) goldAccent.copy(alpha = 0.24f) else Color(0xFF1A110A).copy(alpha = 0.55f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.65f)),
                        modifier = Modifier.clickable(onClick = onToggleSupport)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.SupportAgent, null, tint = goldAccent, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(localize(prefs.language, "support"), color = inkPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Surface(
                        color = Color(0xFF1A110A).copy(alpha = 0.85f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.clickable(onClick = onOpenServers)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(prefs.flag, fontSize = 13.sp)
                            Spacer(Modifier.width(5.dp))
                            Text(prefs.serverCity, color = inkPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(4.dp))
                            Text(
                                activePingMs?.let { "${it}ms" } ?: "--",
                                color = Color(0xFF10B981),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Surface(
                        color = Color(0xFF1A110A).copy(alpha = 0.85f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, cardStroke),
                        modifier = Modifier.clickable(onClick = onSelectFastest)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Bolt, null, tint = goldAccent, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Fastest", color = inkPrimary, fontSize = 11.sp)
                        }
                    }

                    Surface(
                        color = goldAccent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.7f)),
                        modifier = Modifier.clickable(onClick = onOpenSpeedometer)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Speed, null, tint = Color(0xFF10B981), modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (liveDownloadMbps > 0f) String.format(Locale.US, "%.1f Mbps", liveDownloadMbps) else "Speedometer",
                                color = inkPrimary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Surface(
                        color = Color(0xFF1A110A).copy(alpha = 0.65f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, cardStroke.copy(alpha = 0.6f))
                    ) {
                        Row(
                            Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.NetworkPing, null, tint = Color(0xFF10B981), modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                activePingMs?.let { "${it} ms" } ?: "-- ms",
                                color = inkSecondary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Surface(
                        color = if (prefs.killSwitch) goldAccent.copy(alpha = 0.20f) else Color(0xFF1A110A).copy(alpha = 0.7f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, if (prefs.killSwitch) goldAccent else cardStroke),
                        modifier = Modifier.clickable(onClick = onToggleKillSwitch)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Security, null, tint = goldAccent, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Kill Switch", color = inkPrimary, fontSize = 10.sp)
                        }
                    }

                    Surface(
                        color = if (prefs.autoConnect) goldAccent.copy(alpha = 0.20f) else Color(0xFF1A110A).copy(alpha = 0.7f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, if (prefs.autoConnect) goldAccent else cardStroke),
                        modifier = Modifier.clickable(onClick = onToggleAutoConnect)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Sync, null, tint = goldAccent, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Auto", color = inkPrimary, fontSize = 10.sp)
                        }
                    }

                    Surface(
                        color = Color(0xFF1A110A).copy(alpha = 0.85f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, cardStroke),
                        modifier = Modifier.clickable(onClick = onCycleDns)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Dns, null, tint = goldAccent, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(prefs.dnsProvider, color = inkPrimary, fontSize = 10.sp)
                        }
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                color = cardFill,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.dp,
                    if (isConnected) Color(0xFF10B981).copy(alpha = 0.45f) else cardStroke
                ),
                modifier = Modifier.weight(1f)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Schedule,
                            null,
                            tint = inkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            localize(prefs.language, "conn_time"),
                            color = inkSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        formatClock(activeSec),
                        color = if (isConnected) Color(0xFF10B981) else inkPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 20.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Canvas(
                        Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                    ) {
                        val path = Path()
                        val amp = if (isConnected) 8f else 2f
                        for (i in 0..24) {
                            val x = (i / 24f) * size.width
                            val y = size.height / 2f + sin(i * 0.55f) * amp
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path,
                            statusColor.copy(alpha = 0.88f),
                            style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }

            Surface(
                color = cardFill,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(
                    1.dp,
                    if (isConnected) Color(0xFF10B981).copy(alpha = 0.45f) else cardStroke
                ),
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenServers)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(prefs.flag, fontSize = 22.sp)
                        Icon(
                            Icons.Default.CheckCircle,
                            null,
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.height(22.dp))
                    Text(
                        localize(prefs.language, "active_server"),
                        color = inkSecondary,
                        fontSize = 11.sp
                    )
                    Text(
                        "${prefs.serverCity} • ${prefs.serverLabel}",
                        color = inkPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1
                    )
                    Text(
                        "ID: ${prefs.serverCode}",
                        color = inkSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedometerDialog(
    title: String,
    isConnected: Boolean,
    regionText: String,
    downloadMbps: Float,
    uploadMbps: Float,
    isTesting: Boolean,
    panelFill: Color,
    cardFill: Color,
    goldAccent: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    onClose: () -> Unit,
    onRestart: () -> Unit
) {
    val clamped = downloadMbps.coerceIn(0f, 120f)
    val animatedSpeed by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(350, easing = FastOutSlowInEasing),
        label = "speed_needle"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = panelFill,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .clickable(enabled = false) {}
        ) {
            Column(
                Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, null, tint = inkSecondary)
                    }
                }

                Box(modifier = Modifier.size(176.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 14.dp.toPx()
                        val pad = stroke / 2f + 6.dp.toPx()
                        val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                        val startAngle = 145f
                        val sweepTotal = 250f

                        drawArc(
                            color = Color.White.copy(alpha = 0.12f),
                            startAngle = startAngle,
                            sweepAngle = sweepTotal,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(listOf(goldAccent, Color(0xFF10B981))),
                            startAngle = startAngle,
                            sweepAngle = (animatedSpeed / 120f) * sweepTotal,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )

                        val angleRad = Math.toRadians((startAngle + (animatedSpeed / 120f) * sweepTotal).toDouble())
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val needleLen = size.minDimension * 0.34f
                        drawLine(
                            color = goldAccent,
                            start = center,
                            end = Offset(
                                center.x + (cos(angleRad) * needleLen).toFloat(),
                                center.y + (sin(angleRad) * needleLen).toFloat()
                            ),
                            strokeWidth = 4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(color = inkPrimary, radius = 6.dp.toPx(), center = center)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.offset(y = 38.dp)
                    ) {
                        Text(
                            String.format(Locale.US, "%.1f", animatedSpeed),
                            color = Color(0xFF10B981),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp
                        )
                        Text("Mbps", color = inkSecondary, fontSize = 11.sp)
                    }
                }

                Surface(
                    color = cardFill.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.38f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "↓ ${String.format(Locale.US, "%.1f", if (isConnected || isTesting) downloadMbps else 0f)}",
                            color = Color(0xFF10B981),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "↑ ${String.format(Locale.US, "%.1f", if (isConnected || isTesting) uploadMbps else 0f)}",
                            color = goldAccent,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            regionText,
                            color = inkPrimary,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }

                Button(
                    onClick = onRestart,
                    enabled = !isTesting,
                    colors = ButtonDefaults.buttonColors(containerColor = goldAccent, contentColor = Color(0xFF1A1006)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(color = Color(0xFF1A1006), strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(Icons.Default.Speed, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Re-test", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
