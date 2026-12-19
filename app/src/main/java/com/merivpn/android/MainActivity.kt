package com.merivpn.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.draw.alpha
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
import kotlinx.coroutines.delay
import kotlin.math.sin

private const val MERI_PREFS_NAME = "merivpn_prefs"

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
    var elapsedSec by rememberSaveable { mutableIntStateOf(0) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    val isConnected = connState == MeriConnState.CONNECTED
    val isConnecting = connState == MeriConnState.CONNECTING

    LaunchedEffect(Unit) {
        delay(1200L)
        showSplash = false
    }

    LaunchedEffect(connState) {
        if (connState == MeriConnState.CONNECTING) {
            delay(1400L)
            if (connState == MeriConnState.CONNECTING) {
                connState = MeriConnState.CONNECTED
            }
        }
        while (connState == MeriConnState.CONNECTED) {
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
    val bgTop = if (prefs.isDark) Color(0xFF070913) else Color(0xFFF4F7FB)
    val bgBottom = if (prefs.isDark) Color(0xFF05070F) else Color(0xFFEAF0F7)

    // استایل شیشه‌ای (Glassmorphism) برای دکمه‌ها و کارت‌ها
    val glassBg = if (prefs.isDark) Color(0xFF0E1324).copy(alpha = 0.50f) else Color.White.copy(alpha = 0.72f)
    val glassBorder = if (prefs.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.12f)
    val settingsCardBg = if (prefs.isDark) Color(0xFF121826).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.95f)

    val textMain = if (prefs.isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val textSub = if (prefs.isDark) Color(0xFFCBD5E1).copy(alpha = 0.85f) else Color(0xFF64748B)
    val tealAccent = Color(0xFF2DD4BF)

    val ringAccent = when (connState) {
        MeriConnState.DISCONNECTED -> Color(0xFF8B5CF6)
        MeriConnState.CONNECTING -> Color(0xFFF59E0B)
        MeriConnState.CONNECTED -> Color(0xFF10B981)
    }

    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
        ) {
            if (!showSplash && !inSettings) {
                // پس‌زمینه ثابت تمام‌صفحه تا کارت‌ها و دکمه‌های شیشه‌ای رویش بنشینند
                Image(
                    painter = painterResource(id = R.drawable.bg_meri_map),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (prefs.isDark) 0.92f else 0.72f),
                    contentScale = ContentScale.Crop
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
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Spacer(Modifier.height(18.dp))
                            Text("MeriVpn", color = textMain, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text("SECURE CONNECTION", color = textSub, fontSize = 12.sp, letterSpacing = 2.sp)
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                color = settingsCardBg,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, glassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_meri_shield),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            if (prefs.isPersian) "لیست سرورها" else "Server list",
                                            color = textMain,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            if (prefs.isPersian) "لطفاً کمی صبر کنید..." else "Please wait a moment...",
                                            color = textSub,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                "MERIVPN • SECURE CONNECTION",
                                color = textSub,
                                fontSize = 10.sp,
                                letterSpacing = 1.5.sp
                            )
                        }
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
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            if (prefs.isPersian) "تنظیمات" else "Settings",
                                            color = textMain,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp
                                        )
                                        Text(
                                            if (prefs.isPersian) "زبان و ظاهر برنامه را تنظیم کنید"
                                            else "Customize your language and appearance",
                                            color = textSub,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_meri_shield),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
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
                                        Icon(Icons.Default.Language, contentDescription = null, tint = tealAccent, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (prefs.isPersian) "زبان" else "Language", color = textMain, fontWeight = FontWeight.SemiBold)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        Surface(
                                            color = if (prefs.isPersian) tealAccent else bgTop,
                                            shape = RoundedCornerShape(14.dp),
                                            border = BorderStroke(1.dp, if (prefs.isPersian) tealAccent else glassBorder),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { updatePrefs { it.copy(isPersian = true) } }
                                        ) {
                                            Row(
                                                Modifier.padding(14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("فارسی", color = if (prefs.isPersian) Color(0xFF06201D) else textMain, fontWeight = FontWeight.Bold)
                                                if (prefs.isPersian) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF06201D))
                                            }
                                        }
                                        Surface(
                                            color = if (!prefs.isPersian) tealAccent else bgTop,
                                            shape = RoundedCornerShape(14.dp),
                                            border = BorderStroke(1.dp, if (!prefs.isPersian) tealAccent else glassBorder),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { updatePrefs { it.copy(isPersian = false) } }
                                        ) {
                                            Row(
                                                Modifier.padding(14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("EN  English", color = if (!prefs.isPersian) Color(0xFF06201D) else textMain, fontWeight = FontWeight.Bold)
                                                if (!prefs.isPersian) Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF06201D))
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
                                            border = BorderStroke(1.dp, if (prefs.isDark) tealAccent else glassBorder),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { updatePrefs { it.copy(isDark = true) } }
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
                                            border = BorderStroke(1.dp, if (!prefs.isDark) tealAccent else glassBorder),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { updatePrefs { it.copy(isDark = false) } }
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
                            Surface(
                                color = settingsCardBg,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, glassBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.SupportAgent, contentDescription = null, tint = tealAccent, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (prefs.isPersian) "ارتباط با ما" else "Contact us", color = textMain, fontWeight = FontWeight.SemiBold)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me")))
                                            }
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Send, contentDescription = null, tint = Color(0xFF38BDF8))
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(if (prefs.isPersian) "پشتیبانی تلگرام" else "Telegram support", color = textMain)
                                            Text("Telegram", color = textSub, fontSize = 12.sp)
                                        }
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = textSub)
                                    }
                                    HorizontalDivider(color = glassBorder)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@merivpn.org")))
                                            }
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Email, contentDescription = null, tint = Color(0xFFA78BFA))
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(if (prefs.isPersian) "پست الکترونیکی" else "Email support", color = textMain)
                                            Text("support@merivpn.org", color = textSub, fontSize = 12.sp)
                                        }
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = textSub)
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
                                        Icon(Icons.Default.Policy, contentDescription = null, tint = tealAccent, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (prefs.isPersian) "قوانین و حریم خصوصی" else "Legal & Privacy", color = textMain, fontWeight = FontWeight.SemiBold)
                                    }
                                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Policy, contentDescription = null, tint = Color(0xFF34D399))
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(if (prefs.isPersian) "سیاست حفظ حریم خصوصی" else "Privacy Policy", color = textMain)
                                            Text(if (prefs.isPersian) "نحوه استفاده از اطلاعات" else "How we handle data", color = textSub, fontSize = 12.sp)
                                        }
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = textSub)
                                    }
                                    HorizontalDivider(color = glassBorder)
                                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFF60A5FA))
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(if (prefs.isPersian) "شرایط و قوانین استفاده" else "Terms of Service", color = textMain)
                                            Text(if (prefs.isPersian) "قوانین استفاده از MeriVpn" else "Rules for using MeriVpn", color = textSub, fontSize = 12.sp)
                                        }
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = textSub)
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
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_meri_shield),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("MeriVpn", color = textMain, fontWeight = FontWeight.Bold)
                                        Text(
                                            if (prefs.isPersian) "طراحی‌شده برای اتصالی امن و پایدار."
                                            else "Designed for a secure and stable connection.",
                                            color = textSub,
                                            fontSize = 12.sp
                                        )
                                    }
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981))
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
                        // Header با دکمه‌های شیشه‌ای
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
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape),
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
                                Surface(
                                    color = glassBg,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, glassBorder)
                                ) {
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
                                Surface(
                                    color = glassBg,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, glassBorder)
                                ) {
                                    IconButton(onClick = { inSettings = true }) {
                                        Icon(Icons.Default.Settings, contentDescription = null, tint = textMain)
                                    }
                                }
                            }
                        }

                        // Center power button + status
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(214.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            when (connState) {
                                                MeriConnState.DISCONNECTED -> connState = MeriConnState.CONNECTING
                                                MeriConnState.CONNECTING -> connState = MeriConnState.DISCONNECTED
                                                MeriConnState.CONNECTED -> {
                                                    connState = MeriConnState.DISCONNECTED
                                                    elapsedSec = 0
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(Modifier.fillMaxSize()) {
                                        val maxR = size.minDimension / 2f
                                        drawCircle(ringAccent.copy(alpha = 0.14f), radius = maxR * 0.96f, center = center)
                                        drawCircle(ringAccent.copy(alpha = 0.30f), radius = maxR * 0.78f, center = center, style = Stroke(2.dp.toPx()))
                                        drawCircle(ringAccent.copy(alpha = 0.50f), radius = maxR * 0.60f, center = center, style = Stroke(2.dp.toPx()))
                                    }
                                    Surface(
                                        color = Color(0xFF0B1020).copy(alpha = 0.74f),
                                        shape = CircleShape,
                                        border = BorderStroke(1.5.dp, ringAccent.copy(alpha = 0.85f)),
                                        modifier = Modifier.size(114.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (isConnecting) {
                                                CircularProgressIndicator(color = ringAccent, strokeWidth = 3.dp, modifier = Modifier.size(44.dp))
                                            } else {
                                                Icon(Icons.Default.PowerSettingsNew, contentDescription = null, tint = ringAccent, modifier = Modifier.size(42.dp))
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(14.dp))
                                Text(
                                    when (connState) {
                                        MeriConnState.DISCONNECTED -> if (prefs.isPersian) "آماده اتصال" else "Ready to connect"
                                        MeriConnState.CONNECTING -> if (prefs.isPersian) "در حال اتصال..." else "Connecting..."
                                        MeriConnState.CONNECTED -> if (prefs.isPersian) "متصل شد" else "Connected"
                                    },
                                    color = if (isConnected) Color(0xFF10B981) else textMain,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp
                                )
                                Text(
                                    when (connState) {
                                        MeriConnState.DISCONNECTED -> if (prefs.isPersian) "برای شروع، دکمه اتصال را لمس کنید" else "Tap the connect button to get started"
                                        MeriConnState.CONNECTING -> if (prefs.isPersian) "لطفاً چند لحظه منتظر بمانید" else "Please wait a moment"
                                        MeriConnState.CONNECTED -> if (prefs.isPersian) "ارتباط شما از طریق سرور امن برقرار است" else "Your connection is secured"
                                    },
                                    color = textSub,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        // Bottom glass cards
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            AnimatedVisibility(visible = isConnected) {
                                Surface(
                                    color = glassBg,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = Color(0xFFF59E0B))
                                                Spacer(Modifier.width(8.dp))
                                                Text(if (prefs.isPersian) "سرور اختصاصی" else "Dedicated server", color = textMain, fontWeight = FontWeight.Bold)
                                            }
                                            Surface(color = Color(0xFF2A2111).copy(alpha = 0.78f), shape = RoundedCornerShape(10.dp)) {
                                                Text(
                                                    if (prefs.isPersian) "قابل فعال‌سازی" else "Available",
                                                    color = Color(0xFFF59E0B),
                                                    fontSize = 11.sp,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = {
                                                toastMsg = if (prefs.isPersian) "در حال اتصال به سرور..." else "Connecting to server..."
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFF0B1020).copy(alpha = 0.65f),
                                                contentColor = textMain
                                            ),
                                            border = BorderStroke(1.dp, glassBorder),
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
                                    border = BorderStroke(1.dp, if (isConnected) Color(0xFF10B981).copy(alpha = 0.40f) else glassBorder),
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
                                        Text(
                                            "$hh:$mm:$ss",
                                            color = if (isConnected) Color(0xFF10B981) else textMain,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Canvas(Modifier.fillMaxWidth().height(34.dp)) {
                                            val path = Path()
                                            val amp = if (isConnected) 8f else 2f
                                            for (i in 0..24) {
                                                val x = (i / 24f) * size.width
                                                val y = size.height / 2f + sin(i * 0.55f) * amp
                                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                            }
                                            drawPath(path, ringAccent.copy(alpha = 0.85f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                                        }
                                    }
                                }

                                Surface(
                                    color = glassBg,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, if (isConnected) Color(0xFF10B981).copy(alpha = 0.40f) else glassBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            updatePrefs {
                                                if (it.serverId == "3081") {
                                                    it.copy(serverName = "Germany", serverId = "2042", flagEmoji = "🇩🇪")
                                                } else {
                                                    it.copy(serverName = "Netherlands", serverId = "3081", flagEmoji = "🇳🇱")
                                                }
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
                                            color = textSub,
                                            fontSize = 11.sp
                                        )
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
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(16.dp)
                            .fillMaxWidth()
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
