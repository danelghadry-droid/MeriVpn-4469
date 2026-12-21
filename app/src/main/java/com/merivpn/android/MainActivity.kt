package com.merivpn.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.KeyframesSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.ceil
import kotlin.math.sin

private const val PREFS_NAME = "merivpn_prefs"
private const val CONNECT_LOCK_MS = 23_000L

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
    val name: String,
    val flag: String,
    val host: String,
    val port: Int = 443,
    val latencyMs: Int? = null
)

private val SERVER_LIST = listOf(
    VpnServer("3081", "Netherlands", "🇳🇱", "1.1.1.1", 443),
    VpnServer("2042", "Germany", "🇩🇪", "8.8.8.8", 443),
    VpnServer("1109", "Finland", "🇫🇮", "9.9.9.9", 443)
)

private val DNS_OPTIONS = listOf("Cloudflare", "Quad9", "Google")

private data class UserPrefs(
    val language: AppLanguage = AppLanguage.EN,
    val serverLabel: String = "Netherlands",
    val serverCode: String = "3081",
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
        AppLanguage.FA -> "لیست سرورها"
        AppLanguage.CKB -> "لیستی ڕاژەکارەکان"
        AppLanguage.AR -> "قائمة الخوادم"
        AppLanguage.FR -> "Liste des serveurs"
        AppLanguage.DE -> "Serverliste"
        AppLanguage.ES -> "Lista de servidores"
        AppLanguage.TR -> "Sunucu listesi"
        AppLanguage.RU -> "Список серверов"
        AppLanguage.ZH -> "服务器列表"
        AppLanguage.EN -> "Server list"
    }
    "fastest_server" -> when (lang) {
        AppLanguage.FA -> "سریع‌ترین سرور"
        AppLanguage.CKB -> "خێراترین ڕاژەکار"
        AppLanguage.AR -> "أسرع خادم"
        AppLanguage.FR -> "Serveur le plus rapide"
        AppLanguage.DE -> "Schnellster Server"
        AppLanguage.ES -> "Servidor más rápido"
        AppLanguage.TR -> "En hızlı sunucu"
        AppLanguage.RU -> "Быстрейший сервер"
        AppLanguage.ZH -> "最快服务器"
        AppLanguage.EN -> "Fastest server"
    }
    "ping_updated" -> when (lang) {
        AppLanguage.FA -> "پینگ به‌روزرسانی شد."
        AppLanguage.CKB -> "پینگ نوێکرایەوە."
        AppLanguage.AR -> "تم تحديث البنغ."
        AppLanguage.FR -> "Ping mis à jour."
        AppLanguage.DE -> "Ping aktualisiert."
        AppLanguage.ES -> "Ping actualizado."
        AppLanguage.TR -> "Ping güncellendi."
        AppLanguage.RU -> "Пинг обновлён."
        AppLanguage.ZH -> "延迟已更新。"
        AppLanguage.EN -> "Ping updated."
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
        serverCode = sp.getString("server_id", "3081") ?: "3081",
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
        val start = System.currentTimeMillis()
        val ms = runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(srv.host, srv.port), 1500)
                (System.currentTimeMillis() - start).toInt()
            }
        }.getOrNull()
        srv.copy(latencyMs = ms)
    }.sortedBy { it.latencyMs ?: Int.MAX_VALUE }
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
        1.036f at 160 using FastOutSlowInEasing
        1.006f at 320
        1.024f at 480 using FastOutSlowInEasing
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

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var openSettings by rememberSaveable { mutableStateOf(false) }

    var phase by remember { mutableStateOf(ConnPhase.IDLE) }
    var countdownSec by rememberSaveable { mutableIntStateOf((CONNECT_LOCK_MS / 1000L).toInt()) }
    var activeSec by rememberSaveable { mutableIntStateOf(0) }
    var autoConnectTriggered by rememberSaveable { mutableStateOf(false) }

    var notice by remember { mutableStateOf<String?>(null) }
    var globePlayer by remember { mutableStateOf<VideoView?>(null) }

    val isConnected = phase == ConnPhase.CONNECTED
    val isConnecting = phase == ConnPhase.CONNECTING
    val activePingMs = servers.firstOrNull { it.id == prefs.serverCode }?.latencyMs

    fun refreshPings() {
        if (isRefreshing) return
        scope.launch {
            isRefreshing = true
            servers = pingServers(servers)
            isRefreshing = false
            notice = localize(prefs.language, "ping_updated")
        }
    }

    LaunchedEffect(Unit) {
        delay(1200L)
        showSplash = false
        servers = pingServers(SERVER_LIST)
        if (prefs.autoConnect && !autoConnectTriggered && phase == ConnPhase.IDLE) {
            autoConnectTriggered = true
            activeSec = 0
            countdownSec = (CONNECT_LOCK_MS / 1000L).toInt()
            phase = ConnPhase.CONNECTING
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
                }
            }
            ConnPhase.IDLE -> countdownSec = (CONNECT_LOCK_MS / 1000L).toInt()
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
                    showSplash -> SplashScreen(panelFill, cardStroke, inkPrimary, inkSecondary)
                    openSettings -> SettingsScreen(
                        prefs = prefs,
                        panelFill = panelFill,
                        cardStroke = cardStroke,
                        surfaceTop = surfaceTop,
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        goldAccent = goldAccent,
                        onBack = { openSettings = false },
                        onSelectLang = { lang -> saveChange { it.copy(language = lang) } }
                    )
                    else -> MainDashboard(
                        prefs = prefs,
                        phase = phase,
                        countdownSec = countdownSec,
                        activeSec = activeSec,
                        activePingMs = activePingMs,
                        isRefreshing = isRefreshing,
                        cardFill = cardFill,
                        cardStroke = cardStroke,
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        goldAccent = goldAccent,
                        statusColor = statusColor,
                        pulse = pulse,
                        arcStart = arcStart,
                        onOpenSettings = { openSettings = true },
                        onRefresh = { refreshPings() },
                        onOpenServers = { showServerDialog = true },
                        onSelectFastest = {
                            scope.launch {
                                isRefreshing = true
                                val checked = pingServers(servers)
                                servers = checked
                                isRefreshing = false
                                val best = checked.firstOrNull { it.latencyMs != null }
                                if (best != null) {
                                    saveChange {
                                        it.copy(serverLabel = best.name, serverCode = best.id, flag = best.flag)
                                    }
                                } else {
                                    notice = localize(prefs.language, "ping_updated")
                                }
                            }
                        },
                        onToggleKillSwitch = {
                            saveChange { it.copy(killSwitch = !it.killSwitch) }
                        },
                        onToggleAutoConnect = {
                            saveChange { it.copy(autoConnect = !it.autoConnect) }
                        },
                        onCycleDns = {
                            val idx = DNS_OPTIONS.indexOf(prefs.dnsProvider)
                            val nextDns = DNS_OPTIONS[(idx + 1) % DNS_OPTIONS.size]
                            saveChange { it.copy(dnsProvider = nextDns) }
                        },
                        onTogglePower = {
                            if (phase == ConnPhase.IDLE) {
                                activeSec = 0
                                countdownSec = (CONNECT_LOCK_MS / 1000L).toInt()
                                phase = ConnPhase.CONNECTING
                            } else {
                                globePlayer?.pause()
                                globePlayer?.seekTo(1)
                                activeSec = 0
                                countdownSec = (CONNECT_LOCK_MS / 1000L).toInt()
                                phase = ConnPhase.IDLE
                            }
                        }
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
                                        fontSize = 18.sp
                                    )
                                    IconButton(onClick = { refreshPings() }, enabled = !isRefreshing) {
                                        if (isRefreshing) {
                                            CircularProgressIndicator(color = goldAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                        } else {
                                            Icon(Icons.Default.Refresh, null, tint = goldAccent)
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        val best = servers.minByOrNull { it.latencyMs ?: Int.MAX_VALUE }
                                        if (best != null) {
                                            saveChange {
                                                it.copy(serverLabel = best.name, serverCode = best.id, flag = best.flag)
                                            }
                                            showServerDialog = false
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = goldAccent, contentColor = Color(0xFF1A1006)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Bolt, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(localize(prefs.language, "fastest_server"), fontWeight = FontWeight.Bold)
                                }

                                servers.forEach { srv ->
                                    val selected = srv.id == prefs.serverCode
                                    Surface(
                                        color = if (selected) goldAccent.copy(alpha = 0.16f) else cardFill,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, if (selected) goldAccent else cardStroke),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                saveChange {
                                                    it.copy(serverLabel = srv.name, serverCode = srv.id, flag = srv.flag)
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
                                                    Text(srv.name, color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                                    Text("ID: ${srv.id}", color = inkSecondary, fontSize = 11.sp)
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
    panelFill: Color,
    cardStroke: Color,
    inkPrimary: Color,
    inkSecondary: Color
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(40.dp))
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
                    modifier = Modifier.size(84.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.height(18.dp))
            Text("MeriVpn", color = inkPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("SECURE CONNECTION", color = inkSecondary, fontSize = 12.sp, letterSpacing = 2.sp)
        }
        Text("MERIVPN • SECURE CONNECTION", color = inkSecondary, fontSize = 10.sp, letterSpacing = 1.5.sp)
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
    onSelectLang: (AppLanguage) -> Unit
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
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me")))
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
    }
}

@Composable
private fun MainDashboard(
    prefs: UserPrefs,
    phase: ConnPhase,
    countdownSec: Int,
    activeSec: Int,
    activePingMs: Int?,
    isRefreshing: Boolean,
    cardFill: Color,
    cardStroke: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    goldAccent: Color,
    statusColor: Color,
    pulse: Float,
    arcStart: Float,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onOpenServers: () -> Unit,
    onSelectFastest: () -> Unit,
    onToggleKillSwitch: () -> Unit,
    onToggleAutoConnect: () -> Unit,
    onCycleDns: () -> Unit,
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
                    .offset(y = (-48).dp)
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

        // نوار شبیه‌ساز جمع‌وجور (سرور، سریع‌ترین، پینگ، Kill Switch، Auto-Connect، DNS)
        Surface(
            color = cardFill,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, cardStroke),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                        Text(prefs.serverLabel, color = inkPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
                        prefs.serverLabel,
                        color = inkPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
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
