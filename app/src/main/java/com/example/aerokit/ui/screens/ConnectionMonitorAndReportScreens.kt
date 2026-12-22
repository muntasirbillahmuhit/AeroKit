package com.example.aerokit.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.R
import com.example.aerokit.data.ConnectionEvent
import com.example.aerokit.data.ConnectionMonitorRepository
import com.example.aerokit.data.IpInfoRepository
import com.example.aerokit.data.NetworkDiagnosticsRepository
import com.example.aerokit.data.NetworkDiagnosticsSessionStore
import com.example.aerokit.data.NetworkReportBuilder
import com.example.aerokit.data.NetworkReportConsent
import com.example.aerokit.data.SpeedTestHistoryRepository
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

@Composable
fun ConnectionMonitorScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = AeroThemeTokens.palette

    val events by ConnectionMonitorRepository.eventsFlow.collectAsStateWithLifecycle()
    val isMonitoring by ConnectionMonitorRepository.isMonitoringFlow.collectAsStateWithLifecycle()
    val liveSnapshot by ConnectionMonitorRepository.currentSnapshotFlow.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> ConnectionMonitorRepository.acquireObserver(context)
                Lifecycle.Event.ON_STOP -> ConnectionMonitorRepository.releaseObserver()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            ConnectionMonitorRepository.releaseObserver()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    ToolScreenScaffold(
        title = "Connection Monitor",
        subtitle = "REAL-TIME TRANSITIONS · SESSION LOG",
        tool = AeroTool.CONNECTION_MONITOR,
        onBackClick = onBackClick,
        toolId = "connection_monitor"
    ) {
        item {
            AeroCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("connection_monitor_status_card"),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                    .background(
                                        if (liveSnapshot?.isConnected == true) palette.accent
                                        else palette.textSecondary
                                    )
                            )
                            Text(
                                text = if (isMonitoring) "LISTENING (FOREGROUND)" else "STANDBY",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = if (isMonitoring) palette.accent else palette.textSecondary
                            )
                        }
                        Text(
                            text = liveSnapshot?.transportLabel ?: "Checking...",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.textPrimary
                        )
                    }

                    Text(
                        text = liveSnapshot?.connectionStatus ?: "Waiting for network callback...",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = AeroDotMatrixFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.textPrimary
                    )

                    Text(
                        text = stringResource(R.string.network_monitor_foreground_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }

        item {
            AeroSectionHeader(
                title = "Transition History",
                count = "${events.size}",
                showAccentDot = events.isNotEmpty(),
                trailing = {
                    if (events.isNotEmpty()) {
                        TextButton(
                            onClick = { ConnectionMonitorRepository.clearHistory(context) },
                            colors = ButtonDefaults.textButtonColors(contentColor = palette.accent),
                            modifier = Modifier.testTag("connection_monitor_clear_button")
                        ) {
                            Text("Clear All")
                        }
                    }
                }
            )
        }

        if (events.isEmpty()) {
            item {
                AeroEmptyState(
                    icon = AeroVectors.ConnectionMonitor,
                    title = "No transitions recorded",
                    message = "Connectivity changes such as Wi-Fi, Mobile Data, or Offline transitions appear here while the monitor is active."
                )
            }
        } else {
            items(events, key = { it.id }) { event ->
                ConnectionEventCard(event = event)
            }
        }
    }
}

@Composable
private fun ConnectionEventCard(event: ConnectionEvent) {
    val palette = AeroThemeTokens.palette
    AeroCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (event.isOnline) palette.accent else palette.textSecondary)
                )
                Column {
                    Text(
                        text = event.statusTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = event.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
            Text(
                text = ConnectionMonitorRepository.formatTimestamp(event.timestampMillis),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                color = palette.textSecondary
            )
        }
    }
}

@Composable
fun NetworkReportScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var includePublicIp by rememberSaveable { mutableStateOf(false) }
    var includeLocalAddresses by rememberSaveable { mutableStateOf(false) }
    var includeWifiIdentifiers by rememberSaveable { mutableStateOf(false) }
    var includeMobileOperator by rememberSaveable { mutableStateOf(false) }
    var asJson by rememberSaveable { mutableStateOf(false) }
    var copiedFeedback by remember { mutableStateOf(false) }
    var fileFeedback by remember { mutableStateOf<String?>(null) }
    var fileFeedbackIsError by remember { mutableStateOf(false) }
    var isRefreshingTelemetry by remember { mutableStateOf(false) }

    LaunchedEffect(context) {
        SpeedTestHistoryRepository.ensureLoaded(context)
        ConnectionMonitorRepository.ensureLoaded(context)
        NetworkDiagnosticsRepository.readDashboardSnapshot(context)
        NetworkDiagnosticsRepository.readWifiAnalyzerSnapshot(context)
    }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1500L)
            copiedFeedback = false
        }
    }

    val dashboard by NetworkDiagnosticsSessionStore.latestDashboard.collectAsStateWithLifecycle()
    val publicIp by NetworkDiagnosticsSessionStore.latestPublicIpDetails.collectAsStateWithLifecycle()
    val dualStackIp by NetworkDiagnosticsSessionStore.latestDualStackIp.collectAsStateWithLifecycle()
    val wifi by NetworkDiagnosticsSessionStore.latestWifiSnapshot.collectAsStateWithLifecycle()
    val ping by NetworkDiagnosticsSessionStore.latestPingResult.collectAsStateWithLifecycle()
    val dns by NetworkDiagnosticsSessionStore.latestDnsResult.collectAsStateWithLifecycle()
    val speedTests by SpeedTestHistoryRepository.recordsFlow.collectAsStateWithLifecycle()
    val monitorEvents by ConnectionMonitorRepository.eventsFlow.collectAsStateWithLifecycle()

    val consent = remember(
        includePublicIp,
        includeLocalAddresses,
        includeWifiIdentifiers,
        includeMobileOperator
    ) {
        NetworkReportConsent(
            includePublicIp = includePublicIp,
            includeLocalAddresses = includeLocalAddresses,
            includeWifiIdentifiers = includeWifiIdentifiers,
            includeMobileOperator = includeMobileOperator
        )
    }

    val reportText = remember(
        dashboard,
        publicIp,
        dualStackIp,
        wifi,
        speedTests,
        ping,
        dns,
        monitorEvents,
        consent,
        asJson
    ) {
        if (asJson) {
            NetworkReportBuilder.buildJsonReport(
                dashboard = dashboard,
                publicIp = publicIp,
                dualStackIp = dualStackIp,
                wifi = wifi,
                latestSpeedTest = speedTests.firstOrNull(),
                latestPing = ping,
                latestDns = dns,
                monitorEvents = monitorEvents,
                consent = consent
            )
        } else {
            NetworkReportBuilder.buildPlainTextReport(
                dashboard = dashboard,
                publicIp = publicIp,
                dualStackIp = dualStackIp,
                wifi = wifi,
                latestSpeedTest = speedTests.firstOrNull(),
                latestPing = ping,
                latestDns = dns,
                monitorEvents = monitorEvents,
                consent = consent
            )
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(if (asJson) "application/json" else "text/plain")
    ) { uri ->
        if (uri != null) {
            val contentSnapshot = reportText
            val appContext = context.applicationContext
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val stream = appContext.contentResolver.openOutputStream(uri)
                            ?: error("Unable to open destination file stream")
                        stream.use { out ->
                            out.write(contentSnapshot.toByteArray(StandardCharsets.UTF_8))
                            out.flush()
                        }
                    }
                }
                if (res.isSuccess) {
                    fileFeedback = "Report exported successfully."
                    fileFeedbackIsError = false
                } else {
                    fileFeedback = "Export failed: ${res.exceptionOrNull()?.message ?: "Unable to write file."}"
                    fileFeedbackIsError = true
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "Network Report",
        subtitle = "EXPORTABLE DIAGNOSTICS · PRIVACY CONTROLS",
        tool = AeroTool.NETWORK_REPORT,
        onBackClick = onBackClick,
        toolId = "network_report"
    ) {
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PRIVACY & CONSENT CONTROLS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            letterSpacing = 1.sp
                        ),
                        color = palette.accent
                    )
                    Text(
                        text = "Sensitive identifiers are excluded by default. Enable only what you consent to include before sharing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    ConsentToggleRow(
                        label = "Include Public IP & Geo",
                        checked = includePublicIp,
                        testTag = "report_toggle_public_ip",
                        onCheckedChange = { includePublicIp = it }
                    )
                    ConsentToggleRow(
                        label = "Include Local IP & DNS",
                        checked = includeLocalAddresses,
                        testTag = "report_toggle_local_ip",
                        onCheckedChange = { includeLocalAddresses = it }
                    )
                    ConsentToggleRow(
                        label = "Include Wi-Fi SSID & BSSID",
                        checked = includeWifiIdentifiers,
                        testTag = "report_toggle_wifi_id",
                        onCheckedChange = { includeWifiIdentifiers = it }
                    )
                    ConsentToggleRow(
                        label = "Include Mobile Carrier Name",
                        checked = includeMobileOperator,
                        testTag = "report_toggle_carrier",
                        onCheckedChange = { includeMobileOperator = it }
                    )
                }
            }
        }

        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AeroChip(
                            label = "Plain Text",
                            selected = !asJson,
                            onClick = { asJson = false }
                        )
                        AeroChip(
                            label = "JSON",
                            selected = asJson,
                            onClick = { asJson = true }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AeroPrimaryButton(
                            onClick = {
                                scope.launch {
                                    isRefreshingTelemetry = true
                                    NetworkDiagnosticsRepository.readDashboardSnapshot(context)
                                    NetworkDiagnosticsRepository.readWifiAnalyzerSnapshot(context)
                                    if (includePublicIp) {
                                        IpInfoRepository.lookupIpDetails(null)
                                        IpInfoRepository.fetchDualStackPublicIps()
                                    }
                                    isRefreshingTelemetry = false
                                }
                            },
                            enabled = !isRefreshingTelemetry,
                            useAccent = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("report_refresh_button")
                        ) {
                            Text(if (isRefreshingTelemetry) "Updating..." else "Refresh Snapshot")
                        }
                        AeroSecondaryButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(reportText))
                                copiedFeedback = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("report_copy_button")
                        ) {
                            Text(if (copiedFeedback) "Copied" else "Copy")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AeroPrimaryButton(
                            onClick = {
                                val opened = runCatching {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "AeroKit Network Diagnostic Report")
                                        putExtra(Intent.EXTRA_TEXT, reportText)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Network Report"))
                                }.isSuccess
                                if (!opened) {
                                    fileFeedback = "No compatible share app is available on this device."
                                    fileFeedbackIsError = true
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("report_share_button")
                        ) {
                            Text("Share Report")
                        }
                        AeroSecondaryButton(
                            onClick = {
                                val ext = if (asJson) "json" else "txt"
                                saveLauncher.launch("aerokit_network_report.$ext")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("report_save_button")
                        ) {
                            Text("Save File")
                        }
                    }

                    fileFeedback?.let { msg ->
                        AeroInfoNoticeCard(text = msg, isError = fileFeedbackIsError)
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
                        text = if (asJson) "JSON REPORT PREVIEW" else "REPORT PREVIEW",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            letterSpacing = 1.sp
                        ),
                        color = palette.accent
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = reportText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("network_report_preview")
                    )
                }
            }
        }
    }
}

@Composable
private fun ConsentToggleRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.surface,
                checkedTrackColor = palette.accent
            )
        )
    }
}
