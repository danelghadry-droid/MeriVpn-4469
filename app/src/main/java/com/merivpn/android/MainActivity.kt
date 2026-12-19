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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlin.math.sin

private const val MERI_PREFS_NAME = "merivpn_prefs"
private const val CONNECT_SECONDS = 15

private enum class MeriConnState { DISCONNECTED, CONNECTING, CONNECTED }

private data class MeriPrefsState(
    val isPersian: Boolean = false,
    val isDark: Boolean = true,
    val serverName: String = "Netherlands",
    val serverId: String = "3081",
    val flagEmoji: String = "🇳🇱"
)

private fun loadMeriPrefs(context: Context): MeriPrefsState {
    val p = context.getSharedPreferences(MERI_PREFS_NAME, Context.MODE_PRIVATE)
    return MeriPrefsState(
        isPersian = p.getBoolean("is_persian", false),
        isDark = p.getBoolean("is_dark", true),
        serverName = p.getString("server_name", "Netherlands") ?: "Netherlands",
        serverId = p.getString("server_id", "3081") ?: "3081",
        flagEmoji = p.getString("flag", "🇳🇱") ?: "🇳🇱"
    )
}

private fun saveMeriPrefs(context: Context, s: MeriPrefsState) {
    context.getSharedPreferences(MERI_PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putBoolean("is_persian", s.isPersian)
        .putBoolean("is_dark", s.isDark)
        .putString("server_name", s.serverName)
        .putString("server_id", s.serverId)
        .putString("flag", s.flagEmoji)
        .apply()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MeriVpnApp() }
    }
}

@Composable
fun MeriVpnApp() {
    val context = LocalContext.current
    var prefs by remember { mutableStateOf(loadMeriPrefs(context)) }
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var inSettings by rememberSaveable { mutableStateOf(false) }

    var connState by remember { mutableStateOf(MeriConnState.DISCONNECTED) }
    var remainingSec by rememberSaveable { mutableIntStateOf(CONNECT_SECONDS) }
    var elapsedSec by rememberSaveable { mutableIntStateOf(0) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    val isConnected = connState == MeriConnState.CONNECTED
    val isConnecting = connState == MeriConnState.CONNECTING
    val powerInteraction = remember { MutableInteractionSource() }

    LaunchedEffect(Unit) {
        delay(1200L)
        showSplash = false
    }

    LaunchedEffect(connState) {
        if (connState == MeriConnState.CONNECTING) {
            remainingSec = CONNECT_SECONDS
            while (remainingSec > 0 && connState == MeriConnState.CONNECTING) {
                delay(1000L)
                remainingSec -= 1
            }
            if (connState == MeriConnState.CONNECTING) {
                connState = MeriConnState.CONNECTED
            }
        } else if (connState == MeriConnState.CONNECTED) {
            while (connState == MeriConnState.CONNECTED) {
                delay(1000L)
                elapsedSec += 1
            }
        } else {
            remainingSec = CONNECT_SECONDS
        }
    }

    LaunchedEffect(toastMsg) {
        if (toastMsg != null) {
            delay(2200L)
            toastMsg = null
        }
    }

    fun updatePrefs(block: (MeriPrefsState) -> MeriPrefsState) {
        val next = block(prefs)
        saveMeriPrefs(context, next)
        prefs = next
        toastMsg = if (next.isPersian) {
            "تنظیمات به‌صورت خودکار ذخیره شد."
        } else {
            "Your preferences are saved automatically."
        }
    }

    val direction = if (prefs.isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr
    val bgTop = if (prefs.isDark) Color(0xFF140D08) else Color(0xFFF7F4F0)
    val bgBottom = if (prefs.isDark) Color(0xFF0B0705) else Color(0xFFEDE7DF)

    val glassBg = if (prefs.isDark) Color(0xFF21160E).copy(alpha = 0.56f) else Color.White.copy(alpha = 0.78f)
    val glassBorder = if (prefs.isDark) Color(0xFFE09F5A).copy(alpha = 0.24f) else Color(0xFF0F172A).copy(alpha = 0.12f)
    val settingsCardBg = if (prefs.isDark) Color(0xFF1A120C).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.96f)

    val textMain = if (prefs.isDark) Color(0xFFFDF8F2) else Color(0xFF1A1410)
    val textSub = if (prefs.isDark) Color(0xFFD8C3AE).copy(alpha = 0.88f) else Color(0xFF6B5E53)
    val warmAccent = Color(0xFFE09F5A)
    val ringAccent = if (isConnected) Color(0xFF10B981) else Color(0xFFE59A4C)

    val powerOffsetY by animateDpAsState(
        targetValue = if (isConnected) (-76).dp else (-16).dp,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "power_offset_y"
    )
    val statusBottomPadding by animateDpAsState(
        targetValue = if (isConnected) 48.dp else 28.dp,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "status_bottom_padding"
    )
    val promoOffsetY by animateDpAsState(
        targetValue = if (isConnected) (-12).dp else 0.dp,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "promo_offset_y"
    )

    val videoUri = remember(context.packageName) {
        Uri.parse("android.resource://${context.packageName}/${R.raw.meri_globe_spin}")
    }

    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
        ) {
            if (!showSplash && !inSettings) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(videoUri)
                            setOnTouchListener { _, _ -> true }
                            setOnPreparedListener { mp ->
                                mp.isLooping = false
                                seekTo(1)
                                pause()
                            }
                            setOnCompletionListener {
                                if (connState == MeriConnState.CONNECTING) {
                                    connState = MeriConnState.CONNECTED
                                }
                            }
                        }
                    },
                    update = { view ->
                        when (connState) {
                            MeriConnState.DISCONNECTED -> {
                                view.pause()
                                view.seekTo(1)
                            }
                            MeriConnState.CONNECTING -> {
                                if (!view.isPlaying) {
                                    view.seekTo(0)
                                    view.start()
                                }
                            }
                            MeriConnState.CONNECTED -> {
                                view.pause()
                            }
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
                if (showSplash) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Spacer(Modifier.height(40.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(116.dp)
                                    .clip(CircleShape)
                                    .background(settingsCardBg)
                                    .border(1.dp, glassBorder, CircleShape),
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
                            Text("MeriVpn", color = textMain, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text("SECURE CONNECTION", color = textSub, fontSize = 12.sp, letterSpacing = 2.sp)
                        }
                        Text("MERIVPN • SECURE CONNECTION", color = textSub, fontSize = 10.sp, letterSpacing = 1.5.sp)
                    }
                } else if (inSettings) {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 84.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Surface(
                                color = settingsCardBg,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, glassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { inSettings = false }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = textMain)
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (prefs.isPersian) "تنظیمات" else "Settings",
                                        color = textMain,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp
                                    )
                                }
                            }
                        }
                        item {
                            Surface(
                                color = settingsCardBg,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, glassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Language, contentDescription = null, tint = warmAccent, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (prefs.isPersian) "زبان" else "Language", color = textMain, fontWeight = FontWeight.SemiBold)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        Surface(
                                            color = if (prefs.isPersian) warmAccent else bgTop,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f).clickable { updatePrefs { it.copy(isPersian = true) } }
                                        ) {
                                            Text("فارسی", color = if (prefs.isPersian) Color(0xFF1A1006) else textMain, fontWeight = FontWeight.Bold, modifier = Modifier.padding(14.dp))
                                        }
                                        Surface(
                                            color = if (!prefs.isPersian) warmAccent else bgTop,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f).clickable { updatePrefs { it.copy(isPersian = false) } }
                                        ) {
                                            Text("English", color = if (!prefs.isPersian) Color(0xFF1A1006) else textMain, fontWeight = FontWeight.Bold, modifier = Modifier.padding(14.dp))
                                        }
                                    }
                                    HorizontalDivider(color = glassBorder)
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        Surface(
                                            color = if (prefs.isDark) warmAccent else bgTop,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f).clickable { updatePrefs { it.copy(isDark = true) } }
                                        ) {
                                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.DarkMode, contentDescription = null, tint = if (prefs.isDark) Color(0xFF1A1006) else textMain, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(if (prefs.isPersian) "شب" else "Dark", color = if (prefs.isDark) Color(0xFF1A1006) else textMain, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Surface(
                                            color = if (!prefs.isDark) warmAccent else bgTop,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f).clickable { updatePrefs { it.copy(isDark = false) } }
                                        ) {
                                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.LightMode, contentDescription = null, tint = if (!prefs.isDark) Color(0xFF1A1006) else textMain, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(if (prefs.isPersian) "روز" else "Light", color = if (!prefs.isDark) Color(0xFF1A1006) else textMain, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Surface(
                                color = settingsCardBg,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, glassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.SupportAgent, contentDescription = null, tint = warmAccent, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (prefs.isPersian) "ارتباط و قوانین" else "Support & Legal", color = textMain, fontWeight = FontWeight.SemiBold)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me")))
                                        }.padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Send, contentDescription = null, tint = Color(0xFF38BDF8))
                                        Spacer(Modifier.width(10.dp))
                                        Text("Telegram", color = textMain, modifier = Modifier.weight(1f))
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = textSub)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@merivpn.org")))
                                        }.padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Email, contentDescription = null, tint = warmAccent)
                                        Spacer(Modifier.width(10.dp))
                                        Text("support@merivpn.org", color = textMain, modifier = Modifier.weight(1f))
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = textSub)
                                    }
                                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Policy, contentDescription = null, tint = Color(0xFF34D399))
                                        Spacer(Modifier.width(10.dp))
                                        Text(if (prefs.isPersian) "حریم خصوصی" else "Privacy Policy", color = textMain, modifier = Modifier.weight(1f))
                                        Icon(Icons.Default.Info, contentDescription = null, tint = textSub, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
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
                                        .background(glassBg)
                                        .border(1.dp, glassBorder, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_meri_shield),
                                        contentDescription = "MeriVpn Shield",
                                        modifier = Modifier.size(40.dp).clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("MeriVpn", color = textMain, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                                    Text(
                                        if (prefs.isPersian) "اتصال امن و پایدار" else "Secure and stable connection",
                                        color = textSub,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(color = glassBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, glassBorder)) {
                                    IconButton(onClick = {
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "MeriVpn")
                                        }
                                        context.startActivity(Intent.createChooser(send, null))
                                    }) {
                                        Icon(Icons.Default.Share, contentDescription = null, tint = textMain)
                                    }
                                }
                                Surface(color = glassBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, glassBorder)) {
                                    IconButton(onClick = { inSettings = true }) {
                                        Icon(Icons.Default.Settings, contentDescription = null, tint = textMain)
                                    }
                                }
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
                                    .offset(y = powerOffsetY)
                                    .size(164.dp)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = powerInteraction,
                                        indication = null
                                    ) {
                                        when (connState) {
                                            MeriConnState.DISCONNECTED -> {
                                                elapsedSec = 0
                                                remainingSec = CONNECT_SECONDS
                                                connState = MeriConnState.CONNECTING
                                            }
                                            MeriConnState.CONNECTING,
                                            MeriConnState.CONNECTED -> {
                                                elapsedSec = 0
                                                remainingSec = CONNECT_SECONDS
                                                connState = MeriConnState.DISCONNECTED
                                            }
                                        }
                                    }
                            )

                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = statusBottomPadding),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    when (connState) {
                                        MeriConnState.DISCONNECTED -> if (prefs.isPersian) "آماده اتصال" else "Ready to connect"
                                        MeriConnState.CONNECTING -> if (prefs.isPersian) "در حال تحلیل و چرخش..." else "Analyzing & rotating..."
                                        MeriConnState.CONNECTED -> if (prefs.isPersian) "متصل شد" else "Connected"
                                    },
                                    color = if (isConnected) Color.White else textMain,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp
                                )
                                if (isConnecting) {
                                    Spacer(Modifier.height(4.dp))
                                    Surface(
                                        color = glassBg,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f))
                                    ) {
                                        Text(
                                            if (prefs.isPersian) "اتصال تا ${remainingSec}s دیگر..." else "Connecting in ${remainingSec}s...",
                                            color = Color(0xFFFBBF24),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    when (connState) {
                                        MeriConnState.DISCONNECTED -> if (prefs.isPersian) "برای شروع، دکمه اتصال را لمس کنید" else "Tap the connect button to get started"
                                        MeriConnState.CONNECTING -> if (prefs.isPersian) "لطفاً تا پایان چرخش صبر کنید" else "Please wait until spin finishes"
                                        MeriConnState.CONNECTED -> if (prefs.isPersian) "ارتباط شما از طریق سرور امن برقرار است" else "Your connection is secured"
                                    },
                                    color = textSub,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            AnimatedVisibility(visible = isConnected) {
                                Surface(
                                    color = glassBg,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .offset(y = promoOffsetY)
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = Color(0xFFF59E0B))
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    if (prefs.isPersian) "یک ساعت رایگان وصل شو" else "Dedicated server",
                                                    color = textMain,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Text(if (prefs.isPersian) "رایگان" else "Available", color = Color(0xFFF59E0B), fontSize = 12.sp)
                                        }
                                        Button(
                                            onClick = { toastMsg = if (prefs.isPersian) "در حال اتصال..." else "Connecting..." },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF170F09).copy(alpha = 0.68f), contentColor = textMain),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (prefs.isPersian) "فعال‌سازی یک‌ساعته" else "Activate 1-hour pass")
                                        }
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    color = glassBg,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, if (isConnected) Color(0xFF10B981).copy(alpha = 0.45f) else glassBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Schedule, contentDescription = null, tint = textSub, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (prefs.isPersian) "زمان اتصال" else "Connection time", color = textSub, fontSize = 12.sp)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        val hh = (elapsedSec / 3600).toString().padStart(2, '0')
                                        val mm = ((elapsedSec % 3600) / 60).toString().padStart(2, '0')
                                        val ss = (elapsedSec % 60).toString().padStart(2, '0')
                                        Text("$hh:$mm:$ss", color = if (isConnected) Color(0xFF10B981) else textMain, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                        Spacer(Modifier.height(8.dp))
                                        Canvas(Modifier.fillMaxWidth().height(34.dp)) {
                                            val path = Path()
                                            val amp = if (isConnected) 8f else 2f
                                            for (i in 0..24) {
                                                val x = (i / 24f) * size.width
                                                val y = size.height / 2f + sin(i * 0.55f) * amp
                                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                            }
                                            drawPath(path, ringAccent.copy(alpha = 0.88f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                                        }
                                    }
                                }

                                Surface(
                                    color = glassBg,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, if (isConnected) Color(0xFF10B981).copy(alpha = 0.45f) else glassBorder),
                                    modifier = Modifier.weight(1f).clickable {
                                        updatePrefs {
                                            if (it.serverId == "3081") it.copy(serverName = "Germany", serverId = "2042", flagEmoji = "🇩🇪")
                                            else it.copy(serverName = "Netherlands", serverId = "3081", flagEmoji = "🇳🇱")
                                        }
                                    }
                                ) {
                                    Column(Modifier.padding(14.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(prefs.flagEmoji, fontSize = 22.sp)
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                                        }
                                        Spacer(Modifier.height(22.dp))
                                        Text(if (prefs.isPersian) "سرور فعال" else "Active server", color = textSub, fontSize = 11.sp)
                                        Text(prefs.serverName, color = textMain, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                        Text(if (prefs.isPersian) "شناسه: ${prefs.serverId}" else "Server ID: ${prefs.serverId}", color = textSub, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                if (toastMsg != null) {
                    Surface(
                        color = settingsCardBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, glassBorder),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth()
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(toastMsg.orEmpty(), color = textMain, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
