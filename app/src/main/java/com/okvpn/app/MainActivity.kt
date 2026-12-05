package com.okvpn.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val PrimaryBlue = Color(0xFF0D47A1)
val AccentBlue = Color(0xFF1976D2)
val SoftBlueBg = Color(0xFFF4F7FB)
val PureWhite = Color(0xFFFFFFFF)
val TextDark = Color(0xFF102027)
val ConnectedGreen = Color(0xFF00897B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("okvpn_prefs", Context.MODE_PRIVATE)
        if (prefs.getBoolean("screen_shield", true)) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        }
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = PrimaryBlue, background = PureWhite)) {
                OkVpnApp { enabled ->
                    if (enabled) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }
    }
}

@Composable
fun OkVpnApp(onScreenShieldChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("okvpn_prefs", Context.MODE_PRIVATE) }

    var showIntro by remember { mutableStateOf(!prefs.getBoolean("onboarding_done", false)) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var isConnected by remember { mutableStateOf(false) }
    var isConnecting by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var publicIp by remember { mutableStateOf("Checking...") }
    var providerInfo by remember { mutableStateOf("Checking...") }
    var seconds by remember { mutableLongStateOf(0L) }

    var port by remember { mutableStateOf(prefs.getString("edge_port", "2408") ?: "2408") }
    var dns by remember { mutableStateOf(prefs.getString("custom_dns", "1.1.1.1") ?: "1.1.1.1") }
    var ipv6 by remember { mutableStateOf(prefs.getBoolean("block_ipv6", true)) }
    var autoRotate by remember { mutableStateOf(prefs.getBoolean("auto_rotate_key", false)) }
    var shield by remember { mutableStateOf(prefs.getBoolean("screen_shield", true)) }

    val refresh: () -> Unit = {
        scope.launch(Dispatchers.IO) {
            delay(1000)
            val res = AutoConfigProvider.fetchConnectionStatus()
            withContext(Dispatchers.Main) { publicIp = res.first; providerInfo = res.second }
        }
    }

    LaunchedEffect(Unit) {
        VpnManager.init(context) { active -> isConnected = active; isConnecting = false; refresh() }
        refresh()
        scope.launch(Dispatchers.IO) {
            val u = AppUpdater.checkForUpdate()
            if (u != null) withContext(Dispatchers.Main) { updateInfo = u }
        }
    }

    LaunchedEffect(isConnected) {
        if (isConnected) { seconds = 0L; while (isConnected) { delay(1000); seconds++ } } else seconds = 0L
    }

    val startVpn: () -> Unit = {
        isConnecting = true
        scope.launch(Dispatchers.IO) {
            try {
                val cfg = AutoConfigProvider.getOrCreateAutoConfig(context, dns, port, ipv6, false)
                VpnManager.connect(cfg)
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { isConnecting = false; Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show() }
            }
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) startVpn() else isConnecting = false
    }

    if (updateInfo != null) {
        Surface(Modifier.fillMaxSize(), color = PureWhite) {
            Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                Spacer(Modifier.height(10.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    WifiOkLogo(false)
                    Spacer(Modifier.height(16.dp))
                    Text("Update Required", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                    Text("New version available", fontSize = 14.sp, color = Color.Gray)
                }
                Button(onClick = { AppUpdater.openWebsiteForUpdate(context, updateInfo!!.redirectUrl) }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)) {
                    Text("GO TO WEBSITE TO UPDATE", fontWeight = FontWeight.Bold, color = PureWhite)
                }
                Text("VLPX25 GITHUB", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AccentBlue, letterSpacing = 2.sp)
            }
        }
        return
    }

    if (showIntro) {
        Surface(Modifier.fillMaxSize(), color = PureWhite) {
            Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                Spacer(Modifier.height(10.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    WifiOkLogo(false)
                    Spacer(Modifier.height(16.dp))
                    Text("Welcome to OKVPN", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                    Text("Zero-Log WireGuard Encryption for Android", fontSize = 14.sp, color = Color.Gray)
                }
                Button(onClick = { prefs.edit().putBoolean("onboarding_done", true).apply(); showIntro = false }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)) {
                    Text("GET STARTED", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = PureWhite)
                }
                Text("VLPX25 GITHUB", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AccentBlue, letterSpacing = 2.sp)
            }
        }
        return
    }

    Scaffold(
        topBar = {
            Surface(color = PureWhite, shadowElevation = 2.dp) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, null, tint = PrimaryBlue, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("OKVPN", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                    }
                    Surface(color = SoftBlueBg, shape = RoundedCornerShape(16.dp)) {
                        Text("100% ANONYMOUS • 0 LOGS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentBlue, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = PureWhite) {
                NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.Lock, null) }, label = { Text("VPN") })
                NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.VerifiedUser, null) }, label = { Text("Privacy") })
                NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Settings") })
            }
        },
        containerColor = SoftBlueBg
    ) { p ->
        when (tab) {
            0 -> HomeTab(Modifier.padding(p), isConnected, isConnecting, port, dns, publicIp, seconds, { tab = 1 }) {
                if (isConnecting) return@HomeTab
                if (isConnected) scope.launch(Dispatchers.IO) { VpnManager.disconnect(); if (autoRotate) AutoConfigProvider.purgeIdentity(context) }
                else { val i = VpnService.prepare(context); if (i != null) launcher.launch(i) else startVpn() }
            }
            1 -> PrivacyTab(Modifier.padding(p), publicIp, providerInfo, port, { refresh() }) { np ->
                port = np; prefs.edit().putString("edge_port", np).apply()
                if (isConnected) scope.launch(Dispatchers.IO) { VpnManager.disconnect(); delay(400); startVpn() }
            }
            else -> SettingsTab(Modifier.padding(p), dns, ipv6, autoRotate, shield,
                { dns = it; prefs.edit().putString("custom_dns", it).apply() },
                { ipv6 = it; prefs.edit().putBoolean("block_ipv6", it).apply() },
                { autoRotate = it; prefs.edit().putBoolean("auto_rotate_key", it).apply() },
                { shield = it; prefs.edit().putBoolean("screen_shield", it).apply(); onScreenShieldChange(it) },
                { context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS)) },
                { showIntro = true },
                { scope.launch(Dispatchers.IO) { if (isConnected) VpnManager.disconnect(); AutoConfigProvider.getOrCreateAutoConfig(context, dns, port, ipv6, true); withContext(Dispatchers.Main) { Toast.makeText(context, "New key generated!", Toast.LENGTH_SHORT).show() } } }
            )
        }
    }
}

@Composable
fun WifiOkLogo(isConnected: Boolean) {
    val c = if (isConnected) ConnectedGreen else PrimaryBlue
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(modifier = Modifier.size(105.dp, 80.dp)) {
            val w = size.width; val h = size.height
            val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            drawArc(c, 225f, 90f, false, Offset(w * 0.05f, h * 0.1f), Size(w * 0.9f, h * 1.1f), style = stroke)
            drawArc(c, 225f, 90f, false, Offset(w * 0.22f, h * 0.35f), Size(w * 0.56f, h * 0.7f), style = stroke)
            drawCircle(c, 7.dp.toPx(), Offset(w / 2f, h * 0.85f))
        }
        Text("OK", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = c, letterSpacing = 2.sp)
    }
}

@Composable
fun HomeTab(m: Modifier, conn: Boolean, loading: Boolean, port: String, dns: String, ip: String, sec: Long, onPriv: () -> Unit, onToggle: () -> Unit) {
    val t = String.format("%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
    Column(m.fillMaxSize().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = PureWhite), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(when { loading -> "Connecting..."; conn -> "Connection Protected"; else -> "Unprotected" }, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (conn) ConnectedGreen else TextDark)
                Text(if (conn) "Session: $t • WireGuard Active" else "Tap CONNECT to mask your IP", fontSize = 12.sp, color = Color.Gray)
            }
        }
        Surface(Modifier.size(180.dp), shape = CircleShape, color = PureWhite, shadowElevation = 6.dp, border = BorderStroke(3.dp, if (conn) ConnectedGreen else AccentBlue.copy(0.25f))) {
            Box(contentAlignment = Alignment.Center) { WifiOkLogo(conn) }
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = PureWhite), shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.padding(12.dp)) { Text("PUBLIC IP", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray); Text(ip, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (conn) ConnectedGreen else TextDark) }
                }
                Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = PureWhite), shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.padding(12.dp)) { Text("DNS & PORT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray); Text("$dns • UDP $port", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue) }
                }
            }
            Card(Modifier.fillMaxWidth().clickable { onPriv() }, colors = CardDefaults.cardColors(containerColor = PureWhite), shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Privacy & Stealth Ports", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Icon(Icons.Default.ChevronRight, null, tint = Color.Gray)
                }
            }
            Button(onClick = onToggle, enabled = !loading, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = if (conn) Color(0xFFD32F2F) else PrimaryBlue)) {
                Text(when { loading -> "CONNECTING..."; conn -> "DISCONNECT"; else -> "CONNECT" }, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = PureWhite)
            }
        }
    }
}

@Composable
fun PrivacyTab(m: Modifier, ip: String, org: String, port: String, onRef: () -> Unit, onPort: (String) -> Unit) {
    Column(m.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Privacy & Stealth Routing", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
        Card(colors = CardDefaults.cardColors(containerColor = PureWhite), shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Live IP Audit", fontWeight = FontWeight.Bold, color = TextDark)
                    IconButton(onClick = onRef, modifier = Modifier.size(24.dp)) { Icon(Icons.Default.Refresh, null, tint = PrimaryBlue) }
                }
                Text("Detected IP: $ip", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ConnectedGreen)
                Text("Provider: $org", fontSize = 12.sp, color = Color.Gray)
            }
        }
        AutoConfigProvider.portOptions.forEach { opt ->
            val sel = opt.id == port
            Card(Modifier.fillMaxWidth().clickable { onPort(opt.id) }, colors = CardDefaults.cardColors(containerColor = PureWhite), border = if (sel) BorderStroke(2.dp, PrimaryBlue) else null, shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) { Text(opt.name, fontWeight = FontWeight.SemiBold, color = TextDark, fontSize = 13.sp); Text(opt.desc, fontSize = 11.sp, color = Color.Gray) }
                    if (sel) Icon(Icons.Default.CheckCircle, null, tint = PrimaryBlue)
                }
            }
        }
    }
}

@Composable
fun SettingsTab(m: Modifier, dns: String, ipv6: Boolean, rot: Boolean, shd: Boolean, onDns: (String) -> Unit, onIpv6: (Boolean) -> Unit, onRot: (Boolean) -> Unit, onShd: (Boolean) -> Unit, onSys: () -> Unit, onIntro: () -> Unit, onReset: () -> Unit) {
    Column(m.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Security & Anonymity", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
        Card(colors = CardDefaults.cardColors(containerColor = PureWhite), shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("Anonymous DNS", fontWeight = FontWeight.SemiBold, color = TextDark)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = dns == "1.1.1.1", onClick = { onDns("1.1.1.1") }, label = { Text("Cloudflare") })
                    FilterChip(selected = dns == "9.9.9.9", onClick = { onDns("9.9.9.9") }, label = { Text("Quad9") })
                    FilterChip(selected = dns == "94.140.14.14", onClick = { onDns("94.140.14.14") }, label = { Text("AdGuard") })
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = PureWhite), shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Auto-Rotate Keys on Disconnect", fontSize = 13.sp); Switch(checked = rot, onCheckedChange = onRot) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("IPv6 Leak Protection", fontSize = 13.sp); Switch(checked = ipv6, onCheckedChange = onIpv6) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text("Anti-Screenshot Shield", fontSize = 13.sp); Switch(checked = shd, onCheckedChange = onShd) }
            }
        }
        OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) { Text("Regenerate Key & New IP", color = PrimaryBlue) }
        OutlinedButton(onClick = onSys, modifier = Modifier.fillMaxWidth()) { Text("System Kill-Switch Settings", color = PrimaryBlue) }
        TextButton(onClick = onIntro, modifier = Modifier.fillMaxWidth()) { Text("View App Presentation", color = AccentBlue) }
        Text("VLPX25 GITHUB • OKVPN", modifier = Modifier.fillMaxWidth().padding(8.dp), textAlign = TextAlign.Center, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AccentBlue)
    }
}
