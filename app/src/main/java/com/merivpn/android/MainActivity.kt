package com.merivpn.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL

private const val MERI_CONFIG_URL =
    "https://raw.githubusercontent.com/danelghadry-droid/MeriVpn-4469/main/config.json"
private const val MERI_ADMIN_PASS = "ghadry##2960638727"

data class VpnServer(
    val id: String,
    val country: String,
    val city: String,
    val flag: String = "🌐",
    val host: String,
    val port: Int = 443
)

data class RemoteAnnouncement(
    val active: Boolean = false,
    val title: String = "اطلاعیه MeriVpn",
    val message: String = ""
)

data class ReleaseInfo(
    val versionCode: Int = 1,
    val versionName: String = "1.0.0",
    val apkUrl: String = ""
)

data class MeriRemoteConfig(
    val servers: List<VpnServer>,
    val announcement: RemoteAnnouncement,
    val release: ReleaseInfo
)

val DEFAULT_MERI_SERVERS = listOf(
    VpnServer("NL-AMS", "Netherlands", "Amsterdam", "🇳🇱", "1.1.1.1", 443),
    VpnServer("DE-FRA", "Germany", "Frankfurt", "🇩🇪", "8.8.8.8", 443),
    VpnServer("TR-IST", "Turkey", "Istanbul", "🇹🇷", "1.0.0.1", 443),
    VpnServer("FI-HEL", "Finland", "Helsinki", "🇫🇮", "9.9.9.9", 443)
)

suspend fun fetchMeriConfig(fallbackServers: List<VpnServer> = DEFAULT_MERI_SERVERS): MeriRemoteConfig =
    withContext(Dispatchers.IO) {
        runCatching {
            val raw = URL(MERI_CONFIG_URL).readText()
            val root = JSONObject(raw)

            val annObj = root.optJSONObject("announcement")
            val announcement = RemoteAnnouncement(
                active = annObj?.optBoolean("active", false) ?: false,
                title = annObj?.optString("title", "اطلاعیه MeriVpn") ?: "اطلاعیه MeriVpn",
                message = annObj?.optString("message", "") ?: ""
            )

            val relObj = root.optJSONObject("release")
            val release = ReleaseInfo(
                versionCode = relObj?.optInt("versionCode", 1) ?: 1,
                versionName = relObj?.optString("versionName", "1.0.0") ?: "1.0.0",
                apkUrl = relObj?.optString("apkUrl", "") ?: ""
            )

            val list = mutableListOf<VpnServer>()
            root.optJSONArray("servers")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    list.add(
                        VpnServer(
                            id = o.optString("id"),
                            country = o.optString("country"),
                            city = o.optString("city"),
                            flag = o.optString("flag", "🌐"),
                            host = o.optString("host"),
                            port = o.optInt("port", 443)
                        )
                    )
                }
            }

            MeriRemoteConfig(
                servers = if (list.isNotEmpty()) list else fallbackServers,
                announcement = announcement,
                release = release
            )
        }.getOrElse {
            MeriRemoteConfig(fallbackServers, RemoteAnnouncement(), ReleaseInfo())
        }
    }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MeriVpnScreen()
        }
    }
}

@Composable
fun MeriVpnScreen() {
    val servers = remember { mutableStateListOf<VpnServer>().apply { addAll(DEFAULT_MERI_SERVERS) } }
    var selectedServer by remember { mutableStateOf(servers.first()) }
    var announcement by remember { mutableStateOf(RemoteAnnouncement()) }
    var releaseInfo by remember { mutableStateOf(ReleaseInfo()) }
    var showAdminDialog by remember { mutableStateOf(false) }

    val bgDark = Color(0xFF0D0F14)
    val panelFill = Color(0xFF151821)
    val goldAccent = Color(0xFFE5B557)
    val inkPrimary = Color.White
    val inkSecondary = Color(0xFFB8C0D0)

    LaunchedEffect(Unit) {
        val cfg = fetchMeriConfig(DEFAULT_MERI_SERVERS)
        servers.clear()
        servers.addAll(cfg.servers)
        selectedServer = servers.firstOrNull() ?: selectedServer
        announcement = cfg.announcement
        releaseInfo = cfg.release
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = bgDark
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("MeriVpn", color = goldAccent, fontSize = 24.sp, fontWeight = FontWeight.Bold)

            if (announcement.active && announcement.message.isNotBlank()) {
                Surface(
                    color = panelFill,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(announcement.title, color = goldAccent, fontWeight = FontWeight.Bold)
                        Text(announcement.message, color = inkPrimary, fontSize = 13.sp)
                    }
                }
            }

            Text(
                "سرور فعال: ${selectedServer.flag} ${selectedServer.city} (${selectedServer.host}:${selectedServer.port})",
                color = inkPrimary
            )

            servers.forEach { srv ->
                val isSelected = srv.id == selectedServer.id && srv.host == selectedServer.host
                Surface(
                    color = if (isSelected) goldAccent.copy(alpha = 0.16f) else panelFill,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (isSelected) goldAccent else inkSecondary.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedServer = srv }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${srv.flag} ${srv.country} - ${srv.city}", color = inkPrimary)
                        Text(srv.host, color = inkSecondary, fontSize = 12.sp)
                    }
                }
            }

            Button(
                onClick = { showAdminDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = goldAccent, contentColor = Color(0xFF1A1006)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("پنل ادمین", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showAdminDialog) {
        AdminPanelDialog(
            currentServers = servers,
            currentAnnouncement = announcement,
            currentRelease = releaseInfo,
            panelFill = panelFill,
            goldAccent = goldAccent,
            inkPrimary = inkPrimary,
            inkSecondary = inkSecondary,
            onDismiss = { showAdminDialog = false },
            onAddServer = { newSrv ->
                servers.add(newSrv)
                selectedServer = newSrv
            },
            onSaveBroadcastAndRelease = { newAnn, newRel ->
                announcement = newAnn
                releaseInfo = newRel
            }
        )
    }
}

@Composable
fun AdminPanelDialog(
    currentServers: List<VpnServer>,
    currentAnnouncement: RemoteAnnouncement,
    currentRelease: ReleaseInfo,
    panelFill: Color,
    goldAccent: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    onDismiss: () -> Unit,
    onAddServer: (VpnServer) -> Unit,
    onSaveBroadcastAndRelease: (RemoteAnnouncement, ReleaseInfo) -> Unit
) {
    val clipboard = LocalClipboardManager.current

    var adminCode by remember { mutableStateOf("") }
    var adminPass by remember { mutableStateOf("") }
    var unlocked by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    var newCountry by remember { mutableStateOf("") }
    var newCity by remember { mutableStateOf("") }
    var newFlag by remember { mutableStateOf("🇩🇪") }
    var newHost by remember { mutableStateOf("") }
    var newPort by remember { mutableStateOf("443") }

    var annActive by remember { mutableStateOf(currentAnnouncement.active) }
    var annTitle by remember { mutableStateOf(currentAnnouncement.title) }
    var annMessage by remember { mutableStateOf(currentAnnouncement.message) }
    var relCode by remember { mutableStateOf(currentRelease.versionCode.toString()) }
    var relName by remember { mutableStateOf(currentRelease.versionName) }
    var relUrl by remember { mutableStateOf(currentRelease.apkUrl) }

    var statusMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = panelFill,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 18.dp)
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
                        if (!unlocked) "ورود ادمین MeriVpn" else "پنل ادمین (${currentServers.size} سرور)",
                        color = inkPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = inkSecondary)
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
                            if (adminCode.isNotBlank() && adminPass == MERI_ADMIN_PASS) {
                                unlocked = true
                                errorText = null
                            } else {
                                errorText = "کد یا رمز اشتباهه."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = goldAccent, contentColor = Color(0xFF1A1006)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("ورود به پنل", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Text("افزودن سرور جدید", color = goldAccent, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = newCountry, onValueChange = { newCountry = it }, label = { Text("کشور") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newCity, onValueChange = { newCity = it }, label = { Text("شهر") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newFlag, onValueChange = { newFlag = it }, label = { Text("پرچم") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newHost, onValueChange = { newHost = it }, label = { Text("IP / Host") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newPort, onValueChange = { newPort = it }, label = { Text("پورت") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    Button(
                        onClick = {
                            if (newCity.isNotBlank() && newHost.isNotBlank()) {
                                val countryVal = newCountry.ifBlank { "Custom" }
                                val id = "${countryVal.take(2).uppercase()}-${newCity.take(3).uppercase()}"
                                onAddServer(
                                    VpnServer(
                                        id = id,
                                        country = countryVal,
                                        city = newCity,
                                        flag = newFlag.ifBlank { "🌐" },
                                        host = newHost.trim(),
                                        port = newPort.toIntOrNull() ?: 443
                                    )
                                )
                                newCity = ""
                                newHost = ""
                                statusMsg = "سرور $id اضافه و فعال شد."
                            } else {
                                statusMsg = "شهر و Host را وارد کن."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = goldAccent, contentColor = Color(0xFF1A1006)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("افزودن سرور", fontWeight = FontWeight.Bold)
                    }

                    HorizontalDivider(color = inkSecondary.copy(alpha = 0.25f))
                    Text("پیام همگانی و آپدیت", color = goldAccent, fontWeight = FontWeight.Bold)

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = annActive, onCheckedChange = { annActive = it })
                        Text("نمایش پیام همگانی فعال باشد", color = inkPrimary, fontSize = 13.sp)
                    }
                    OutlinedTextField(value = annTitle, onValueChange = { annTitle = it }, label = { Text("عنوان پیام") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = annMessage, onValueChange = { annMessage = it }, label = { Text("متن پیام همگانی") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = relCode, onValueChange = { relCode = it }, label = { Text("versionCode") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = relName, onValueChange = { relName = it }, label = { Text("versionName") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = relUrl, onValueChange = { relUrl = it }, label = { Text("لینک APK") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                    Button(
                        onClick = {
                            val newAnn = RemoteAnnouncement(annActive, annTitle.trim(), annMessage.trim())
                            val newRel = ReleaseInfo(relCode.toIntOrNull() ?: 1, relName.trim(), relUrl.trim())
                            onSaveBroadcastAndRelease(newAnn, newRel)

                            val serversJson = JSONArray().apply {
                                currentServers.forEach { s ->
                                    put(JSONObject().apply {
                                        put("id", s.id)
                                        put("country", s.country)
                                        put("city", s.city)
                                        put("flag", s.flag)
                                        put("host", s.host)
                                        put("port", s.port)
                                    })
                                }
                            }
                            val jsonOut = JSONObject().apply {
                                put("announcement", JSONObject().apply {
                                    put("active", newAnn.active)
                                    put("title", newAnn.title)
                                    put("message", newAnn.message)
                                })
                                put("release", JSONObject().apply {
                                    put("versionCode", newRel.versionCode)
                                    put("versionName", newRel.versionName)
                                    put("apkUrl", newRel.apkUrl)
                                })
                                put("servers", serversJson)
                            }.toString(2)

                            clipboard.setText(AnnotatedString(jsonOut))
                            statusMsg = "ذخیره شد و JSON آماده برای config.json کپی شد."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("ذخیره و کپی JSON برای config.json")
                    }

                    if (statusMsg != null) {
                        Text(statusMsg.orEmpty(), color = goldAccent, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
