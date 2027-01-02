package com.example.ui.tools

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.data.logic.NetworkApi
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class NetworkSnapshot(
    val connected: Boolean,
    val transports: List<String>,
    val validated: Boolean,
    val metered: Boolean,
    val hasInternet: Boolean,
    val downstreamKbps: Int,
    val upstreamKbps: Int,
)

private fun readNetworkSnapshot(cm: ConnectivityManager?): NetworkSnapshot {
    if (cm == null) return NetworkSnapshot(false, emptyList(), false, false, false, 0, 0)
    val network = cm.activeNetwork ?: return NetworkSnapshot(false, emptyList(), false, false, false, 0, 0)
    val caps = cm.getNetworkCapabilities(network) ?: return NetworkSnapshot(false, emptyList(), false, false, false, 0, 0)
    val transports = buildList {
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) add("Wi-Fi")
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) add("Cellular")
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) add("Ethernet")
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) add("VPN")
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) add("Bluetooth")
    }
    return NetworkSnapshot(
        connected = true,
        transports = transports,
        validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
        metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
        hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
        downstreamKbps = caps.linkDownstreamBandwidthKbps,
        upstreamKbps = caps.linkUpstreamBandwidthKbps,
    )
}

@Composable
fun WifiAnalyzerTool(vm: AeroViewModel, initialTab: String? = null) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val tool = remember { ToolRegistry.toolById("wifi_analyzer")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var activeTab by remember(initialTab) { mutableIntStateOf(if (initialTab == "events") 1 else 0) }
    val cm = remember(ctx) { ctx.getSystemService(ConnectivityManager::class.java) }
    var snapshot by remember { mutableStateOf(readNetworkSnapshot(cm)) }
    var events by remember { mutableStateOf<List<String>>(emptyList()) }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    fun pushEvent(msg: String) {
        events = (listOf("${timeFmt.format(Date())} · $msg") + events).take(25)
    }

    fun readNetworkInfo(): List<Pair<String, String>> {
        val net = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(net)
        val lp = cm?.getLinkProperties(net)
        val wifiInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            caps?.transportInfo as? WifiInfo
        } else {
            val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION") wm?.connectionInfo
        }
        val transport = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Other"
        }
        val downKbps = caps?.linkDownstreamBandwidthKbps ?: 0
        val upKbps = caps?.linkUpstreamBandwidthKbps ?: 0
        val ipv4 = lp?.linkAddresses?.firstOrNull { it.address.address.size == 4 }?.address?.hostAddress ?: "—"
        val dns = lp?.dnsServers?.joinToString(", ") { it.hostAddress ?: "" }.takeUnless { it.isNullOrBlank() } ?: "—"
        return buildList {
            add("Connection Status" to if (caps != null) "Online" else "Offline")
            add("Transport Type" to transport)
            add("Downlink Estimate" to if (downKbps > 0) "${downKbps / 1000} Mbps" else "—")
            add("Uplink Estimate" to if (upKbps > 0) "${upKbps / 1000} Mbps" else "—")
            add("Validated Internet" to if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true) "Yes" else "No")
            add("Metered Connection" to if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false) "Yes" else "No")
            add("Local IPv4" to ipv4)
            add("DNS Servers" to dns)
            if (transport == "Wi-Fi" && wifiInfo != null) {
                if (wifiInfo.linkSpeed > 0) add("Wi-Fi Link Speed" to "${wifiInfo.linkSpeed} Mbps")
                if (wifiInfo.frequency > 0) {
                    val band = if (wifiInfo.frequency >= 5925) "6 GHz" else if (wifiInfo.frequency >= 4900) "5 GHz" else "2.4 GHz"
                    add("Frequency / Band" to "${wifiInfo.frequency} MHz ($band)")
                }
                if (wifiInfo.rssi != -127) add("Signal Strength (RSSI)" to "${wifiInfo.rssi} dBm")
            }
        }
    }

    var rows by remember { mutableStateOf(readNetworkInfo()) }

    DisposableEffect(cm) {
        if (cm == null) return@DisposableEffect onDispose {}
        val mainHandler = Handler(Looper.getMainLooper())
        var disposed = false
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                mainHandler.post {
                    if (disposed) return@post
                    snapshot = readNetworkSnapshot(cm)
                    rows = readNetworkInfo()
                    pushEvent("Network available (${snapshot.transports.joinToString("/").ifBlank { "Other" }})")
                }
            }

            override fun onLost(network: Network) {
                mainHandler.post {
                    if (disposed) return@post
                    snapshot = readNetworkSnapshot(cm)
                    rows = readNetworkInfo()
                    pushEvent("Network lost")
                }
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                mainHandler.post {
                    if (disposed) return@post
                    snapshot = readNetworkSnapshot(cm)
                    rows = readNetworkInfo()
                }
            }
        }
        runCatching { cm.registerDefaultNetworkCallback(callback) }
        onDispose {
            disposed = true
            mainHandler.removeCallbacksAndMessages(null)
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        SegmentedOptionBar(
            options = listOf("Overview", "Live Events"),
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            modifier = Modifier.testTag("wifi_analyzer_mode_tabs"),
        )

        if (activeTab == 0) {
            AeroCard(contentPadding = PaddingValues(0.dp)) {
                rows.forEachIndexed { idx, (k, v) ->
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(k.uppercase(), color = c.muted, fontFamily = AeroMono, fontSize = 11.sp, modifier = Modifier.weight(0.45f))
                        Text(v, color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Medium, fontSize = 12.5.sp)
                    }
                    if (idx < rows.lastIndex) HorizontalDivider(color = c.divider)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AeroButton("Refresh", icon = Icons.Outlined.Refresh, variant = AeroButtonVariant.SECONDARY, onClick = {
                    rows = readNetworkInfo()
                    snapshot = readNetworkSnapshot(cm)
                }, modifier = Modifier.weight(1f))
                CopyButton(text = rows.joinToString("\n") { "${it.first}: ${it.second}" }, onCopy = { vm.copyText(it) }, label = "Copy Details", modifier = Modifier.weight(1f))
            }
        } else {
            ToolInfoBanner(
                text = "Respects Android privacy restrictions — monitors active transport types and capability flags without requesting location or reading private identifiers like SSID/BSSID.",
                icon = Icons.Outlined.CellTower,
            )

            AeroCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile(
                        label = "Status",
                        value = if (snapshot.connected) "CONNECTED" else "OFFLINE",
                        valueColor = if (snapshot.connected) c.ink else c.accent,
                        modifier = Modifier.weight(1f),
                    )
                    ImageMetricTile(
                        label = "Validated",
                        value = if (snapshot.validated) "Yes" else "No",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile(
                        label = "Transport",
                        value = snapshot.transports.joinToString(", ").ifBlank { "None" },
                        modifier = Modifier.weight(1f),
                    )
                    ImageMetricTile(
                        label = "Metered",
                        value = if (snapshot.metered) "Yes" else "Unmetered",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Est. Down", if (snapshot.downstreamKbps > 0) "${snapshot.downstreamKbps / 1000} Mbps" else "—", modifier = Modifier.weight(1f))
                    ImageMetricTile("Est. Up", if (snapshot.upstreamKbps > 0) "${snapshot.upstreamKbps / 1000} Mbps" else "—", modifier = Modifier.weight(1f))
                }
            }

            AeroCard {
                AeroSectionHeader(
                    title = "Live Connectivity Events",
                    count = "${events.size}",
                    trailing = if (events.isNotEmpty()) {
                        {
                            AeroButton("Clear", variant = AeroButtonVariant.GHOST, compact = true, onClick = { events = emptyList() })
                        }
                    } else null,
                )
                Spacer(Modifier.height(8.dp))
                if (events.isEmpty()) {
                    Text(
                        text = "Monitoring network callbacks… Switch Wi-Fi, mobile data, or Airplane Mode to log transitions.",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 12.5.sp,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        events.forEach { ev ->
                            Text(
                                text = ev,
                                color = c.ink,
                                fontFamily = AeroMono,
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(c.surface2)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpeedTestTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("speed_test")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var running by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf("Ready") }
    var liveMbps by remember { mutableDoubleStateOf(0.0) }
    var latest by remember { mutableStateOf<SpeedTestRecord?>(null) }

    fun startTest() {
        if (running) return
        running = true
        liveMbps = 0.0
        stage = "Starting…"
        scope.launch {
            NetworkApi.runSpeedTest { s, mbps ->
                launch(Dispatchers.Main.immediate) {
                    stage = s
                    liveMbps = mbps
                }
            }.onSuccess { rec ->
                latest = rec
                liveMbps = rec.downloadMbps
                stage = "Complete"
                AeroSession.updateNetwork { it.copy(lastSpeed = rec) }
                vm.haptic(18L)
            }.onFailure {
                stage = "Failed: ${it.message ?: "Network error"}"
                vm.showToast("Speed test failed", ToastTone.ERROR)
            }
            running = false
        }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)

        AeroCard {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(180.dp)) {
                    val progress = (liveMbps / 150.0).toFloat().coerceIn(0f, 1f)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawArc(c.surface2, 135f, 270f, false, style = Stroke(14.dp.toPx(), cap = StrokeCap.Round))
                        drawArc(c.accent, 135f, 270f * progress, false, style = Stroke(14.dp.toPx(), cap = StrokeCap.Round))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(String.format(Locale.US, "%.1f", liveMbps), color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 36.sp)
                        Text("MBPS", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
                    }
                }
                Text(stage, color = c.muted, fontFamily = AeroMono, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                AeroButton(
                    text = if (running) "Running Test…" else "Start Speed Test",
                    icon = Icons.Outlined.Speed,
                    variant = AeroButtonVariant.ACCENT,
                    enabled = !running,
                    onClick = { startTest() },
                )
            }
            latest?.let { r ->
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("Down Mbps", String.format(Locale.US, "%.1f", r.downloadMbps), Modifier.weight(1f))
                    StatTile("Up Mbps", String.format(Locale.US, "%.1f", r.uploadMbps), Modifier.weight(1f))
                    StatTile("Ping ms", String.format(Locale.US, "%.0f", r.pingMs), Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun PingTestTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("ping_test")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var host by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PingResult?>(null) }

    fun run() {
        if (running || host.isBlank()) return
        running = true
        scope.launch {
            val res = NetworkApi.runPing(host, 5)
            result = res
            AeroSession.updateNetwork { it.copy(lastPing = res) }
            running = false
        }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)

        AeroCard {
            AeroTextField(value = host, onValueChange = { host = it }, label = "Target HTTPS Endpoint", placeholder = "HTTPS URL", mono = true)
            Spacer(Modifier.height(12.dp))
            AeroButton(if (running) "Pinging…" else "Run 5 Probes", icon = Icons.Outlined.NetworkPing, variant = AeroButtonVariant.ACCENT, enabled = !running, onClick = { run() }, modifier = Modifier.fillMaxWidth())
        }

        result?.let { r ->
            AeroCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Avg RTT", r.avgMs?.let { "${"%.0f".format(it)} ms" } ?: "—", Modifier.weight(1f))
                    StatTile("Jitter", r.jitterMs?.let { "${"%.1f".format(it)} ms" } ?: "—", Modifier.weight(1f))
                    StatTile("Loss", "${"%.0f".format(r.packetLossPct)}%", Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                r.samples.forEach { s ->
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text("SEQ #${s.seq}", color = c.muted, fontFamily = AeroMono, fontSize = 12.sp)
                        Text(
                            if (s.ok && s.ms != null) "${"%.1f".format(s.ms)} ms" else "TIMEOUT",
                            color = if (s.ok) c.ok else c.accent, fontFamily = AeroMono, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DnsLookupTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("dns_lookup")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var domain by remember { mutableStateOf("") }
    var recordType by remember { mutableStateOf("A") }
    var busy by remember { mutableStateOf(false) }
    var snap by remember { mutableStateOf<DnsLookupSnapshot?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun lookup() {
        if (busy || domain.isBlank()) return
        busy = true
        error = null
        scope.launch {
            NetworkApi.lookupDns(domain, recordType).onSuccess {
                snap = it
                AeroSession.updateNetwork { s -> s.copy(lastDns = it) }
            }.onFailure { error = it.message ?: "Lookup failed" }
            busy = false
        }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)

        AeroCard {
            AeroTextField(value = domain, onValueChange = { domain = it }, label = "Domain Name", placeholder = "Domain name", mono = true)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf("A", "AAAA", "CNAME", "MX", "TXT", "NS").forEach { t -> AeroChip(t, recordType == t, { recordType = t }) }
            }
            Spacer(Modifier.height(12.dp))
            AeroButton(if (busy) "Resolving…" else "Resolve DNS", icon = Icons.Outlined.Dns, variant = AeroButtonVariant.ACCENT, enabled = !busy, onClick = { lookup() }, modifier = Modifier.fillMaxWidth())
        }

        error?.let { AeroCard { Text(it, color = c.accent, fontFamily = AeroMono, fontSize = 12.sp) } }

        snap?.let { s ->
            AeroCard {
                AeroSectionHeader("${s.domain} · ${s.recordType}", count = "${s.latencyMs} ms · ${s.provider}")
                Spacer(Modifier.height(10.dp))
                if (s.records.isEmpty()) {
                    Text("No ${s.recordType} records returned.", color = c.muted, fontFamily = AeroSans, fontSize = 13.sp)
                } else {
                    s.records.forEachIndexed { i, rec ->
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Text("${rec.typeName} · TTL ${rec.ttl}s", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                            Text(rec.data, color = c.ink, fontFamily = AeroMono, fontSize = 13.sp)
                        }
                        if (i < s.records.lastIndex) HorizontalDivider(color = c.divider)
                    }
                }
            }
        }
    }
}

@Composable
fun IpInfoTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("ip_info")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var queryIp by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<IpLookupDetails?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun fetch() {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            NetworkApi.lookupIp(queryIp).onSuccess {
                info = it
                AeroSession.updateNetwork { s -> s.copy(ipDetails = it) }
            }.onFailure { error = it.message ?: "Lookup failed" }
            busy = false
        }
    }

    LaunchedEffect(Unit) { fetch() }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)

        AeroCard {
            AeroTextField(value = queryIp, onValueChange = { queryIp = it }, label = "IP Address (blank = your public IP)", placeholder = "IP address", mono = true)
            Spacer(Modifier.height(10.dp))
            AeroButton(if (busy) "Looking up…" else "Lookup IP", icon = Icons.Outlined.Public, variant = AeroButtonVariant.ACCENT, enabled = !busy, onClick = { fetch() }, modifier = Modifier.fillMaxWidth())
        }

        error?.let { AeroCard { Text(it, color = c.accent, fontFamily = AeroMono, fontSize = 12.sp) } }

        info?.let { d ->
            AeroCard {
                Text(d.ipVersion.uppercase(), color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                Text(d.ip, color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 28.sp)
                Text("Source: ${d.providerName}", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                Spacer(Modifier.height(10.dp))
                CopyButton(text = d.ip, onCopy = { vm.copyText(it) }, label = "Copy IP")
                Spacer(Modifier.height(12.dp))
                val fields = listOfNotNull(
                    d.city?.let { "City" to it },
                    d.region?.let { "Region" to it },
                    d.country?.let { "Country" to it },
                    d.isp?.let { "ISP" to it },
                    d.organization?.let { "Organization" to it },
                    d.asn?.let { "ASN" to it },
                    d.timezoneId?.let { "Timezone" to it },
                    d.currencyCode?.let { "Currency" to it },
                )
                fields.forEachIndexed { idx, (k, v) ->
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                        Text(k.uppercase(), color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
                        Text(v, color = c.ink, fontFamily = AeroMono, fontSize = 12.sp)
                    }
                    if (idx < fields.lastIndex) HorizontalDivider(color = c.divider)
                }
            }
        }
    }
}

@Composable
fun NetworkReportTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("network_report")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val snap by AeroSession.networkSnapshot.collectAsStateWithLifecycle()
    var redactIp by remember { mutableStateOf(true) }

    val reportText = remember(snap, redactIp) {
        buildString {
            appendLine("=== AeroKit Network Diagnostics Report ===")
            snap.ipDetails?.let { d ->
                val ipStr = if (redactIp) "[REDACTED]" else d.ip
                appendLine("Public IP: $ipStr (${d.ipVersion})")
                d.isp?.let { appendLine("ISP: $it") }
                d.asn?.let { appendLine("ASN: $it") }
                listOfNotNull(d.city, d.country).takeIf { it.isNotEmpty() }?.let { appendLine("Location: ${it.joinToString(", ")}") }
            } ?: appendLine("Public IP: Not yet tested")
            snap.lastSpeed?.let { s ->
                appendLine(String.format(Locale.US, "Speed Test: ↓ %.1f Mbps | ↑ %.1f Mbps | Ping %.0f ms | Jitter %.1f ms", s.downloadMbps, s.uploadMbps, s.pingMs, s.jitterMs))
            } ?: appendLine("Speed Test: Not yet run")
            snap.lastPing?.let { p ->
                appendLine("Ping (${p.host}): avg=${p.avgMs?.let { "%.1f".format(it) } ?: "—"} ms, loss=${"%.0f".format(p.packetLossPct)}%")
            } ?: appendLine("Ping Test: Not yet run")
            snap.lastDns?.let { d ->
                appendLine("DNS (${d.domain} ${d.recordType}): ${d.records.size} records in ${d.latencyMs} ms")
            } ?: appendLine("DNS Lookup: Not yet run")
        }.trimEnd()
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(title = tool.name, subtitle = tool.shortSubtitle, onBack = { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs)

        AeroCard {
            ToggleSwitchRow("Redact public IP address", redactIp, { redactIp = it }, description = "Hide your IP before copying or sharing this report.")
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.bg)
                    .border(1.dp, c.divider, RoundedCornerShape(12.dp))
                    .padding(12.dp),
            ) {
                Text(reportText, color = c.ink, fontFamily = AeroMono, fontSize = 12.sp, lineHeight = 18.sp)
            }
            Spacer(Modifier.height(12.dp))
            CopyButton(text = reportText, onCopy = { vm.copyText(it) }, label = "Copy Report")
        }

        AeroCard {
            AeroSectionHeader("Run Missing Diagnostics")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                AeroButton("IP Info", variant = AeroButtonVariant.SECONDARY, compact = true, onClick = { vm.openTool("ip_info") })
                AeroButton("Speed Test", variant = AeroButtonVariant.SECONDARY, compact = true, onClick = { vm.openTool("speed_test") })
                AeroButton("Ping Test", variant = AeroButtonVariant.SECONDARY, compact = true, onClick = { vm.openTool("ping_test") })
                AeroButton("DNS Lookup", variant = AeroButtonVariant.SECONDARY, compact = true, onClick = { vm.openTool("dns_lookup") })
            }
        }
    }
}
