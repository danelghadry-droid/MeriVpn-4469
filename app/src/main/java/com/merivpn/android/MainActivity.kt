package com.merivpn.android

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import androidx.compose.ui.unit.IntOffset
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
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val PREFS_NAME = "danivpn_prefs"
private const val CONNECT_LOCK_MS = 23_000L

private enum class ConnPhase { IDLE, CONNECTING, CONNECTED }
private enum class RadialTool { VOUCHER, REFERRAL, USAGE, SPEED }

private enum class AppLanguage(val code: String, val isRtl: Boolean) {
    EN("en", false),
    FA("fa", true),
    CKB("ckb", true);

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

private data class UserPrefs(
    val language: AppLanguage = AppLanguage.EN,
    val serverLabel: String = "Netherlands",
    val serverCode: String = "3081",
    val flag: String = "🇳🇱",
    val referralCode: String = "DANI-4469",
    val invitedCount: Int = 0,
    val bonusDays: Int = 0,
    val redeemedVoucher: String = ""
)

private fun localize(lang: AppLanguage, en: String, fa: String, ckb: String): String =
    when (lang) {
        AppLanguage.EN -> en
        AppLanguage.FA -> fa
        AppLanguage.CKB -> ckb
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
        referralCode = sp.getString("ref_code", "DANI-4469") ?: "DANI-4469",
        invitedCount = sp.getInt("invited_count", 0),
        bonusDays = sp.getInt("bonus_days", 0),
        redeemedVoucher = sp.getString("voucher_code", "") ?: ""
    )
}

private fun writePrefs(context: Context, prefs: UserPrefs) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putString("lang_code", prefs.language.code)
        .putBoolean("is_persian", prefs.language == AppLanguage.FA)
        .putString("server_name", prefs.serverLabel)
        .putString("server_id", prefs.serverCode)
        .putString("flag", prefs.flag)
        .putString("ref_code", prefs.referralCode)
        .putInt("invited_count", prefs.invitedCount)
        .putInt("bonus_days", prefs.bonusDays)
        .putString("voucher_code", prefs.redeemedVoucher)
        .apply()
}

private fun formatClock(totalSeconds: Int): String {
    val h = (totalSeconds / 3600).toString().padStart(2, '0')
    val m = ((totalSeconds % 3600) / 60).toString().padStart(2, '0')
    val s = (totalSeconds % 60).toString().padStart(2, '0')
    return "$h:$m:$s"
}

private fun formatUsage(mb: Float): String =
    if (mb >= 1024f) String.format(Locale.US, "%.2f GB", mb / 1024f)
    else String.format(Locale.US, "%.1f MB", mb)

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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DaniVpnRoot() }
    }
}

@Composable
fun DaniVpnRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var prefs by remember { mutableStateOf(readPrefs(context)) }
    var servers by remember { mutableStateOf(SERVER_LIST) }
    var isRefreshing by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }

    var radialOpen by remember { mutableStateOf(false) }
    var activeTool by remember { mutableStateOf<RadialTool?>(null) }

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var openSettings by rememberSaveable { mutableStateOf(false) }

    var phase by remember { mutableStateOf(ConnPhase.IDLE) }
    var countdownSec by rememberSaveable { mutableIntStateOf((CONNECT_LOCK_MS / 1000L).toInt()) }
    var activeSec by rememberSaveable { mutableIntStateOf(0) }
    var usedMb by rememberSaveable { mutableFloatStateOf(0f) }
    var downMbps by rememberFloatStateOf(0f)
    var upMbps by rememberFloatStateOf(0f)

    var notice by remember { mutableStateOf<String?>(null) }
    var globePlayer by remember { mutableStateOf<VideoView?>(null) }

    val isConnected = phase == ConnPhase.CONNECTED
    val isConnecting = phase == ConnPhase.CONNECTING

    fun refreshPings() {
        if (isRefreshing) return
        scope.launch {
            isRefreshing = true
            servers = pingServers(servers)
            isRefreshing = false
            notice = localize(
                prefs.language,
                en = "Server pings updated.",
                fa = "پینگ سرورها به‌روزرسانی شد.",
                ckb = "پینگی ڕاژەکارەکان نوێکرایەوە."
            )
        }
    }

    LaunchedEffect(Unit) {
        delay(1200L)
        showSplash = false
        servers = pingServers(SERVER_LIST)
    }

    LaunchedEffect(phase, globePlayer) {
        when (phase) {
            ConnPhase.CONNECTING -> {
                downMbps = 0f
                upMbps = 0f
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
                    countdownSec = ceil(remaining / 1000.0).toInt()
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
                    val tick = activeSec % 7
                    downMbps = 18.4f + tick * 3.2f
                    upMbps = 6.1f + tick * 1.1f
                    usedMb += (downMbps + upMbps) / 8f
                }
            }
            ConnPhase.IDLE -> {
                downMbps = 0f
                upMbps = 0f
                countdownSec = (CONNECT_LOCK_MS / 1000L).toInt()
            }
        }
    }

    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2400L)
            notice = null
        }
    }

    fun saveChange(msg: String? = null, transform: (UserPrefs) -> UserPrefs) {
        val updated = transform(prefs)
        writePrefs(context, updated)
        prefs = updated
        notice = msg ?: localize(
            updated.language,
            en = "Preferences saved automatically.",
            fa = "تنظیمات به‌صورت خودکار ذخیره شد.",
            ckb = "ڕێکخستنەکان بە شێوەی خۆکار پاشەکەوت کران."
        )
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

    val anim = rememberInfiniteTransition(label = "power_anim")
    val pulse by anim.animateFloat(
        initialValue = if (isConnecting) 0.95f else 1.0f,
        targetValue = if (isConnecting) 1.12f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isConnecting) 750 else 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val arcStart by anim.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isConnecting) 1100 else 3600, easing = LinearEasing),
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
                        usedMb = usedMb,
                        downMbps = downMbps,
                        upMbps = upMbps,
                        radialOpen = radialOpen,
                        isRefreshing = isRefreshing,
                        cardFill = cardFill,
                        cardStroke = cardStroke,
                        panelFill = panelFill,
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        goldAccent = goldAccent,
                        statusColor = statusColor,
                        pulse = pulse,
                        arcStart = arcStart,
                        onOpenSettings = { openSettings = true },
                        onRefresh = { refreshPings() },
                        onOpenServers = { showServerDialog = true },
                        onToggleRadial = { radialOpen = !radialOpen },
                        onSelectTool = { tool ->
                            activeTool = tool
                            radialOpen = false
                        },
                        onTogglePower = {
                            radialOpen = false
                            if (phase == ConnPhase.IDLE) {
                                activeSec = 0
                                usedMb = 0f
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

                if (activeTool != null) {
                    RadialToolCard(
                        tool = activeTool!!,
                        prefs = prefs,
                        isConnected = isConnected,
                        usedMb = usedMb,
                        downMbps = downMbps,
                        upMbps = upMbps,
                        panelFill = panelFill,
                        cardFill = cardFill,
                        cardStroke = cardStroke,
                        goldAccent = goldAccent,
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        onClose = { activeTool = null },
                        onApplyVoucher = { code ->
                            val clean = code.trim().uppercase(Locale.US)
                            if (clean.isNotEmpty()) {
                                saveChange(
                                    msg = localize(
                                        prefs.language,
                                        en = "Voucher $clean applied (+7 days).",
                                        fa = "ووچر $clean فعال شد (+۷ روز).",
                                        ckb = "ڤۆوچەری $clean چالاک کرا (+٧ ڕۆژ)."
                                    )
                                ) {
                                    it.copy(
                                        redeemedVoucher = clean,
                                        bonusDays = it.bonusDays + 7
                                    )
                                }
                                activeTool = null
                            }
                        },
                        onCopyReferral = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("DaniVpn Referral", prefs.referralCode))
                            notice = localize(
                                prefs.language,
                                en = "Referral code copied.",
                                fa = "کد دعوت کپی شد.",
                                ckb = "کۆدی بانگهێشت کۆپی کرا."
                            )
                        },
                        onShareReferral = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "Join DaniVpn with my referral code: ${prefs.referralCode}")
                            }
                            context.startActivity(Intent.createChooser(share, null))
                        },
                        onSimulateInvite = {
                            saveChange(
                                msg = localize(
                                    prefs.language,
                                    en = "Referral reward added (+3 days).",
                                    fa = "پاداش دعوت ثبت شد (+۳ روز).",
                                    ckb = "خەڵاتی بانگهێشت تۆمار کرا (+٣ ڕۆژ)."
                                )
                            ) {
                                it.copy(
                                    invitedCount = it.invitedCount + 1,
                                    bonusDays = it.bonusDays + 3
                                )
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
                                        localize(prefs.language, "Server list", "لیست سرورها", "لیستی ڕاژەکارەکان"),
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
                                    Text(
                                        localize(prefs.language, "Fastest server", "سریع‌ترین سرور", "خێراترین ڕاژەکار"),
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
private fun MainDashboard(
    prefs: UserPrefs,
    phase: ConnPhase,
    countdownSec: Int,
    activeSec: Int,
    usedMb: Float,
    downMbps: Float,
    upMbps: Float,
    radialOpen: Boolean,
    isRefreshing: Boolean,
    cardFill: Color,
    cardStroke: Color,
    panelFill: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    goldAccent: Color,
    statusColor: Color,
    pulse: Float,
    arcStart: Float,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit,
    onOpenServers: () -> Unit,
    onToggleRadial: () -> Unit,
    onSelectTool: (RadialTool) -> Unit,
    onTogglePower: () -> Unit
) {
    val context = LocalContext.current
    val isConnected = phase == ConnPhase.CONNECTED
    val isConnecting = phase == ConnPhase.CONNECTING

    val spread by animateFloatAsState(
        targetValue = if (radialOpen) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "radial_spread"
    )
    val hubRotation by animateFloatAsState(
        targetValue = if (radialOpen) 45f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "hub_rot"
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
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
                            modifier = Modifier.size(40.dp).clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("DaniVpn", color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        Text(
                            localize(prefs.language, "Secure and stable connection", "اتصال امن و پایدار", "پەیوەندیی پارێزراو و جێگیر"),
                            color = inkSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = cardFill, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, cardStroke)) {
                        IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                            if (isRefreshing) {
                                CircularProgressIndicator(color = goldAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Default.Refresh, null, tint = inkPrimary)
                            }
                        }
                    }
                    Surface(color = cardFill, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, cardStroke)) {
                        IconButton(onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "DaniVpn")
                            }
                            context.startActivity(Intent.createChooser(share, null))
                        }) {
                            Icon(Icons.Default.Share, null, tint = inkPrimary)
                        }
                    }
                    Surface(color = cardFill, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, cardStroke)) {
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, null, tint = inkPrimary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = when (phase) {
                    ConnPhase.IDLE -> localize(prefs.language, "Ready to connect", "آماده اتصال", "ئامادەی پەیوەستبوون")
                    ConnPhase.CONNECTING -> localize(prefs.language, "Analyzing & rotating...", "در حال تحلیل و چرخش...", "لە کاتی شیکردنەوە و سووڕان...")
                    ConnPhase.CONNECTED -> localize(prefs.language, "Connected", "متصل شد", "پەیوەست بوو")
                },
                color = if (isConnected) Color.White else inkPrimary,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                letterSpacing = 0.6.sp
            )

            Spacer(Modifier.height(4.dp))

            val topClock = if (isConnecting) "00:00:${countdownSec.toString().padStart(2, '0')}" else "00:00:00"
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

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // دکمه سپر پاور (روشن/خاموش)
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePower),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.fillMaxSize().scale(pulse)) {
                        drawCircle(
                            color = statusColor.copy(alpha = if (isConnecting) 0.25f else 0.14f),
                            radius = size.minDimension / 2f
                        )
                        drawArc(
                            color = statusColor,
                            startAngle = arcStart,
                            sweepAngle = if (isConnecting) 130f else 75f,
                            useCenter = false,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Surface(
                        color = Color(0xFF1A110A).copy(alpha = 0.90f),
                        shape = CircleShape,
                        border = BorderStroke(1.5.dp, statusColor.copy(alpha = 0.85f)),
                        modifier = Modifier.size(68.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_meri_shield),
                                contentDescription = "Power",
                                modifier = Modifier.size(46.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }

                // هاب رادیکال کنار سپر پاور
                Box(
                    modifier = Modifier.size(164.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    val items = listOf(
                        Triple(RadialTool.VOUCHER, Icons.Default.CardGiftcard, -90.0),
                        Triple(RadialTool.REFERRAL, Icons.Default.GroupAdd, -55.0),
                        Triple(RadialTool.USAGE, Icons.Default.DataUsage, -25.0),
                        Triple(RadialTool.SPEED, Icons.Default.Speed, 0.0)
                    )
                    val radiusPx = 94f * spread

                    items.forEach { (tool, icon, angleDeg) ->
                        val rad = Math.toRadians(angleDeg)
                        val dx = (cos(rad) * radiusPx).roundToInt()
                        val dy = (sin(rad) * radiusPx).roundToInt()

                        AnimatedVisibility(
                            visible = radialOpen,
                            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                            exit = scaleOut(tween(150)) + fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .offset { IntOffset(dx, dy) }
                        ) {
                            Surface(
                                color = panelFill,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .size(46.dp)
                                    .clickable { onSelectTool(tool) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(icon, contentDescription = tool.name, tint = goldAccent, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }

                    Surface(
                        color = if (radialOpen) goldAccent else cardFill,
                        shape = CircleShape,
                        border = BorderStroke(1.2.dp, goldAccent.copy(alpha = 0.75f)),
                        modifier = Modifier
                            .size(56.dp)
                            .clickable(onClick = onToggleRadial)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (radialOpen) Icons.Default.Close else Icons.Default.Bolt,
                                contentDescription = "Tools",
                                tint = if (radialOpen) Color(0xFF1A1006) else goldAccent,
                                modifier = Modifier
                                    .size(24.dp)
                                    .rotate(hubRotation)
                            )
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Surface(
                color = cardFill,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, if (isConnected) Color(0xFF10B981).copy(alpha = 0.45f) else cardStroke),
                modifier = Modifier.weight(1f)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Schedule, null, tint = inkSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            localize(prefs.language, "Connection time", "زمان اتصال", "کاتی پەیوەندی"),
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
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isConnected) {
                            "↓ ${String.format(Locale.US, "%.1f", downMbps)} Mbps • ${formatUsage(usedMb)}"
                        } else {
                            formatUsage(usedMb)
                        },
                        color = goldAccent,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(6.dp))
                    Canvas(Modifier.fillMaxWidth().height(26.dp)) {
                        val path = Path()
                        val amp = if (isConnected) 8f else 2f
                        for (i in 0..24) {
                            val x = (i / 24f) * size.width
                            val y = size.height / 2f + sin(i * 0.55f) * amp
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, statusColor.copy(alpha = 0.88f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
            }

            Surface(
                color = cardFill,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, if (isConnected) Color(0xFF10B981).copy(alpha = 0.45f) else cardStroke),
                modifier = Modifier.weight(1f).clickable(onClick = onOpenServers)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(prefs.flag, fontSize = 22.sp)
                        Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.height(22.dp))
                    Text(
                        localize(prefs.language, "Active server", "سرور فعال", "ڕاژەکاری چالاک"),
                        color = inkSecondary,
                        fontSize = 11.sp
                    )
                    Text(prefs.serverLabel, color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        localize(prefs.language, "Server ID: ${prefs.serverCode}", "شناسه: ${prefs.serverCode}", "ناسنامەی ڕاژەکار: ${prefs.serverCode}"),
                        color = inkSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun RadialToolCard(
    tool: RadialTool,
    prefs: UserPrefs,
    isConnected: Boolean,
    usedMb: Float,
    downMbps: Float,
    upMbps: Float,
    panelFill: Color,
    cardFill: Color,
    cardStroke: Color,
    goldAccent: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    onClose: () -> Unit,
    onApplyVoucher: (String) -> Unit,
    onCopyReferral: () -> Unit,
    onShareReferral: () -> Unit,
    onSimulateInvite: () -> Unit
) {
    var codeInput by rememberSaveable { mutableStateOf(prefs.redeemedVoucher) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(onClick = onClose),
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
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val title = when (tool) {
                        RadialTool.VOUCHER -> localize(prefs.language, "Voucher code", "کد تخفیف / ووچر", "کۆدی داشکاندن / ڤۆوچەر")
                        RadialTool.REFERRAL -> localize(prefs.language, "Referral system", "سیستم دعوت", "سیستەمی بانگهێشت")
                        RadialTool.USAGE -> localize(prefs.language, "Data usage", "گزارش مصرف", "ڕاپۆرتی بەکارهێنان")
                        RadialTool.SPEED -> localize(prefs.language, "Live speed", "سرعت لحظه‌ای", "خێرایی ڕاستەوخۆ")
                    }
                    Text(title, color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, null, tint = inkSecondary)
                    }
                }

                when (tool) {
                    RadialTool.VOUCHER -> {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it },
                            singleLine = true,
                            label = { Text(localize(prefs.language, "Voucher", "کد ووچر", "کۆدی ڤۆوچەر")) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (prefs.bonusDays > 0) {
                            Text(
                                localize(prefs.language, "Bonus: +${prefs.bonusDays} days", "پاداش: +${prefs.bonusDays} روز", "خەڵات: +${prefs.bonusDays} ڕۆژ"),
                                color = Color(0xFF10B981),
                                fontSize = 12.sp
                            )
                        }
                        Button(
                            onClick = { onApplyVoucher(codeInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = goldAccent, contentColor = Color(0xFF1A1006)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(localize(prefs.language, "Activate", "فعال‌سازی", "چالاککردن"), fontWeight = FontWeight.Bold)
                        }
                    }

                    RadialTool.REFERRAL -> {
                        Surface(color = cardFill, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, cardStroke), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(prefs.referralCode, color = goldAccent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                IconButton(onClick = onCopyReferral) {
                                    Icon(Icons.Default.ContentCopy, null, tint = inkPrimary)
                                }
                            }
                        }
                        Text(
                            localize(
                                prefs.language,
                                "Invites: ${prefs.invitedCount} • Bonus: +${prefs.bonusDays}d",
                                "دعوت‌ها: ${prefs.invitedCount} • پاداش: +${prefs.bonusDays} روز",
                                "بانگهێشتەکان: ${prefs.invitedCount} • خەڵات: +${prefs.bonusDays} ڕۆژ"
                            ),
                            color = inkSecondary,
                            fontSize = 12.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = onShareReferral, modifier = Modifier.weight(1f)) {
                                Text(localize(prefs.language, "Share", "اشتراک", "هاوبەشکردن"), color = inkPrimary)
                            }
                            Button(
                                onClick = onSimulateInvite,
                                colors = ButtonDefaults.buttonColors(containerColor = goldAccent, contentColor = Color(0xFF1A1006)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(localize(prefs.language, "Claim +3d", "ثبت +۳ روز", "تۆمار +٣ ڕۆژ"), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    RadialTool.USAGE -> {
                        Text(
                            formatUsage(usedMb),
                            color = goldAccent,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 28.sp
                        )
                        Text(
                            localize(prefs.language, "Current session traffic", "حجم مصرفی جلسه فعلی", "بەکارهێنانی دانیشتنی ئێستا"),
                            color = inkSecondary,
                            fontSize = 12.sp
                        )
                    }

                    RadialTool.SPEED -> {
                        val d = if (isConnected) downMbps else 0f
                        val u = if (isConnected) upMbps else 0f
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("DOWNLOAD", color = inkSecondary, fontSize = 11.sp)
                                Text(String.format(Locale.US, "%.1f Mbps", d), color = Color(0xFF10B981), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("UPLOAD", color = inkSecondary, fontSize = 11.sp)
                                Text(String.format(Locale.US, "%.1f Mbps", u), color = goldAccent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            }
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
                    contentDescription = "DaniVpn",
                    modifier = Modifier.size(84.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(Modifier.height(18.dp))
            Text("DaniVpn", color = inkPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("SECURE CONNECTION", color = inkSecondary, fontSize = 12.sp, letterSpacing = 2.sp)
        }
        Text("DANIVPN • SECURE CONNECTION", color = inkSecondary, fontSize = 10.sp, letterSpacing = 1.5.sp)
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
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = inkPrimary)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        localize(prefs.language, "Settings", "تنظیمات", "ڕێکخستنەکان"),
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Language, null, tint = goldAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            localize(prefs.language, "Language", "زبان", "زمان"),
                            color = inkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        LanguageChip("English", prefs.language == AppLanguage.EN, goldAccent, surfaceTop, inkPrimary, Modifier.weight(1f)) {
                            onSelectLang(AppLanguage.EN)
                        }
                        LanguageChip("فارسی", prefs.language == AppLanguage.FA, goldAccent, surfaceTop, inkPrimary, Modifier.weight(1f)) {
                            onSelectLang(AppLanguage.FA)
                        }
                        LanguageChip("کوردی سۆرانی", prefs.language == AppLanguage.CKB, goldAccent, surfaceTop, inkPrimary, Modifier.weight(1f)) {
                            onSelectLang(AppLanguage.CKB)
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
                            localize(prefs.language, "Support & Legal", "ارتباط و قوانین", "پشتگیری و یاسا"),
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
                            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@danivpn.org")))
                        }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Email, null, tint = goldAccent)
                        Spacer(Modifier.width(10.dp))
                        Text("support@danivpn.org", color = inkPrimary, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = inkSecondary)
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Policy, null, tint = Color(0xFF34D399))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            localize(prefs.language, "Privacy Policy", "حریم خصوصی", "سیاسەتی تایبەتمەندی"),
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
private fun LanguageChip(
    label: String,
    selected: Boolean,
    goldAccent: Color,
    surfaceTop: Color,
    inkPrimary: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) goldAccent else surfaceTop,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)) {
            Text(
                text = label,
                color = if (selected) Color(0xFF1A1006) else inkPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}
