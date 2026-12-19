package com.example.aerokit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.aerokit.data.ConnectionMonitorRepository
import com.example.aerokit.data.NetworkDashboardSnapshot
import com.example.aerokit.data.NetworkDiagnosticsRepository
import com.example.aerokit.data.NetworkTransportType
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroSansFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun NetworkDashboardScreen(
    onBackClick: () -> Unit,
    onNavigateToRoute: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = AeroThemeTokens.palette

    var snapshot by remember {
        mutableStateOf(NetworkDiagnosticsRepository.readDashboardSnapshot(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        var collectorJob: Job? = null
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    snapshot = NetworkDiagnosticsRepository.readDashboardSnapshot(context)
                    collectorJob?.cancel()
                    collectorJob = CoroutineScope(Dispatchers.Main.immediate).launch {
                        NetworkDiagnosticsRepository.observeConnectivity(context).collect { latest ->
                            snapshot = latest
                            ConnectionMonitorRepository.recordSnapshotTransitionIfChanged(context, latest)
                        }
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    collectorJob?.cancel()
                    collectorJob = null
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            collectorJob?.cancel()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val centerTools = remember {
        listOfNotNull(
            ToolRegistry.toolById("wifi_analyzer"),
            ToolRegistry.toolById("speed_test"),
            ToolRegistry.toolById("ping_test"),
            ToolRegistry.toolById("dns_lookup"),
            ToolRegistry.toolById("ip_info"),
            ToolRegistry.toolById("connection_monitor"),
            ToolRegistry.toolById("network_report")
        )
    }

    ToolScreenScaffold(
        title = "Network Dashboard",
        subtitle = "CONNECTIVITY CENTER // LIVE TELEMETRY",
        tool = AeroTool.NETWORK_TOOLS,
        onBackClick = onBackClick,
        toolId = "network_dashboard",
        topBarActions = {
            AeroActionIcon(
                vector = AeroVectors.Refresh,
                contentDescription = "Refresh network telemetry",
                onClick = {
                    snapshot = NetworkDiagnosticsRepository.readDashboardSnapshot(context)
                }
            )
        }
    ) {
        item {
            DashboardHeroCard(
                snapshot = snapshot,
                onOpenMonitor = { onNavigateToRoute(Screen.ConnectionMonitor.route) },
                onRefresh = {
                    snapshot = NetworkDiagnosticsRepository.readDashboardSnapshot(context)
                }
            )
        }

        if (!snapshot.isConnected) {
            item {
                AeroInfoNoticeCard(
                    text = "Device is offline. Connect to Wi-Fi, Ethernet, or Mobile Data to run public IP, Ping, DNS, and Speed tests.",
                    isError = true
                )
            }
        } else if (!snapshot.isInternetValidated) {
            item {
                AeroInfoNoticeCard(
                    text = "Network is connected, but internet reachability is unvalidated (captive portal, firewall, or restricted DNS).",
                    isError = false
                )
            }
        }

        item {
            AeroSectionHeader(
                title = "Diagnostic Suites",
                count = "${centerTools.size}",
                showAccentDot = true
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                centerTools.chunked(2).forEach { rowTools ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowTools.forEach { tool ->
                            AeroCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dashboard_quick_${tool.id}"),
                                cornerRadius = 14.dp,
                                onClick = { onNavigateToRoute(tool.route) },
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AeroToolIcon(
                                        tool = tool.icon,
                                        size = 36.dp,
                                        iconSize = 18.dp,
                                        cornerRadius = 10.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tool.name,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp
                                            ),
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = tool.shortSubtitle.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = AeroMonoFontFamily,
                                                fontSize = 9.5.sp
                                            ),
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        if (rowTools.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        snapshot.wifiSummary?.let { wifi ->
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "WI-FI LINK SUMMARY",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.accent
                            )
                            Text(
                                text = wifi.signalQuality.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.textPrimary
                            )
                        }
                        DashboardKeyValueRow(
                            label = "SSID",
                            value = wifi.ssid ?: "Restricted (Grant Location in Wi-Fi Analyzer)",
                            monospace = false
                        )
                        AeroDivider()
                        DashboardKeyValueRow(
                            label = "Signal Strength",
                            value = wifi.rssiDbm?.let { "$it dBm" } ?: "Unavailable",
                            monospace = true
                        )
                        AeroDivider()
                        DashboardKeyValueRow(
                            label = "Link Speed",
                            value = wifi.linkSpeedMbps?.let { "$it Mbps" } ?: "Unavailable",
                            monospace = true
                        )
                        AeroDivider()
                        DashboardKeyValueRow(
                            label = "Band / Channel",
                            value = "${wifi.bandLabel ?: "—"} · Ch ${wifi.channel?.toString() ?: "—"}",
                            monospace = true
                        )
                        if (wifi.isIdentifierRestricted) {
                            AeroInfoNoticeCard(
                                text = "Wi-Fi SSID and BSSID are masked by Android. Grant Fine Location permission in Wi-Fi Analyzer to view network identifiers."
                            )
                        }
                    }
                }
            }
        }

        snapshot.mobileSummary?.let { mobile ->
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "MOBILE NETWORK",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                letterSpacing = 1.sp
                            ),
                            color = palette.accent
                        )
                        DashboardKeyValueRow(
                            label = "Operator",
                            value = mobile.operatorName ?: mobile.simOperatorName ?: "Unavailable"
                        )
                        AeroDivider()
                        DashboardKeyValueRow(label = "Technology", value = mobile.networkGeneration)
                        AeroDivider()
                        DashboardKeyValueRow(label = "Roaming", value = if (mobile.isRoaming) "Yes" else "No")
                        AeroDivider()
                        DashboardKeyValueRow(label = "Metered", value = if (mobile.isMetered) "Yes" else "No")
                        mobile.capabilityNote?.let { note ->
                            AeroInfoNoticeCard(text = note)
                        }
                    }
                }
            }
        }

        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ADDRESSING & DNS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            letterSpacing = 1.sp
                        ),
                        color = palette.accent
                    )
                    DashboardKeyValueRow("Active Interface", snapshot.activeInterfaceName ?: "None", monospace = true)
                    AeroDivider()
                    DashboardKeyValueRow("Local IPv4", snapshot.localIpv4, monospace = true)
                    snapshot.localIpv6?.let {
                        AeroDivider()
                        DashboardKeyValueRow("Local IPv6", it, monospace = true)
                    }
                    AeroDivider()
                    DashboardKeyValueRow(
                        label = "DNS Servers",
                        value = if (snapshot.dnsServers.isEmpty()) "Unavailable" else snapshot.dnsServers.joinToString(", "),
                        monospace = true
                    )
                    snapshot.domain?.let {
                        AeroDivider()
                        DashboardKeyValueRow("Search Domain", it, monospace = true)
                    }
                }
            }
        }

        if (snapshot.interfaces.isNotEmpty()) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "NETWORK INTERFACES [${snapshot.interfaces.size}]",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                letterSpacing = 1.sp
                            ),
                            color = palette.accent
                        )
                        snapshot.interfaces.take(8).forEachIndexed { idx, iface ->
                            val addrs = (iface.ipv4Addresses + iface.ipv6Addresses).joinToString(", ")
                            DashboardKeyValueRow(
                                label = "${iface.name}${iface.mtu?.let { " (MTU $it)" } ?: ""}",
                                value = addrs.ifBlank { if (iface.isUp) "UP (No IP)" else "DOWN" },
                                monospace = true
                            )
                            if (idx < snapshot.interfaces.take(8).lastIndex) AeroDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardHeroCard(
    snapshot: NetworkDashboardSnapshot,
    onOpenMonitor: () -> Unit,
    onRefresh: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    val isOnline = snapshot.isConnected
    AeroCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("network_dashboard_status_card"),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (isOnline) palette.accent else palette.textSecondary)
                    )
                    Text(
                        text = if (isOnline) "LIVE // ONLINE" else "OFFLINE // NO ROUTE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = if (isOnline) palette.accent else palette.textSecondary,
                        modifier = Modifier.testTag("dashboard_live_badge")
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceSecondary)
                        .border(1.dp, palette.divider, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (snapshot.isMetered) "METERED" else "UNMETERED",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontSize = 10.sp
                        ),
                        color = palette.textSecondary
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surfaceSecondary)
                        .border(1.dp, palette.divider, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (snapshot.transportType) {
                            NetworkTransportType.WIFI -> AeroVectors.WifiAnalyzer
                            NetworkTransportType.OFFLINE -> AeroVectors.Close
                            else -> AeroVectors.NetworkTools
                        },
                        contentDescription = snapshot.transportLabel,
                        tint = if (isOnline) palette.textPrimary else palette.textSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = snapshot.transportLabel,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = AeroDotMatrixFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("dashboard_transport_label")
                    )
                    Text(
                        text = snapshot.connectionStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.testTag("dashboard_connection_status")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AeroStatBox(
                    label = "Down Cap",
                    value = snapshot.downstreamBandwidthMbps?.let { "$it Mbps" } ?: "—",
                    highlightAccent = isOnline,
                    modifier = Modifier.weight(1f)
                )
                AeroStatBox(
                    label = "Up Cap",
                    value = snapshot.upstreamBandwidthMbps?.let { "$it Mbps" } ?: "—",
                    modifier = Modifier.weight(1f)
                )
                AeroStatBox(
                    label = "Validated",
                    value = if (snapshot.isInternetValidated) "YES" else "NO",
                    modifier = Modifier.weight(0.85f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AeroPrimaryButton(
                    onClick = onRefresh,
                    useAccent = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_refresh_button")
                ) {
                    Text("Refresh")
                }
                AeroPrimaryButton(
                    onClick = onOpenMonitor,
                    useAccent = false,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_open_monitor_button")
                ) {
                    Text("Live Log")
                }
            }
        }
    }
}

@Composable
internal fun DashboardKeyValueRow(
    label: String,
    value: String,
    monospace: Boolean = false
) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = if (monospace) AeroMonoFontFamily else AeroSansFontFamily
            ),
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
