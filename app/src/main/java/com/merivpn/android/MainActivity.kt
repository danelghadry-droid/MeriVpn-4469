package com.danivpn.android

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import com.merivpn.android.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.sin

private const val PREFS_NAME = "danivpn_prefs"
private const val SERVERS_CACHE = "danivpn_servers"
private const val CONNECT_LOCK_MS = 23_000L
private const val SPLASH_SYNC_MS = 30_000L
private const val SERVERS_JSON_URL = "https://example.com/danivpn/servers.json"

private enum class ConnPhase { IDLE, CONNECTING, CONNECTED }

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

private data class SyncResult(
    val servers: List<VpnServer>,
    val fromNetwork: Boolean,
    val lastSyncEpochMs: Long
)

private data class UserPrefs(
    val language: AppLanguage = AppLanguage.EN,
    val serverLabel: String = "Netherlands",
    val serverCode: String = "3081",
    val flag: String = "🇳🇱"
)

private val DEFAULT_SERVERS = listOf(
    VpnServer("3081", "Netherlands", "🇳🇱", "nl.example.org", 443),
    VpnServer("2042", "Germany", "🇩🇪", "de.example.org", 443),
    VpnServer("1109", "Finland", "🇫🇮", "fi.example.org", 443)
)

private fun localize(lang: AppLanguage, en: String, fa: String, ckb: String): String =
    when (lang) {
        AppLanguage.EN -> en
        AppLanguage.FA -> fa
        AppLanguage.CKB -> ckb
    }

private fun findRawResId(context: Context, name: String): Int =
    runCatching { context.resources.getIdentifier(name, "raw", context.packageName) }.getOrDefault(0)

private fun findDrawableResId(context: Context, name: String): Int =
    runCatching { context.resources.getIdentifier(name, "drawable", context.packageName) }.getOrDefault(0)

private fun readPrefs(context: Context): UserPrefs {
    val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val code = sp.getString("lang_code", null) ?: "en"
    return UserPrefs(
        language = AppLanguage.from(code),
        serverLabel = sp.getString("server_name", "Netherlands") ?: "Netherlands",
        serverCode = sp.getString("server_id", "3081") ?: "3081",
        flag = sp.getString("flag", "🇳🇱") ?: "🇳🇱"
    )
}

private fun writePrefs(context: Context, prefs: UserPrefs) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putString("lang_code", prefs.language.code)
        .putString("server_name", prefs.serverLabel)
        .putString("server_id", prefs.serverCode)
        .putString("flag", prefs.flag)
        .apply()
}

private fun formatClock(totalSeconds: Int): String {
    val h = (totalSeconds / 3600).toString().padStart(2, '0')
    val m = ((totalSeconds % 3600) / 60).toString().padStart(2, '0')
    val s = (totalSeconds % 60).toString().padStart(2, '0')
    return "$h:$m:$s"
}

private fun formatSyncTime(epochMs: Long): String {
    if (epochMs <= 0L) return "--:--"
    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    return fmt.format(Date(epochMs))
}

private fun parseServers(raw: String?): List<VpnServer> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    VpnServer(
                        id = obj.optString("id", "${1000 + i}"),
                        name = obj.optString("name", "Server"),
                        flag = obj.optString("flag", "🌐"),
                        host = obj.optString("host", ""),
                        port = obj.optInt("port", 443)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}

private fun pingTcp(host: String, port: Int, timeoutMs: Int = 2_000): Int? {
    if (host.isBlank()) return null
    val start = System.currentTimeMillis()
    return runCatching {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), timeoutMs)
            (System.currentTimeMillis() - start).toInt()
        }
    }.getOrNull()
}

private suspend fun syncServers(
    context: Context,
    onProgress: (String, Float) -> Unit
): SyncResult = withContext(Dispatchers.IO) {
    val cache = context.getSharedPreferences(SERVERS_CACHE, Context.MODE_PRIVATE)
    val cachedJson = cache.getString("servers_json", null)
    val prevSync = cache.getLong("last_sync", 0L)

    onProgress("Fetching servers...", 0.25f)
    val fetchedJson = runCatching {
        URL(SERVERS_JSON_URL).openConnection().apply {
            connectTimeout = 7_000
            readTimeout = 9_000
        }.getInputStream().bufferedReader().use { it.readText() }
    }.getOrNull()

    val fromNetwork = !fetchedJson.isNullOrBlank()
    val sourceJson = if (fromNetwork) fetchedJson else cachedJson
    val baseList = parseServers(sourceJson).ifEmpty { DEFAULT_SERVERS }

    onProgress("Checking latency...", 0.65f)
    val checked = baseList.map { srv ->
        srv.copy(latencyMs = pingTcp(srv.host, srv.port))
    }.sortedBy { it.latencyMs ?: Int.MAX_VALUE }

    val syncTime = if (fromNetwork) {
        val now = System.currentTimeMillis()
        cache.edit()
            .putString("servers_json", fetchedJson)
            .putLong("last_sync", now)
            .apply()
        now
    } else {
        prevSync
    }

    onProgress("Updating & syncing servers...", 1f)
    SyncResult(
        servers = checked,
        fromNetwork = fromNetwork,
        lastSyncEpochMs = syncTime
    )
}

private fun safeStartActivity(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DaniVpnRoot() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaniVpnRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var prefs by remember { mutableStateOf(readPrefs(context)) }
    var servers by remember { mutableStateOf(DEFAULT_SERVERS) }
    var lastSyncMs by rememberSaveable { mutableStateOf(0L) }
    var isOfflineCache by remember { mutableStateOf(false) }
    var isRefreshingServers by remember { mutableStateOf(false) }
    var showServerSheet by remember { mutableStateOf(false) }

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var openSettings by rememberSaveable { mutableStateOf(false) }

    var syncStatus by remember { mutableStateOf("Updating & syncing servers...") }
    var syncProgress by remember { mutableFloatStateOf(0f) }
    var remainingSec by rememberSaveable { mutableIntStateOf((SPLASH_SYNC_MS / 1000L).toInt()) }
    var canSkipWithCache by remember { mutableStateOf(false) }
    var skipRequested by remember { mutableStateOf(false) }

    var phase by remember { mutableStateOf(ConnPhase.IDLE) }
    var countdownSec by rememberSaveable { mutableIntStateOf((CONNECT_LOCK_MS / 1000L).toInt()) }
    var activeSec by rememberSaveable { mutableIntStateOf(0) }
    var notice by remember { mutableStateOf<String?>(null) }
    var globePlayer by remember { mutableStateOf<VideoView?>(null) }

    val isConnected = phase == ConnPhase.CONNECTED
    val isConnecting = phase == ConnPhase.CONNECTING

    fun refreshServers(autoSelectBest: Boolean = false) {
        if (isRefreshingServers) return
        scope.launch {
            isRefreshingServers = true
            val res = runCatching {
                syncServers(context) { _, _ -> }
            }.getOrDefault(
                SyncResult(
                    servers = DEFAULT_SERVERS,
                    fromNetwork = false,
                    lastSyncEpochMs = context.getSharedPreferences(SERVERS_CACHE, Context.MODE_PRIVATE)
                        .getLong("last_sync", 0L)
                )
            )
            servers = res.servers
            lastSyncMs = res.lastSyncEpochMs
            isOfflineCache = !res.fromNetwork

            if (autoSelectBest) {
                res.servers.firstOrNull()?.let { best ->
                    val updated = prefs.copy(serverLabel = best.name, serverCode = best.id, flag = best.flag)
                    writePrefs(context, updated)
                    prefs = updated
                }
            }
            isRefreshingServers = false
            notice = if (res.fromNetwork) {
                localize(
                    prefs.language,
                    en = "Server pings updated.",
                    fa = "پینگ سرورها به‌روزرسانی شد.",
                    ckb = "پینگی ڕاژەکارەکان نوێکرایەوە."
                )
            } else {
                localize(
                    prefs.language,
                    en = "Showing cached servers (offline).",
                    fa = "نمایش سرورهای کش‌شده (آفلاین).",
                    ckb = "پیشاندانی ڕاژەکارە پاشەکەوتکراوەکان (ئۆفلاین)."
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        val spCache = context.getSharedPreferences(SERVERS_CACHE, Context.MODE_PRIVATE)
        lastSyncMs = spCache.getLong("last_sync", 0L)

        val start = System.currentTimeMillis()
        var realProgress = 0.05f
        var syncedResult: SyncResult? = null
        var syncDone = false

        val syncJob = launch(Dispatchers.IO) {
            syncedResult = runCatching {
                syncServers(context) { step, prog ->
                    syncStatus = step
                    realProgress = prog
                }
            }.getOrNull()
            syncDone = true
        }

        while (!skipRequested) {
            val elapsedMs = System.currentTimeMillis() - start
            remainingSec = ((SPLASH_SYNC_MS - elapsedMs).coerceAtLeast(0L) / 1000L).toInt()
            val timeProgress = (elapsedMs.toFloat() / SPLASH_SYNC_MS.toFloat()).coerceIn(0f, 1f)
            syncProgress = maxOf(timeProgress, if (syncDone) 1f else realProgress * 0.9f).coerceAtMost(1f)

            if (elapsedMs >= 10_000L && !syncDone) canSkipWithCache = true
            if (elapsedMs >= SPLASH_SYNC_MS && syncDone) break
            delay(200L)
        }

        val res = syncedResult
        if (syncDone && res != null) {
            servers = res.servers
            lastSyncMs = res.lastSyncEpochMs
            isOfflineCache = !res.fromNetwork
            res.servers.firstOrNull()?.let { best ->
                val updated = prefs.copy(serverLabel = best.name, serverCode = best.id, flag = best.flag)
                writePrefs(context, updated)
                prefs = updated
            }
        } else {
            val cached = parseServers(spCache.getString("servers_json", null))
            if (cached.isNotEmpty()) servers = cached
            isOfflineCache = true
            syncJob.cancel()
        }
        showSplash = false
    }

    LaunchedEffect(phase, globePlayer) {
        when (phase) {
            ConnPhase.CONNECTING -> {
                val startedAt = System.currentTimeMillis()
                countdownSec = (CONNECT_LOCK_MS / 1000L).toInt()
                while (phase == ConnPhase.CONNECTING) {
                    val view = globePlayer
                    val pos = runCatching {
                        if (view != null && view.currentPosition > 0) view.currentPosition.toLong()
                        else System.currentTimeMillis() - startedAt
                    }.getOrDefault(System.currentTimeMillis() - startedAt)
                    val remaining = (CONNECT_LOCK_MS - pos).coerceAtLeast(0L)
                    countdownSec = ceil(remaining / 1000.0).toInt()
                    if (pos >= CONNECT_LOCK_MS) {
                        runCatching { view?.pause() }
                        activeSec = 0
                        phase = ConnPhase.CONNECTED
                        break
                    }
                    delay(200L)
                }
            }
            ConnPhase.CONNECTED -> {
                runCatching { globePlayer?.pause() }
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
            delay(2400L)
            notice = null
        }
    }

    fun saveChange(transform: (UserPrefs) -> UserPrefs) {
        val updated = transform(prefs)
        writePrefs(context, updated)
        prefs = updated
        notice = localize(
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

    val globeResId = remember(context.packageName) { findRawResId(context, "meri_globe_spin") }
    val shieldResId = remember(context.packageName) { findDrawableResId(context, "ic_meri_shield") }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(surfaceTop, surfaceBottom)))
        ) {
            if (!showSplash && !openSettings && globeResId != 0) {
                val globeUri = Uri.parse("android.resource://${context.packageName}/$globeResId")
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            globePlayer = this
                            runCatching { setVideoURI(globeUri) }
                            setOnTouchListener { _, _ -> true }
                            setOnPreparedListener { mp ->
                                runCatching {
                                    mp.isLooping = false
                                    seekTo(1)
                                    pause()
                                }
                            }
                            setOnErrorListener { _, _, _ -> true }
                            setOnCompletionListener {
                                runCatching { pause() }
                                if (phase == ConnPhase.CONNECTING) {
                                    activeSec = 0
                                    phase = ConnPhase.CONNECTED
                                }
                            }
                        }
                    },
                    update = { view ->
                        globePlayer = view
                        runCatching {
                            when (phase) {
                                ConnPhase.IDLE -> {
                                    view.pause()
                                    view.seekTo(1)
                                }
                                ConnPhase.CONNECTING -> if (!view.isPlaying) {
                                    view.seekTo(0)
                                    view.start()
                                }
                                ConnPhase.CONNECTED -> view.pause()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                when {
                    showSplash -> SplashSyncScreen(
                        status = syncStatus,
                        progress = syncProgress,
                        remainingSec = remainingSec,
                        shieldResId = shieldResId,
                        canSkipWithCache = canSkipWithCache,
                        panelFill = panelFill,
                        cardStroke = cardStroke,
                        goldAccent = goldAccent,
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        onContinueWithCache = { skipRequested = true }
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
                        onSelectLang = { lang -> saveChange { it.copy(language = lang) } }
                    )
                    else -> MainDashboard(
                        prefs = prefs,
                        phase = phase,
                        countdownSec = countdownSec,
                        activeSec = activeSec,
                        shieldResId = shieldResId,
                        isRefreshingServers = isRefreshingServers,
                        isOfflineCache = isOfflineCache,
                        lastSyncMs = lastSyncMs,
                        cardFill = cardFill,
                        cardStroke = cardStroke,
                        inkPrimary = inkPrimary,
                        inkSecondary = inkSecondary,
                        goldAccent = goldAccent,
                        statusColor = statusColor,
                        pulse = pulse,
                        arcStart = arcStart,
                        onOpenSettings = { openSettings = true },
                        onRefreshServers = { refreshServers(autoSelectBest = false) },
                        onOpenServers = { showServerSheet = true },
                        onTogglePower = {
                            if (phase == ConnPhase.IDLE) {
                                activeSec = 0
                                countdownSec = (CONNECT_LOCK_MS / 1000L).toInt()
                                phase = ConnPhase.CONNECTING
                            } else {
                                runCatching {
                                    globePlayer?.pause()
                                    globePlayer?.seekTo(1)
                                }
                                activeSec = 0
                                countdownSec = (CONNECT_LOCK_MS / 1000L).toInt()
                                phase = ConnPhase.IDLE
                            }
                        }
                    )
                }

                if (showServerSheet) {
                    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ModalBottomSheet(
                        onDismissRequest = { showServerSheet = false },
                        sheetState = sheetState,
                        containerColor = panelFill,
                        contentColor = inkPrimary
                    ) {
                        ServerPickerSheetContent(
                            prefs = prefs,
                            servers = servers,
                            isRefreshing = isRefreshingServers,
                            isOfflineCache = isOfflineCache,
                            lastSyncMs = lastSyncMs,
                            cardFill = cardFill,
                            cardStroke = cardStroke,
                            goldAccent = goldAccent,
                            inkPrimary = inkPrimary,
                            inkSecondary = inkSecondary,
                            onRefresh = { refreshServers(autoSelectBest = false) },
                            onPickFastest = {
                                val fastest = servers.minByOrNull { it.latencyMs ?: Int.MAX_VALUE }
                                if (fastest != null) {
                                    saveChange {
                                        it.copy(
                                            serverLabel = fastest.name,
                                            serverCode = fastest.id,
                                            flag = fastest.flag
                                        )
                                    }
                                    showServerSheet = false
                                }
                            },
                            onSelectServer = { srv ->
                                saveChange {
                                    it.copy(
                                        serverLabel = srv.name,
                                        serverCode = srv.id,
                                        flag = srv.flag
                                    )
                                }
                                showServerSheet = false
                            }
                        )
                    }
                }

                if (notice != null) {
                    Surface(
                        color = panelFill,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, cardStroke),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth()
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
private fun ServerPickerSheetContent(
    prefs: UserPrefs,
    servers: List<VpnServer>,
    isRefreshing: Boolean,
    isOfflineCache: Boolean,
    lastSyncMs: Long,
    cardFill: Color,
    cardStroke: Color,
    goldAccent: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    onRefresh: () -> Unit,
    onPickFastest: () -> Unit,
    onSelectServer: (VpnServer) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    localize(prefs.language, "Server list", "لیست سرورها", "لیستی ڕاژەکارەکان"),
                    color = inkPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                val syncLabel = if (isOfflineCache) {
                    localize(
                        prefs.language,
                        "Cached • Last sync: ${formatSyncTime(lastSyncMs)}",
                        "کش آفلاین • آخرین سینک: ${formatSyncTime(lastSyncMs)}",
                        "کاشی ئۆفلاین • دوایین سینک: ${formatSyncTime(lastSyncMs)}"
                    )
                } else {
                    localize(
                        prefs.language,
                        "Live ping • Last sync: ${formatSyncTime(lastSyncMs)}",
                        "پینگ زنده • آخرین سینک: ${formatSyncTime(lastSyncMs)}",
                        "پینگی زیندوو • دوایین سینک: ${formatSyncTime(lastSyncMs)}"
                    )
                }
                Text(syncLabel, color = inkSecondary, fontSize = 11.sp)
            }

            IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        color = goldAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = goldAccent)
                }
            }
        }

        Button(
            onClick = onPickFastest,
            colors = ButtonDefaults.buttonColors(containerColor = goldAccent, contentColor = Color(0xFF1A1006)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                localize(
                    prefs.language,
                    "Select fastest server",
                    "انتخاب سریع‌ترین سرور",
                    "هەڵبژاردنی خێراترین ڕاژەکار"
                ),
                fontWeight = FontWeight.Bold
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(servers, key = { it.id }) { srv ->
                val isSelected = srv.id == prefs.serverCode
                val pingText = srv.latencyMs?.let { "${it}ms" } ?: "N/A"
                val pingColor = when {
                    srv.latencyMs == null -> inkSecondary
                    srv.latencyMs < 140 -> Color(0xFF10B981)
                    srv.latencyMs < 280 -> Color(0xFFF59E0B)
                    else -> Color(0xFFEF4444)
                }

                Surface(
                    color = if (isSelected) goldAccent.copy(alpha = 0.16f) else cardFill,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (isSelected) goldAccent else cardStroke),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectServer(srv) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(srv.flag, fontSize = 24.sp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(srv.name, color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("ID: ${srv.id}", color = inkSecondary, fontSize = 11.sp)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                pingText,
                                color = pingColor,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp
                            )
                            if (isSelected) {
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplashSyncScreen(
    status: String,
    progress: Float,
    remainingSec: Int,
    shieldResId: Int,
    canSkipWithCache: Boolean,
    panelFill: Color,
    cardStroke: Color,
    goldAccent: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    onContinueWithCache: () -> Unit
) {
    val context = LocalContext.current
    val splashResId = remember(context.packageName) { findRawResId(context, "dani_splash_30s") }
    var splashView by remember { mutableStateOf<VideoView?>(null) }

    DisposableEffect(Unit) {
        onDispose { runCatching { splashView?.stopPlayback() } }
    }

    val motion = rememberInfiniteTransition(label = "dani_splash_motion")
    val orbitAngle by motion.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit"
    )
    val counterOrbit by motion.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(13000, easing = LinearEasing), RepeatMode.Restart),
        label = "counter_orbit"
    )
    val shieldFloat by motion.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "shield_float"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF2B1A0D), Color(0xFF120B06), Color(0xFF070503)),
                    radius = 1200f
                )
            )
    ) {
        if (splashResId != 0) {
            val splashUri = Uri.parse("android.resource://${context.packageName}/$splashResId")
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        splashView = this
                        runCatching { setVideoURI(splashUri) }
                        setOnTouchListener { _, _ -> true }
                        setOnPreparedListener { mp: MediaPlayer ->
                            runCatching {
                                mp.isLooping = false
                                start()
                            }
                        }
                        setOnErrorListener { _, _, _ -> true }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.size(240.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(goldAccent.copy(alpha = 0.24f), Color.Transparent),
                                center = c,
                                radius = size.minDimension * 0.48f
                            ),
                            radius = size.minDimension * 0.48f,
                            center = c
                        )
                        rotate(orbitAngle, pivot = c) {
                            drawOval(
                                color = goldAccent.copy(alpha = 0.65f),
                                topLeft = Offset(size.width * 0.08f, size.height * 0.28f),
                                size = Size(size.width * 0.84f, size.height * 0.44f),
                                style = Stroke(width = 2.2.dp.toPx())
                            )
                        }
                        rotate(counterOrbit, pivot = c) {
                            drawOval(
                                color = Color(0xFFF7D59C).copy(alpha = 0.42f),
                                topLeft = Offset(size.width * 0.14f, size.height * 0.22f),
                                size = Size(size.width * 0.72f, size.height * 0.56f),
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(122.dp)
                            .scale(shieldFloat)
                            .clip(CircleShape)
                            .background(Color(0xFF1A110A).copy(alpha = 0.92f))
                            .border(1.5.dp, goldAccent.copy(alpha = 0.75f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (shieldResId != 0) {
                            Image(
                                painter = painterResource(id = shieldResId),
                                contentDescription = "DaniVpn Shield",
                                modifier = Modifier.size(94.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "DaniVpn",
                    color = Color(0xFFF3C68A),
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "SECURE CONNECTION",
                    color = inkSecondary,
                    fontSize = 12.sp,
                    letterSpacing = 3.sp
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = panelFill,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.42f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF2B1C12))
                                        .border(1.dp, cardStroke, RoundedCornerShape(12.dp))
                                        .rotate(orbitAngle * 0.25f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (shieldResId != 0) {
                                        Image(
                                            painter = painterResource(id = shieldResId),
                                            contentDescription = null,
                                            modifier = Modifier.size(28.dp).clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Server list", color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(status, color = inkSecondary, fontSize = 12.sp, maxLines = 1)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${(progress * 100).toInt()}%",
                                    color = inkPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 22.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "${remainingSec}s left",
                                    color = inkSecondary,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            color = goldAccent,
                            trackColor = Color(0xFF2B1C12),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                }

                if (canSkipWithCache) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onContinueWithCache,
                        border = BorderStroke(1.dp, cardStroke)
                    ) {
                        Text("Continue with cache", color = inkPrimary, fontSize = 12.sp)
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "DANIVPN • SECURE CONNECTION",
                    color = inkSecondary.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                    letterSpacing = 2.sp
                )
            }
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
    onSelectLang: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    LazyColumn(contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 84.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(color = panelFill, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, cardStroke), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = inkPrimary) }
                    Spacer(Modifier.width(6.dp))
                    Text(localize(prefs.language, "Settings", "تنظیمات", "ڕێکخستنەکان"), color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
            }
        }
        item {
            Surface(color = panelFill, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, cardStroke), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Language, null, tint = goldAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(localize(prefs.language, "Language", "زبان", "زمان"), color = inkPrimary, fontWeight = FontWeight.SemiBold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        LanguageChip("English", prefs.language == AppLanguage.EN, goldAccent, surfaceTop, inkPrimary, Modifier.weight(1f)) { onSelectLang(AppLanguage.EN) }
                        LanguageChip("فارسی", prefs.language == AppLanguage.FA, goldAccent, surfaceTop, inkPrimary, Modifier.weight(1f)) { onSelectLang(AppLanguage.FA) }
                        LanguageChip("کوردی سۆرانی", prefs.language == AppLanguage.CKB, goldAccent, surfaceTop, inkPrimary, Modifier.weight(1f)) { onSelectLang(AppLanguage.CKB) }
                    }
                }
            }
        }
        item {
            Surface(color = panelFill, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, cardStroke), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SupportAgent, null, tint = goldAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(localize(prefs.language, "Support & Legal", "ارتباط و قوانین", "پشتگیری و یاسا"), color = inkPrimary, fontWeight = FontWeight.SemiBold)
                    }
                    Row(Modifier.fillMaxWidth().clickable { safeStartActivity(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me"))) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Send, null, tint = Color(0xFF38BDF8))
                        Spacer(Modifier.width(10.dp))
                        Text("Telegram", color = inkPrimary, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = inkSecondary)
                    }
                    Row(Modifier.fillMaxWidth().clickable { safeStartActivity(context, Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@danivpn.org"))) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Email, null, tint = goldAccent)
                        Spacer(Modifier.width(10.dp))
                        Text("support@danivpn.org", color = inkPrimary, modifier = Modifier.weight(1f))
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = inkSecondary)
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Policy, null, tint = Color(0xFF34D399))
                        Spacer(Modifier.width(10.dp))
                        Text(localize(prefs.language, "Privacy Policy", "حریم خصوصی", "سیاسەتی تایبەتمەندی"), color = inkPrimary, modifier = Modifier.weight(1f))
                        Icon(Icons.Default.Info, null, tint = inkSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageChip(label: String, selected: Boolean, goldAccent: Color, surfaceTop: Color, inkPrimary: Color, modifier: Modifier, onClick: () -> Unit) {
    Surface(color = if (selected) goldAccent else surfaceTop, shape = RoundedCornerShape(14.dp), modifier = modifier.clickable(onClick = onClick)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)) {
            Text(label, color = if (selected) Color(0xFF1A1006) else inkPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
        }
    }
}

@Composable
private fun MainDashboard(
    prefs: UserPrefs,
    phase: ConnPhase,
    countdownSec: Int,
    activeSec: Int,
    shieldResId: Int,
    isRefreshingServers: Boolean,
    isOfflineCache: Boolean,
    lastSyncMs: Long,
    cardFill: Color,
    cardStroke: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    goldAccent: Color,
    statusColor: Color,
    pulse: Float,
    arcStart: Float,
    onOpenSettings: () -> Unit,
    onRefreshServers: () -> Unit,
    onOpenServers: () -> Unit,
    onTogglePower: () -> Unit
) {
    val context = LocalContext.current
    val isConnected = phase == ConnPhase.CONNECTED
    val isConnecting = phase == ConnPhase.CONNECTING

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(46.dp).clip(CircleShape).background(cardFill).border(1.dp, cardStroke, CircleShape), contentAlignment = Alignment.Center) {
                        if (shieldResId != 0) {
                            Image(painter = painterResource(id = shieldResId), contentDescription = "Shield", modifier = Modifier.size(40.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("DaniVpn", color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        Text(localize(prefs.language, "Secure and stable connection", "اتصال امن و پایدار", "پەیوەندیی پارێزراو و جێگیر"), color = inkSecondary, fontSize = 11.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = cardFill, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, cardStroke)) {
                        IconButton(onClick = onRefreshServers, enabled = !isRefreshingServers) {
                            if (isRefreshingServers) {
                                CircularProgressIndicator(color = goldAccent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = inkPrimary)
                            }
                        }
                    }
                    Surface(color = cardFill, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, cardStroke)) {
                        IconButton(onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "DaniVpn") }
                            safeStartActivity(context, Intent.createChooser(share, null))
                        }) { Icon(Icons.Default.Share, null, tint = inkPrimary) }
                    }
                    Surface(color = cardFill, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, cardStroke)) {
                        IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, null, tint = inkPrimary) }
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
                color = if (isConnected) Color.White else inkPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.6.sp
            )
            Spacer(Modifier.height(4.dp))
            val topClock = if (isConnecting) "00:00:${countdownSec.toString().padStart(2, '0')}" else "00:00:00"
            Surface(color = cardFill, shape = RoundedCornerShape(999.dp), border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))) {
                Text(topClock, color = if (isConnected) Color(0xFF34D399) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, letterSpacing = 0.8.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp))
            }
        }

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            Box(modifier = Modifier.align(Alignment.BottomStart).padding(start = 6.dp, bottom = 12.dp).size(92.dp).clip(CircleShape).clickable(onClick = onTogglePower), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().scale(pulse)) {
                    drawCircle(statusColor.copy(alpha = if (isConnecting) 0.25f else 0.14f), size.minDimension / 2f)
                    drawArc(statusColor, arcStart, if (isConnecting) 130f else 75f, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                }
                Surface(color = Color(0xFF1A110A).copy(alpha = 0.90f), shape = CircleShape, border = BorderStroke(1.5.dp, statusColor.copy(alpha = 0.85f)), modifier = Modifier.size(68.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        if (shieldResId != 0) {
                            Image(painter = painterResource(id = shieldResId), contentDescription = "Power", modifier = Modifier.size(46.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Surface(color = cardFill, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, if (isConnected) Color(0xFF10B981).copy(alpha = 0.45f) else cardStroke), modifier = Modifier.weight(1f)) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Schedule, null, tint = inkSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(localize(prefs.language, "Connection time", "زمان اتصال", "کاتی پەیوەندی"), color = inkSecondary, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(formatClock(activeSec), color = if (isConnected) Color(0xFF10B981) else inkPrimary, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace, fontSize = 20.sp)
                    Spacer(Modifier.height(8.dp))
                    Canvas(Modifier.fillMaxWidth().height(34.dp)) {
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
            Surface(color = cardFill, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, if (isConnected) Color(0xFF10B981).copy(alpha = 0.45f) else cardStroke), modifier = Modifier.weight(1f).clickable(onClick = onOpenServers)) {
                Column(Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(prefs.flag, fontSize = 22.sp)
                        Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(localize(prefs.language, "Active server", "سرور فعال", "ڕاژەکاری چالاک"), color = inkSecondary, fontSize = 11.sp)
                    Text(prefs.serverLabel, color = inkPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(localize(prefs.language, "Server ID: ${prefs.serverCode}", "شناسه: ${prefs.serverCode}", "ناسنامەی ڕاژەکار: ${prefs.serverCode}"), color = inkSecondary, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isOfflineCache) {
                            localize(prefs.language, "Cache ${formatSyncTime(lastSyncMs)}", "کش ${formatSyncTime(lastSyncMs)}", "کاش ${formatSyncTime(lastSyncMs)}")
                        } else {
                            localize(prefs.language, "Sync ${formatSyncTime(lastSyncMs)}", "سینک ${formatSyncTime(lastSyncMs)}", "سینک ${formatSyncTime(lastSyncMs)}")
                        },
                        color = goldAccent,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}
