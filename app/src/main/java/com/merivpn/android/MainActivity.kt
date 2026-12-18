package com.merivpn.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class MeriServer(
    val name: String,
    val protocol: String,
    val pingMs: Int,
    val loadPct: Int,
    val config: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MeriVpnApp() }
    }
}

private fun openExternalApp(context: Context, packageName: String, fallbackUrl: String) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
    if (launchIntent != null) {
        context.startActivity(launchIntent)
    } else {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)))
    }
}

@Composable
fun MeriVpnApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var settings by remember { mutableStateOf(loadMeriSettings(context)) }
    var isLocked by rememberSaveable(settings.pinEnabled) { mutableStateOf(settings.pinEnabled) }

    val orangeMetal = Color(0xFFFF8A2B)
    val silverMetal = Color(0xFFE2E8F0)
    val accent = if (settings.metallicOrange) orangeMetal else silverMetal
    val bgDark = if (settings.darkMode) Color(0xFF090B0E) else Color(0xFFF1F5F9)
    val cardDark = if (settings.darkMode) Color(0xFF14181F) else Color(0xFFFFFFFF)
    val textMain = if (settings.darkMode) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val textMuted = if (settings.darkMode) Color(0xFF94A3B8) else Color(0xFF475569)

    val metallicBrush = remember(accent) {
        Brush.linearGradient(listOf(orangeMetal, silverMetal, orangeMetal))
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var isConnected by rememberSaveable { mutableStateOf(false) }
    var isConnecting by remember { mutableStateOf(false) }
    var elapsedSec by rememberSaveable { mutableIntStateOf(0) }

    var speedMbps by remember { mutableStateOf(142.0f) }
    var dnsStatus by remember { mutableStateOf("SECURED") }
    var diagMessage by remember { mutableStateOf("Ready") }
    var fabExpanded by remember { mutableStateOf(false) }

    var servers by remember {
        mutableStateOf(
            listOf(
                MeriServer("Germany - Frankfurt #1", "WireGuard Ultra", 18, 24, "wg://de1.merivpn.io"),
                MeriServer("Netherlands - Amsterdam", "VLESS / Xray", 25, 30, "vless://nl1.merivpn.io"),
                MeriServer("Switzerland - Zurich", "Trojan", 22, 19, "trojan://ch1.merivpn.io"),
                MeriServer("United Kingdom - London", "WireGuard Ultra", 34, 41, "wg://uk1.merivpn.io")
            )
        )
    }
    var selectedServerIdx by rememberSaveable { mutableIntStateOf(0) }
    val currentServer = servers[selectedServerIdx]

    var showImportDialog by remember { mutableStateOf(false) }
    var showAdminDialog by remember { mutableStateOf(false) }
    var importText by rememberSaveable { mutableStateOf("") }
    var announcement by rememberSaveable { mutableStateOf("MeriVpn آماده است.") }

    LaunchedEffect(isConnected) {
        while (isConnected) {
            delay(1000L)
            elapsedSec += 1
        }
    }

    if (settings.pinEnabled && isLocked) {
        MeriPinLockOverlay(settings.pinCode, accent) { isLocked = false }
        return
    }

    val hh = (elapsedSec / 3600).toString().padStart(2, '0')
    val mm = ((elapsedSec % 3600) / 60).toString().padStart(2, '0')
    val ss = (elapsedSec % 60).toString().padStart(2, '0')

    val waveAnim = rememberInfiniteTransition(label = "wave")
    val wavePhase by waveAnim.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing)),
        label = "phase"
    )

    Scaffold(
        containerColor = bgDark,
        floatingActionButton = {
            if (selectedTab == 0) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnimatedVisibility(visible = fabExpanded) {
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallFloatingActionButton(
                                onClick = {
                                    fabExpanded = false
                                    openExternalApp(context, "org.telegram.messenger", "https://t.me")
                                },
                                containerColor = Color(0xFF229ED9),
                                contentColor = Color.White
                            ) { Icon(Icons.Default.Send, contentDescription = "Telegram") }
                            SmallFloatingActionButton(
                                onClick = {
                                    fabExpanded = false
                                    openExternalApp(context, "com.instagram.android", "https://instagram.com")
                                },
                                containerColor = Color(0xFFE1306C),
                                contentColor = Color.White
                            ) { Icon(Icons.Default.CameraAlt, contentDescription = "Instagram") }
                            SmallFloatingActionButton(
                                onClick = {
                                    fabExpanded = false
                                    openExternalApp(context, "com.whatsapp", "https://wa.me")
                                },
                                containerColor = Color(0xFF25D366),
                                contentColor = Color.White
                            ) { Icon(Icons.Default.Chat, contentDescription = "WhatsApp") }
                        }
                    }
                    FloatingActionButton(
                        onClick = { fabExpanded = !fabExpanded },
                        containerColor = orangeMetal,
                        contentColor = Color.Black,
                        shape = CircleShape
                    ) {
                        Icon(if (fabExpanded) Icons.Default.Close else Icons.Default.Bolt, contentDescription = "Quick Apps")
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = cardDark) {
                val tabs = listOf(
                    Triple(0, "Home", Icons.Default.Home),
                    Triple(1, "Servers", Icons.Default.Storage),
                    Triple(2, "Tools", Icons.Default.Speed),
                    Triple(3, "Settings", Icons.Default.Settings)
                )
                tabs.forEach { (idx, title, icon) ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(icon, contentDescription = title) },
                        label = { Text(title, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = orangeMetal,
                            selectedTextColor = orangeMetal,
                            unselectedIconColor = textMuted,
                            unselectedTextColor = textMuted,
                            indicatorColor = orangeMetal.copy(alpha = 0.15f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(bgDark, Color(0xFF050608))))
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("MERI VPN", color = silverMetal, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                    Spacer(Modifier.width(8.dp))
                                    Surface(color = orangeMetal.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                                        Text(if (settings.isPro) "PRO" else "FREE", color = orangeMetal, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                }
                                Icon(Icons.Default.Shield, contentDescription = null, tint = orangeMetal)
                            }
                        }

                        item {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (isConnected) "CONNECTED • PROTECTED" else "DISCONNECTED • UNPROTECTED", color = textMuted, fontSize = 11.sp)
                                Text("$hh:$mm:$ss", color = orangeMetal, fontWeight = FontWeight.Bold, fontSize = 30.sp)
                                Text("IP: 85.203.118.42 • ${settings.protocol}", color = textMuted, fontSize = 11.sp)
                                Spacer(Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier.size(176.dp).clip(CircleShape).clickable {
                                        if (isConnecting) return@clickable
                                        if (isConnected) {
                                            isConnected = false
                                            elapsedSec = 0
                                            if (settings.disconnectAlert) Toast.makeText(context, "اتصال قطع شد", Toast.LENGTH_SHORT).show()
                                        } else {
                                            scope.launch {
                                                isConnecting = true
                                                delay(500L)
                                                isConnecting = false
                                                isConnected = true
                                            }
                                        }
                                    },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(Modifier.fillMaxSize()) {
                                        val r = size.minDimension / 2f
                                        drawCircle(metallicBrush, radius = r - 6f, style = Stroke(width = 4f))
                                        for (i in 0 until 36) {
                                            val a = Math.toRadians((i * 10).toDouble())
                                            drawLine(
                                                color = silverMetal.copy(alpha = 0.45f),
                                                start = Offset(center.x + (cos(a) * (r - 20f)).toFloat(), center.y + (sin(a) * (r - 20f)).toFloat()),
                                                end = Offset(center.x + (cos(a) * (r - 8f)).toFloat(), center.y + (sin(a) * (r - 8f)).toFloat()),
                                                strokeWidth = 2f
                                            )
                                        }
                                    }
                                    Surface(shape = CircleShape, color = cardDark, modifier = Modifier.size(104.dp).border(2.dp, metallicBrush, CircleShape)) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                            Icon(Icons.Default.Security, contentDescription = null, tint = silverMetal, modifier = Modifier.size(34.dp))
                                            Text(if (isConnecting) "..." else if (isConnected) "ACTIVE" else "CONNECT", color = orangeMetal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Surface(
                                color = cardDark,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, orangeMetal.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth().clickable { selectedTab = 1 }
                            ) {
                                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text(currentServer.name, color = textMain, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text("Ping: ${currentServer.pingMs} ms • Load: ${currentServer.loadPct}%", color = textMuted, fontSize = 11.sp)
                                    }
                                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = orangeMetal)
                                }
                            }
                        }

                        item {
                            Surface(color = cardDark, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, silverMetal.copy(alpha = 0.25f)), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("REAL-TIME TRAFFIC MOTION", color = silverMetal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(6.dp))
                                    Canvas(Modifier.fillMaxWidth().height(64.dp)) {
                                        val p1 = Path()
                                        val p2 = Path()
                                        val steps = 40
                                        for (i in 0..steps) {
                                            val x = (i / steps.toFloat()) * size.width
                                            val amp = if (isConnected) 22f else 9f
                                            val y1 = size.height / 2f + sin(i * 0.35f + wavePhase) * amp
                                            val y2 = size.height / 2f + cos(i * 0.28f - wavePhase) * (amp * 0.8f)
                                            if (i == 0) { p1.moveTo(x, y1); p2.moveTo(x, y2) } else { p1.lineTo(x, y1); p2.lineTo(x, y2) }
                                        }
                                        drawPath(p1, orangeMetal, style = Stroke(2.5f, cap = StrokeCap.Round))
                                        drawPath(p2, silverMetal.copy(alpha = 0.8f), style = Stroke(2f, cap = StrokeCap.Round))
                                    }
                                }
                            }
                        }

                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Surface(color = cardDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).clickable { selectedTab = 2 }) {
                                    Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.Speed, contentDescription = null, tint = orangeMetal)
                                        Text("${speedMbps.toInt()} Mbps", color = textMain, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text("Speed Test", color = textMuted, fontSize = 10.sp)
                                    }
                                }
                                Surface(color = cardDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).clickable {
                                    servers = servers.map { it.copy(pingMs = Random.nextInt(14, 120)) }
                                    diagMessage = "Ping updated"
                                }) {
                                    Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.NetworkPing, contentDescription = null, tint = silverMetal)
                                        Text("${currentServer.pingMs} ms", color = textMain, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text("Ping Test", color = textMuted, fontSize = 10.sp)
                                    }
                                }
                                Surface(color = cardDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).clickable {
                                    dnsStatus = if (settings.dnsLeakProtection) "SECURED" else "CHECK"
                                    diagMessage = "DNS Leak: $dnsStatus"
                                }) {
                                    Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = orangeMetal)
                                        Text(dnsStatus, color = textMain, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text("DNS Leak", color = textMuted, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Text("Servers", color = textMain, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                        itemsIndexed(servers) { idx, srv ->
                            Surface(
                                color = cardDark,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (idx == selectedServerIdx) orangeMetal else Color(0xFF262C36)),
                                modifier = Modifier.fillMaxWidth().clickable { selectedServerIdx = idx; selectedTab = 0 }
                            ) {
                                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(srv.name, color = textMain, fontWeight = FontWeight.SemiBold)
                                        Text("${srv.protocol} • Load ${srv.loadPct}%", color = textMuted, fontSize = 11.sp)
                                    }
                                    Text("${srv.pingMs} ms", color = orangeMetal, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                2 -> {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Speedometer & Diagnostics", color = textMain, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Surface(color = cardDark, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${speedMbps.toInt()} Mbps", color = orangeMetal, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp)
                                Text(diagMessage, color = textMuted, fontSize = 12.sp)
                            }
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    diagMessage = "Testing..."
                                    delay(400L)
                                    speedMbps = Random.nextInt(90, 280).toFloat()
                                    diagMessage = "Done: ${speedMbps.toInt()} Mbps"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = orangeMetal, contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Run Speed Test") }
                    }
                }

                else -> {
                    MeriSettingsScreen(
                        state = settings,
                        onStateChange = { settings = it },
                        onLockNow = { isLocked = true },
                        onImportConfigClick = { showImportDialog = true },
                        onOpenAdminDialog = { showAdminDialog = true }
                    )
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = cardDark,
            title = { Text("Import Config", color = textMain) },
            text = { OutlinedTextField(value = importText, onValueChange = { importText = it }, placeholder = { Text("vless:// or wg://") }) },
            confirmButton = {
                Button(onClick = {
                    if (importText.isNotBlank()) {
                        servers = servers + MeriServer("Custom Node", "Custom", 20, 12, importText.trim())
                        importText = ""
                    }
                    showImportDialog = false
                }) { Text("Save") }
            }
        )
    }

    if (showAdminDialog) {
        AlertDialog(
            onDismissRequest = { showAdminDialog = false },
            containerColor = cardDark,
            title = { Text("Admin Panel", color = textMain) },
            text = { OutlinedTextField(value = announcement, onValueChange = { announcement = it }) },
            confirmButton = { Button(onClick = { showAdminDialog = false }) { Text("OK") } }
        )
    }
}
