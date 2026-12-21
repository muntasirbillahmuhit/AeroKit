package com.example.aerokit.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.content.ContextCompat
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.aerokit.R
import com.example.aerokit.data.NetworkDiagnosticsRepository
import com.example.aerokit.data.WifiAnalyzerSnapshot
import com.example.aerokit.data.WifiScanAp
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.util.findHostActivity
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens

@Composable
fun WifiAnalyzerScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = AeroThemeTokens.palette

    var lastScanTime by remember { mutableStateOf<Long?>(null) }
    var snapshot by remember {
        mutableStateOf(NetworkDiagnosticsRepository.readWifiAnalyzerSnapshot(context))
    }
    var scanNotice by remember { mutableStateOf<String?>(null) }
    var scanNoticeIsError by remember { mutableStateOf(false) }

    val activity = remember(context) { context.findHostActivity() }
    val permissionNavigator = com.example.aerokit.ui.components.LocalPermissionNavigator.current
    var wifiPermSnapshot by remember {
        mutableStateOf(
            com.example.aerokit.permissions.SmartPermissionManager.evaluateSnapshot(
                context = context,
                requirement = com.example.aerokit.permissions.SmartPermissionManager.wifiAnalyzerRequirement,
                activity = activity
            )
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { resultMap ->
        wifiPermSnapshot = com.example.aerokit.permissions.SmartPermissionManager.recordPermissionResult(
            context = context,
            requirement = com.example.aerokit.permissions.SmartPermissionManager.wifiAnalyzerRequirement,
            results = resultMap,
            activity = activity
        )
        snapshot = NetworkDiagnosticsRepository.readWifiAnalyzerSnapshot(context, lastScanTime)
        if (!snapshot.hasPermission) {
            scanNotice = if (wifiPermSnapshot.isPermanentlyDenied) {
                "Wi-Fi / Location permission is disabled in Android Settings. Open Settings to allow SSID, BSSID, and nearby access point scanning."
            } else {
                "Wi-Fi / Location permission denied or limited to approximate location. Android restricts SSID, BSSID, and nearby access point scanning until Nearby Wi-Fi or Fine Location permission is allowed."
            }
            scanNoticeIsError = true
        } else if (!snapshot.hasFineLocationPermission) {
            scanNotice = "Nearby Wi-Fi granted, but Fine Location is still needed on Android to reveal your connected SSID/BSSID."
            scanNoticeIsError = false
        } else {
            scanNotice = null
            scanNoticeIsError = false
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                wifiPermSnapshot = com.example.aerokit.permissions.SmartPermissionManager.evaluateSnapshot(
                    context = context,
                    requirement = com.example.aerokit.permissions.SmartPermissionManager.wifiAnalyzerRequirement,
                    activity = activity
                )
                snapshot = NetworkDiagnosticsRepository.readWifiAnalyzerSnapshot(context, lastScanTime)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val scanReceiver = object : BroadcastReceiver() {
            override fun onReceive(recvContext: Context?, intent: Intent?) {
                if (intent?.action != WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) return
                val updated = intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false)
                val now = System.currentTimeMillis()
                if (updated) {
                    lastScanTime = now
                }
                snapshot = NetworkDiagnosticsRepository.readWifiAnalyzerSnapshot(context, lastScanTime)
                scanNotice = if (updated) {
                    "Wi-Fi scan completed (${snapshot.nearbyNetworks.size} access points found)."
                } else {
                    "Showing cached Wi-Fi results (new scan throttled or incomplete)."
                }
                scanNoticeIsError = !updated
            }
        }
        val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        val receiverRegistered = runCatching {
            ContextCompat.registerReceiver(
                context,
                scanReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            true
        }.getOrDefault(false)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (receiverRegistered) {
                runCatching { context.unregisterReceiver(scanReceiver) }
            }
        }
    }

    ToolScreenScaffold(
        title = "Wi-Fi Analyzer",
        subtitle = "CHANNEL · RSSI · NEARBY SPECTRUM",
        tool = AeroTool.WIFI_ANALYZER,
        onBackClick = onBackClick,
        toolId = "wifi_analyzer",
        topBarActions = {
            AeroActionIcon(
                vector = AeroVectors.Refresh,
                contentDescription = "Refresh Wi-Fi telemetry",
                onClick = {
                    snapshot = NetworkDiagnosticsRepository.readWifiAnalyzerSnapshot(context, lastScanTime)
                }
            )
        }
    ) {
        if (!snapshot.hardwareAvailable) {
            item {
                AeroEmptyState(
                    icon = AeroVectors.WifiAnalyzer,
                    title = "Wi-Fi Hardware Unavailable",
                    message = snapshot.statusMessage
                )
            }
            return@ToolScreenScaffold
        }

        item {
            WifiPermissionAndControlCard(
                snapshot = snapshot,
                rationale = stringResource(R.string.network_wifi_permission_rationale),
                scanNotice = scanNotice,
                scanNoticeIsError = scanNoticeIsError,
                openSettingsInstead = wifiPermSnapshot.isPermanentlyDenied,
                onRequestPermissions = {
                    if (permissionNavigator != null) {
                        permissionNavigator.requestRequirement(
                            com.example.aerokit.permissions.SmartPermissionManager.wifiAnalyzerRequirement
                        ) {
                            snapshot = NetworkDiagnosticsRepository.readWifiAnalyzerSnapshot(context, lastScanTime)
                            scanNotice = null
                            scanNoticeIsError = false
                        }
                    } else if (wifiPermSnapshot.isPermanentlyDenied) {
                        com.example.aerokit.permissions.SmartPermissionManager.openAppSettings(context)
                    } else {
                        permissionLauncher.launch(NetworkDiagnosticsRepository.requiredWifiPermissions())
                    }
                },
                onScanClick = {
                    if (!snapshot.wifiEnabled) {
                        scanNotice = "Cannot scan: Wi-Fi radio is currently disabled."
                        scanNoticeIsError = true
                    } else {
                        val now = System.currentTimeMillis()
                        lastScanTime = now
                        val accepted = NetworkDiagnosticsRepository.triggerWifiScan(context)
                        if (accepted) {
                            scanNotice = "Wi-Fi scan requested. Results update when Android finishes scanning."
                            scanNoticeIsError = false
                        } else {
                            scanNotice = "Scan skipped or throttled by Android (maximum 4 foreground scans per 2 minutes)."
                            scanNoticeIsError = true
                        }
                        snapshot = NetworkDiagnosticsRepository.readWifiAnalyzerSnapshot(context, now)
                    }
                },
                onRefreshClick = {
                    scanNotice = null
                    scanNoticeIsError = false
                    snapshot = NetworkDiagnosticsRepository.readWifiAnalyzerSnapshot(context, lastScanTime)
                }
            )
        }

        item {
            val conn = snapshot.connection
            AeroCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wifi_connected_card"),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CURRENT CONNECTION",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                letterSpacing = 1.sp
                            ),
                            color = palette.accent
                        )
                        Text(
                            text = if (snapshot.wifiEnabled) {
                                conn?.bandLabel?.uppercase() ?: "WIFI ON"
                            } else {
                                "WIFI OFF"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.textPrimary
                        )
                    }

                    if (conn == null) {
                        Text(
                            text = if (snapshot.wifiEnabled) {
                                "Not associated with a Wi-Fi access point."
                            } else {
                                "Wi-Fi is currently turned off."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    } else {
                        Text(
                            text = conn.ssid ?: "SSID Hidden / Permission Needed",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = AeroDotMatrixFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier.testTag("wifi_connected_ssid")
                        )

                        conn.rssiDbm?.let { rssi ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "$rssi dBm (${conn.signalQuality})",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = AeroMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = palette.accent
                                    )
                                    Text(
                                        text = conn.channel?.let { "CH $it" } ?: "CH —",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = AeroMonoFontFamily),
                                        color = palette.textSecondary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { NetworkDiagnosticsRepository.rssiToNormalizedLevel(rssi) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = palette.accent,
                                    trackColor = palette.divider
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AeroStatBox(
                                label = "Frequency",
                                value = conn.frequencyMhz?.let { "$it MHz" } ?: "—",
                                modifier = Modifier.weight(1f)
                            )
                            AeroStatBox(
                                label = "Link Speed",
                                value = conn.linkSpeedMbps?.let { "$it Mbps" } ?: "—",
                                highlightAccent = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        AeroDivider()
                        DashboardKeyValueRow(
                            label = "BSSID",
                            value = conn.bssid ?: "Restricted by OS",
                            monospace = true
                        )
                        if (conn.rxLinkSpeedMbps != null || conn.txLinkSpeedMbps != null) {
                            AeroDivider()
                            DashboardKeyValueRow(
                                label = "RX / TX Link",
                                value = "${conn.rxLinkSpeedMbps ?: "—"} / ${conn.txLinkSpeedMbps ?: "—"} Mbps",
                                monospace = true
                            )
                        }
                    }
                }
            }
        }

        item {
            AeroSectionHeader(
                title = "Nearby Access Points",
                count = "${snapshot.nearbyNetworks.size}",
                showAccentDot = snapshot.nearbyNetworks.isNotEmpty()
            )
        }

        if (snapshot.nearbyNetworks.isEmpty()) {
            item {
                AeroInfoNoticeCard(text = snapshot.statusMessage)
            }
        } else {
            itemsIndexed(
                items = snapshot.nearbyNetworks,
                key = { idx, ap -> "${idx}_${ap.bssid}_${ap.frequencyMhz}" }
            ) { _, ap ->
                WifiScanApCard(ap = ap)
            }
        }
    }
}

@Composable
private fun WifiPermissionAndControlCard(
    snapshot: WifiAnalyzerSnapshot,
    rationale: String,
    scanNotice: String?,
    scanNoticeIsError: Boolean,
    openSettingsInstead: Boolean = false,
    onRequestPermissions: () -> Unit,
    onScanClick: () -> Unit,
    onRefreshClick: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    AeroCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!snapshot.wifiEnabled) {
                AeroInfoNoticeCard(
                    text = "Wi-Fi is turned off. Enable Wi-Fi in system settings to measure signal strength and scan nearby networks.",
                    isError = true
                )
            } else if (snapshot.hasPermission && !snapshot.locationServicesEnabled) {
                AeroInfoNoticeCard(
                    text = "System Location services appear off. Android may hide SSID/BSSID and return empty nearby scan results until Location is turned on.",
                    isError = false
                )
            }

            if (!snapshot.hasPermission || !snapshot.hasFineLocationPermission) {
                Text(
                    text = "ANDROID WI-FI PERMISSIONS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        letterSpacing = 1.sp
                    ),
                    color = palette.accent
                )
                Text(
                    text = rationale,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                AeroPrimaryButton(
                    onClick = onRequestPermissions,
                    useAccent = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wifi_grant_permission_button")
                ) {
                    Text(
                        when {
                            openSettingsInstead -> "Open Wi-Fi Settings"
                            snapshot.hasPermission -> "Grant Location for SSID"
                            else -> "Grant Wi-Fi & Location Access"
                        }
                    )
                }
            }

            if (snapshot.hasPermission) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AeroPrimaryButton(
                        onClick = onScanClick,
                        enabled = snapshot.wifiEnabled,
                        useAccent = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wifi_scan_button")
                    ) {
                        Text("Scan Nearby")
                    }
                    AeroSecondaryButton(
                        onClick = onRefreshClick,
                        modifier = Modifier.testTag("wifi_refresh_button")
                    ) {
                        Text("Refresh")
                    }
                }
            }

            scanNotice?.let {
                AeroInfoNoticeCard(text = it, isError = scanNoticeIsError)
            }

            Text(
                text = "Note: Android 9+ limits foreground Wi-Fi scans to 4 calls per 2 minutes and requires Location permission for full SSID/BSSID visibility.",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun WifiScanApCard(ap: WifiScanAp) {
    val palette = AeroThemeTokens.palette
    AeroCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ap.ssid,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${ap.bssid} · ${ap.capabilities}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                        text = "${ap.rssiDbm} dBm",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.accent
                    )
                }
            }

            LinearProgressIndicator(
                progress = { ap.normalizedLevel },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = palette.accent,
                trackColor = palette.divider
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${ap.bandLabel} · Ch ${ap.channel ?: "—"} (${ap.frequencyMhz} MHz)",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                    color = palette.textSecondary
                )
                Text(
                    text = ap.qualityLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                    color = palette.textPrimary
                )
            }
        }
    }
}
