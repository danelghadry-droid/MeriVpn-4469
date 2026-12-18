package com.merivpn.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.sin

private const val PREFS_NAME = "steel_clone_prefs"

private enum class ConnState { DISCONNECTED, CONNECTING, CONNECTED }

private data class PrefsState(
    val isPersian: Boolean = false,
    val isDark: Boolean = true,
    val serverName: String = "Germany",
    val serverId: String = "2042",
    val flagEmoji: String = "🇩🇪"
)

private fun loadPrefs(context: Context): PrefsState {
    val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return PrefsState(
        isPersian = p.getBoolean("is_persian", false),
        isDark = p.getBoolean("is_dark", true),
        serverName = p.getString("server_name", "Germany") ?: "Germany",
        serverId = p.getString("server_id", "2042") ?: "2042",
        flagEmoji = p.getString("flag", "🇩🇪") ?: "🇩🇪"
    )
}

private fun savePrefs(context: Context, s: PrefsState) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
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
        setContent { SteelVpnCloneApp() }
    }
}

@Composable
fun SteelVpnCloneApp() {
    val context = LocalContext.current
    var prefs by remember { mutableStateOf(loadPrefs(context)) }
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var inSettings by rememberSaveable { mutableStateOf(false) }

    var connState by remember { mutableStateOf(ConnState.DISCONNECTED) }
    var elapsedSec by rememberSaveable { mutableIntStateOf(0) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        delay(1600L)
        showSplash = false
    }

    LaunchedEffect(connState) {
        while (connState == ConnState.CONNECTED) {
            delay(1000L)
            elapsedSec += 1
        }
    }

    LaunchedEffect(toastMsg) {
        if (toastMsg != null) {
            delay(2200L)
            toastMsg = null
        }
    }

    fun updatePrefs(block: (PrefsState) -> PrefsState) {
        val next = block(prefs)
        savePrefs(context, next)
        prefs = next
        toastMsg = if (next.isPersian) "تنظیمات به‌صورت خودکار ذخیره شد." else "Your preferences are saved automatically."
    }

    val direction = if (prefs.isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr
    val bgTop = if (prefs.isDark) Color(0xFF0A0D14) else Color(0xFFF3F6FA)
    val bgBottom = if (prefs.isDark) Color(0xFF070A10) else Color(0xFFE9EEF5)
    val cardBg = if (prefs.isDark) Color(0xFF121824) else Color(0xFFFFFFFF)
    val borderCol = if (prefs.isDark) Color(0xFF222C3D) else Color(0xFFD5DEE9)
    val textMain = if (prefs.isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val textSub = if (prefs.isDark) Color(0xFF8B9BB4) else Color(0xFF64748B)
    val tealAccent = Color(0xFF2DD4BF)

    val ringAccent = when (connState) {
        ConnState.DISCONNECTED -> Color(0xFF6366F1)
        ConnState.CONNECTING -> Color(0xFFF59E0B)
        ConnState.CONNECTED -> Color(0xFF10B981)
    }

    val anim = rememberInfiniteTransition(label = "radar")
    val pulse by anim.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val wavePhase by anim.animateFloat(
        initialValue = 0f,
        targetValue = 6.283185f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label = "wave"
    )

    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
        ) {
            if (showSplash) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(Modifier.height(40.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier.size(116.dp).clip(CircleShape).background(cardBg).border(1.dp, borderCol, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFF60A5FA), modifier = Modifier.size(58.dp))
                        }
                        Spacer(Modifier.height(18.dp))
                        Text("Steel VPN", color = textMain, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("SECURE CONNECTION", color = textSub, fontSize = 12.sp, letterSpacing = 2.sp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            color = cardBg,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = textSub)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(if (prefs.isPersian) "لیست سرورها" else "Server list", color = textMain, fontWeight = FontWeight.SemiBold)
                                    Text(if (prefs.isPersian) "لطفاً کمی صبر کنید..." else "Please wait a moment...", color = textSub, fontSize = 12.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("STEEL VPN • SECURE CONNECTION", color = textSub, fontSize = 10.sp, letterSpacing = 1.5.sp)
                    }
                }
            } else if (inSettings) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 84.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(color = cardBg, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, borderCol), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { inSettings = false }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = textMain)
                                }
                                Spacer(Modifier.width(6.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(if (prefs.isPersian) "تنظیمات" else "Settings", color = textMain, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                    Text(
                                        if (prefs.isPersian) "زبان و ظاهر برنامه را مطابق سلیقه خود تنظیم کنید" else "Customize your language and application appearance",
                                        color = textSub, fontSize = 12.sp
                                    )
                                }
                                Icon(Icons.Default.Shield, contentDescription = null, tint = tealAccent)
                            }
                        }
                    }

                    item {
                        Surface(color = cardBg, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, borderCol), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Language, contentDescription = null, tint = tealAccent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (prefs.isPersian) "زبان" else "Language", color = textMain, fontWeight = FontWeight.SemiBold)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Surface(
                                        color = if (prefs.isPersian) tealAccent else bgTop,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, if (prefs.isPersian) tealAccent else borderCol),
                                        modifier = Modifier.weight(1f).clickable { updatePrefs { it.copy(isPersian = true) } }
                                    ) {
                                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("فارسی", color = if (prefs.isPersian) Color(0xFF06201D) else textMain, fontWeight = FontWeight.Bold)
                                            if (prefs.isPersian) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF06201D))
                                        }
                                    }
                                    Surface(
                                        color = if (!prefs.isPersian) tealAccent else bgTop,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, if (!prefs.isPersian) tealAccent else borderCol),
                                        modifier = Modifier.weight(1f).clickable { updatePrefs { it.copy(isPersian = false) } }
                                    ) {
                                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("EN  English", color = if (!prefs.isPersian) Color(0xFF06201D) else textMain, fontWeight = FontWeight.Bold)
                                            if (!prefs.isPersian) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF06201D))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(color = cardBg, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, borderCol), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.DarkMode, contentDescription = null, tint = tealAccent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (prefs.isPersian) "پوسته" else "Theme", color = textMain, fontWeight = FontWeight.SemiBold)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Surface(
                                        color = if (prefs.isDark) tealAccent else bgTop,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, if (prefs.isDark) tealAccent else borderCol),
                                        modifier = Modifier.weight(1f).clickable { updatePrefs { it.copy(isDark = true) } }
                                    ) {
                                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.DarkMode, contentDescription = null, tint = if (prefs.isDark) Color(0xFF06201D) else textMain, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (prefs.isPersian) "حالت شب" else "Dark mode", color = if (prefs.isDark) Color(0xFF06201D) else textMain, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Surface(
                                        color = if (!prefs.isDark) tealAccent else bgTop,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, if (!prefs.isDark) tealAccent else borderCol),
                                        modifier = Modifier.weight(1f).clickable { updatePrefs { it.copy(isDark = false) } }
                                    ) {
                                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.LightMode, contentDescription = null, tint = if (!prefs.isDark) Color(0xFF06201D) else textMain, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (prefs.isPersian) "حالت روز" else "Light mode", color = if (!prefs.isDark) Color(0xFF06201D) else textMain, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(color = cardBg, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, borderCol), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.SupportAgent, contentDescription = null, tint = tealAccent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (prefs.isPersian) "ارتباط با ما" else "Contact us", color = textMain, fontWeight = FontWeight.SemiBold)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me")))
                                    }.padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Send, contentDescription = null, tint = Color(0xFF38BDF8))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(if (prefs.isPersian) "پشتیبانی تلگرام" else "Telegram support", color = textMain, fontWeight = FontWeight.Medium)
                                        Text("Telegram", color = textSub, fontSize = 12.sp)
                                    }
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = textSub)
                                }
                                HorizontalDivider(color = borderCol)
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@steelvpn.org")))
                                    }.padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Email, contentDescription = null, tint = Color(0xFFA78BFA))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(if (prefs.isPersian) "پست الکترونیکی" else "Email support", color = textMain, fontWeight = FontWeight.Medium)
                                        Text("support@steelvpn.org", color = textSub, fontSize = 12.sp)
                                    }
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = textSub)
                                }
                            }
                        }
                    }

                    item {
                        Surface(color = cardBg, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, borderCol), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Policy, contentDescription = null, tint = tealAccent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (prefs.isPersian) "قوانین و حریم خصوصی" else "Legal & Privacy", color = textMain, fontWeight = FontWeight.SemiBold)
                                }
                                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Policy, contentDescription = null, tint = Color(0xFF34D399))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(if (prefs.isPersian) "سیاست حفظ حریم خصوصی" else "Privacy Policy", color = textMain, fontWeight = FontWeight.Medium)
                                        Text(if (prefs.isPersian) "نحوه جمع‌آوری و استفاده از اطلاعات" else "How we collect and use information", color = textSub, fontSize = 12.sp)
                                    }
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = textSub)
                                }
                                HorizontalDivider(color = borderCol)
                                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFF60A5FA))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(if (prefs.isPersian) "شرایط و قوانین استفاده" else "Terms of Service", color = textMain, fontWeight = FontWeight.Medium)
                                        Text(if (prefs.isPersian) "قوانین استفاده از سرویس استیل وی‌پی‌ان" else "Rules for using Steel VPN", color = textSub, fontSize = 12.sp)
                                    }
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = textSub)
                                }
                            }
                        }
                    }

                    item {
                        Surface(color = cardBg, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, borderCol), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFF60A5FA), modifier = Modifier.size(36.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Steel VPN", color = textMain, fontWeight = FontWeight.Bold)
                                    Text(
                                        if (prefs.isPersian) "استیل وی‌پی‌ان برای ارائه اتصالی امن و پایدار طراحی شده است. ممنون که همراه ما هستید."
                                        else "Steel VPN is designed to provide a secure and stable connection. Thank you for being with us.",
                                        color = textSub, fontSize = 12.sp
                                    )
                                }
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981))
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(40.dp).clip(CircleShape).background(cardBg).border(1.dp, borderCol, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFF60A5FA))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("SteelVPN", color = textMain, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Text(
                                    if (prefs.isPersian) "اتصال امن و پایدار" else "Secure and stable connection",
                                    color = textSub, fontSize = 11.sp
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(color = cardBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, borderCol)) {
                                IconButton(onClick = {
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "Steel VPN")
                                    }
                                    context.startActivity(Intent.createChooser(send, null))
                                }) { Icon(Icons.Default.Share, contentDescription = null, tint = textMain) }
                            }
                            Surface(color = cardBg, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, borderCol)) {
                                IconButton(onClick = { inSettings = true }) {
                                    Icon(Icons.Default.Settings, contentDescription = null, tint = textMain)
                                }
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier.size(220.dp).clip(CircleShape).clickable {
                                when (connState) {
                                    ConnState.DISCONNECTED -> connState = ConnState.CONNECTING
                                    ConnState.CONNECTING -> connState = ConnState.DISCONNECTED
                                    ConnState.CONNECTED -> {
                                        connState = ConnState.DISCONNECTED
                                        elapsedSec = 0
                                    }
                                }
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(Modifier.fillMaxSize()) {
                                val c = center
                                val maxR = size.minDimension / 2f
                                drawCircle(ringAccent.copy(alpha = 0.14f), radius = maxR * pulse, center = c)
                                drawCircle(ringAccent.copy(alpha = 0.28f), radius = maxR * 0.78f, center = c, style = Stroke(2.dp.toPx()))
                                drawCircle(ringAccent.copy(alpha = 0.45f), radius = maxR * 0.60f, center = c, style = Stroke(2.dp.toPx()))
                            }
                            Surface(
                                color = cardBg,
                                shape = CircleShape,
                                border = BorderStroke(1.5.dp, ringAccent.copy(alpha = 0.8f)),
                                modifier = Modifier.size(116.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (connState == ConnState.CONNECTING) {
                                        CircularProgressIndicator(color = ringAccent, strokeWidth = 3.dp, modifier = Modifier.size(44.dp))
                                    } else {
                                        Icon(Icons.Default.PowerSettingsNew, contentDescription = null, tint = ringAccent, modifier = Modifier.size(42.dp))
                                    }
                                }
                            }
                        }

                        LaunchedEffect(connState) {
                            if (connState == ConnState.CONNECTING) {
                                delay(1600L)
                                if (connState == ConnState.CONNECTING) {
                                    connState = ConnState.CONNECTED
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Text(
                            when (connState) {
                                ConnState.DISCONNECTED -> if (prefs.isPersian) "آماده اتصال" else "Ready to connect"
                                ConnState.CONNECTING -> if (prefs.isPersian) "در حال اتصال..." else "Connecting..."
                                ConnState.CONNECTED -> if (prefs.isPersian) "متصل شد" else "Connected"
                            },
                            color = if (connState == ConnState.CONNECTED) Color(0xFF10B981) else textMain,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        Text(
                            when (connState) {
                                ConnState.DISCONNECTED -> if (prefs.isPersian) "برای شروع، دکمه اتصال را لمس کنید" else "Tap the connect button to get started"
                                ConnState.CONNECTING -> if (prefs.isPersian) "لطفاً چند لحظه منتظر بمانید" else "Please wait a moment"
                                ConnState.CONNECTED -> if (prefs.isPersian) "ارتباط شما از طریق سرور امن برقرار است" else "Your connection is secured"
                            },
                            color = textSub,
                            fontSize = 12.sp
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AnimatedVisibility(visible = connState == ConnState.CONNECTED) {
                            Surface(
                                color = cardBg,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = Color(0xFFF59E0B))
                                            Spacer(Modifier.width(8.dp))
                                            Text(if (prefs.isPersian) "سرور اختصاصی" else "Dedicated server", color = textMain, fontWeight = FontWeight.Bold)
                                        }
                                        Surface(color = Color(0xFF2A2111), shape = RoundedCornerShape(10.dp)) {
                                            Text(if (prefs.isPersian) "قابل فعال‌سازی" else "Available", color = Color(0xFFF59E0B), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                        }
                                    }
                                    Text(
                                        if (prefs.isPersian) "با تماشای یک تبلیغ کوتاه، یک ساعت به سرورهای اختصاصی نامحدود دسترسی داشته باشید."
                                        else "Watch a short ad for 1 hour of dedicated server access.",
                                        color = textSub, fontSize = 12.sp
                                    )
                                    Button(
                                        onClick = { toastMsg = if (prefs.isPersian) "در حال اتصال به سرور..." else "Connecting to server..." },
                                        colors = ButtonDefaults.buttonColors(containerColor = bgTop, contentColor = textMain),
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
                            Surface(color = cardBg, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, borderCol), modifier = Modifier.weight(1f)) {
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
                                    Text("$hh:$mm:$ss", color = if (connState == ConnState.CONNECTED) Color(0xFF10B981) else textMain, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                    Spacer(Modifier.height(8.dp))
                                    Canvas(Modifier.fillMaxWidth().height(34.dp)) {
                                        val path = Path()
                                        val amp = if (connState == ConnState.CONNECTED) 10f else 4f
                                        for (i in 0..24) {
                                            val x = (i / 24f) * size.width
                                            val y = size.height / 2f + sin(i * 0.55f + wavePhase) * amp
                                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                        }
                                        drawPath(path, ringAccent.copy(alpha = 0.75f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                                    }
                                }
                            }

                            Surface(
                                color = cardBg,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, borderCol),
                                modifier = Modifier.weight(1f).clickable {
                                    updatePrefs {
                                        if (it.serverId == "2042") it.copy(serverName = "Netherlands", serverId = "3081", flagEmoji = "🇳🇱")
                                        else it.copy(serverName = "Germany", serverId = "2042", flagEmoji = "🇩🇪")
                                    }
                                }
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(prefs.flagEmoji, fontSize = 22.sp)
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.height(22.dp))
                                    Text(if (prefs.isPersian) "سرور فعال" else "Active server", color = textSub, fontSize = 11.sp)
                                    Text(prefs.serverName, color = textMain, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text(
                                        if (prefs.isPersian) "شناسه سرور: ${prefs.serverId}" else "Server ID: ${prefs.serverId}",
                                        color = textSub, fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (toastMsg != null) {
                Surface(
                    color = cardBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, borderCol),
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
