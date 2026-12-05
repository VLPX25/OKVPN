package com.okvpn.app

import android.app.Activity
import android.content.Context
import android.net.VpnService
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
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
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = PrimaryBlue, background = PureWhite)) {
                OkVpnApp()
            }
        }
    }
}

@Composable
fun OkVpnApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("okvpn_prefs", Context.MODE_PRIVATE) }
    var isConnected by remember { mutableStateOf(false) }
    var isConnecting by remember { mutableStateOf(false) }
    var currentTab by remember { mutableIntStateOf(0) }
    var customDns by remember { mutableStateOf(prefs.getString("custom_dns", "1.1.1.1") ?: "1.1.1.1") }
    var zeroLogShield by remember { mutableStateOf(prefs.getBoolean("zero_log_shield", true)) }

    LaunchedEffect(Unit) {
        VpnManager.init(context) { active -> isConnected = active; isConnecting = false }
    }

    val startVpn: () -> Unit = {
        isConnecting = true
        scope.launch(Dispatchers.IO) {
            try {
                val cfg = AutoConfigProvider.getOrCreateAutoConfig(context, customDns)
                VpnManager.connect(cfg)
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    isConnecting = false
                    Toast.makeText(context, "Errore: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val vpnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) startVpn()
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
                        Text("100% ANONIMA • 0 LOGS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AccentBlue, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = PureWhite) {
                NavigationBarItem(selected = currentTab == 0, onClick = { currentTab = 0 }, icon = { Icon(Icons.Default.Lock, null) }, label = { Text("VPN") })
                NavigationBarItem(selected = currentTab == 1, onClick = { currentTab = 1 }, icon = { Icon(Icons.Default.Settings, null) }, label = { Text("Impostazioni") })
            }
        },
        containerColor = SoftBlueBg
    ) { padding ->
        if (currentTab == 0) {
            HomeScreen(Modifier.padding(padding), isConnected, isConnecting, customDns) {
                if (isConnecting) return@HomeScreen
                if (isConnected) scope.launch(Dispatchers.IO) { VpnManager.disconnect() }
                else {
                    val intent = VpnService.prepare(context)
                    if (intent != null) vpnLauncher.launch(intent) else startVpn()
                }
            }
        } else {
            SettingsScreen(Modifier.padding(padding), customDns, zeroLogShield,
                onSelectDns = { customDns = it; prefs.edit().putString("custom_dns", it).apply() },
                onToggleZeroLog = { zeroLogShield = it; prefs.edit().putBoolean("zero_log_shield", it).apply() },
                onResetIdentity = {
                    scope.launch(Dispatchers.IO) {
                        if (isConnected) VpnManager.disconnect()
                        AutoConfigProvider.getOrCreateAutoConfig(context, customDns, true)
                        withContext(Dispatchers.Main) { Toast.makeText(context, "Nuova chiave generata!", Toast.LENGTH_SHORT).show() }
                    }
                }
            )
        }
    }
}

@Composable
fun WifiOkLogo(isConnected: Boolean) {
    val c = if (isConnected) ConnectedGreen else PrimaryBlue
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(modifier = Modifier.size(110.dp, 85.dp)) {
            val w = size.width; val h = size.height
            val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            drawArc(c, 225f, 90f, false, Offset(w * 0.05f, h * 0.1f), Size(w * 0.9f, h * 1.1f), style = stroke)
            drawArc(c, 225f, 90f, false, Offset(w * 0.22f, h * 0.35f), Size(w * 0.56f, h * 0.7f), style = stroke)
            drawCircle(c, 7.dp.toPx(), Offset(w / 2f, h * 0.85f))
        }
        Text("OK", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = c, letterSpacing = 2.sp)
    }
}

@Composable
fun HomeScreen(modifier: Modifier, isConnected: Boolean, isConnecting: Boolean, customDns: String, onToggle: () -> Unit) {
    Column(modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = PureWhite), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(when { isConnecting -> "Creazione tunnel sicuro..."; isConnected -> "Sei protetto e anonimo"; else -> "Connessione non protetta" }, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (isConnected) ConnectedGreen else TextDark)
                Spacer(Modifier.height(6.dp))
                Text(if (isConnected) "IP mascherato • WireGuard attivo" else "Premi CONNECT per attivare subito la VPN", fontSize = 13.sp, color = Color.Gray, textAlign = TextAlign.Center)
            }
        }
        Surface(Modifier.size(210.dp), shape = CircleShape, color = PureWhite, shadowElevation = 6.dp, border = BorderStroke(3.dp, if (isConnected) ConnectedGreen else AccentBlue.copy(0.25f))) {
            Box(contentAlignment = Alignment.Center) { WifiOkLogo(isConnected) }
        }
        Column(Modifier.fillMaxWidth()) {
            Button(onClick = onToggle, enabled = !isConnecting, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = if (isConnected) Color(0xFFD32F2F) else PrimaryBlue)) {
                Text(when { isConnecting -> "CONNESSIONE..."; isConnected -> "DISCONNECT"; else -> "CONNECT" }, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = PureWhite)
            }
            Spacer(Modifier.height(12.dp))
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = PureWhite), shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Server: Automatico", fontSize = 12.sp, color = Color.DarkGray)
                    Text("DNS: $customDns", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(modifier: Modifier, customDns: String, zeroLog: Boolean, onSelectDns: (String) -> Unit, onToggleZeroLog: (Boolean) -> Unit, onResetIdentity: () -> Unit) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Impostazioni", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
        Card(colors = CardDefaults.cardColors(containerColor = PureWhite), shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("Server DNS Anonimo", fontWeight = FontWeight.SemiBold, color = TextDark)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = customDns == "1.1.1.1", onClick = { onSelectDns("1.1.1.1") }, label = { Text("Cloudflare") })
                    FilterChip(selected = customDns == "9.9.9.9", onClick = { onSelectDns("9.9.9.9") }, label = { Text("Quad9") })
                    FilterChip(selected = customDns == "94.140.14.14", onClick = { onSelectDns("94.140.14.14") }, label = { Text("AdGuard") })
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = PureWhite), shape = RoundedCornerShape(12.dp)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("Modalità 0-Logs", fontWeight = FontWeight.SemiBold, color = TextDark)
                    Text("Nessun salvataggio locale o cloud", fontSize = 12.sp, color = Color.Gray)
                }
                Switch(checked = zeroLog, onCheckedChange = onToggleZeroLog)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = PureWhite), shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("Identità Crittografica", fontWeight = FontWeight.SemiBold, color = TextDark)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onResetIdentity, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Default.Refresh, null, tint = PrimaryBlue)
                    Spacer(Modifier.width(8.dp))
                    Text("Rigenera Chiave & Nuovo IP", color = PrimaryBlue)
                }
            }
        }
    }
}
