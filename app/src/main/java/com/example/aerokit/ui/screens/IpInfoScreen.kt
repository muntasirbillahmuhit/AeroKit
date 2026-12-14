package com.example.aerokit.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aerokit.data.DeviceNetworkSnapshot
import com.example.aerokit.data.IpInfoRepository
import com.example.aerokit.data.IpLookupDetails
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun IpInfoScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    var ipQuery by rememberSaveable { mutableStateOf("") }
    var activeTargetIp by rememberSaveable { mutableStateOf<String?>(null) }
    var ipDetails by remember { mutableStateOf<IpLookupDetails?>(null) }
    var deviceSnapshot by remember { mutableStateOf<DeviceNetworkSnapshot?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var copiedIp by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    val quickTargets = remember { listOf("My IP" to "", "8.8.8.8" to "8.8.8.8", "1.1.1.1" to "1.1.1.1") }

    LaunchedEffect(copiedIp) {
        if (copiedIp) {
            delay(1500L)
            copiedIp = false
        }
    }

    fun refreshAll(targetOverride: String? = activeTargetIp) {
        deviceSnapshot = IpInfoRepository.readDeviceNetworkSnapshot(context)
        val normalized = targetOverride?.trim()?.takeIf { it.isNotEmpty() }
        activeTargetIp = normalized
        activeJob?.cancel()
        isLoading = true
        errorMsg = null
        activeJob = scope.launch {
            val result = IpInfoRepository.lookupIpDetails(normalized)
            isLoading = false
            result
                .onSuccess { details ->
                    ipDetails = details
                    errorMsg = null
                }
                .onFailure { err ->
                    errorMsg = err.message ?: "Unable to resolve IP details"
                }
        }
    }

    LaunchedEffect(Unit) {
        refreshAll(null)
    }

    DisposableEffect(Unit) {
        onDispose { activeJob?.cancel() }
    }

    fun shareIpReport(details: IpLookupDetails) {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "IP Information: ${details.ip}")
                putExtra(Intent.EXTRA_TEXT, details.toShareSummary())
            }
            context.startActivity(Intent.createChooser(intent, "Share IP Information"))
        } catch (_: Exception) {}
    }

    fun openCoordinatesInMap(lat: Double, lon: Double, label: String) {
        try {
            val geoUri = Uri.parse("geo:$lat,$lon?q=$lat,$lon(${Uri.encode(label)})")
            context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
        } catch (_: Exception) {}
    }

    ToolScreenScaffold(
        title = "IP Information",
        subtitle = "Public IP, geolocation, ISP & device network",
        tool = AeroTool.NETWORK_TOOLS,
        onBackClick = onBackClick
    ) {
        // IP Lookup Bar & Quick Presets
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                elevated = true,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = ipQuery,
                        onValueChange = {
                            ipQuery = it
                            if (errorMsg != null) errorMsg = null
                        },
                        label = { Text("Look up any IPv4 or IPv6 address") },
                        placeholder = { Text("Blank for your IP, or e.g. 8.8.8.8") },
                        singleLine = true,
                        trailingIcon = {
                            if (ipQuery.isNotEmpty()) {
                                AeroActionIcon(
                                    vector = AeroVectors.Close,
                                    contentDescription = "Clear IP input",
                                    onClick = { ipQuery = "" }
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                refreshAll(ipQuery)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ip_lookup_input"),
                        shape = RoundedCornerShape(16.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                keyboardController?.hide()
                                refreshAll(ipQuery)
                            },
                            enabled = !isLoading,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ip_lookup_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(if (ipQuery.isBlank()) "Check My IP" else "Lookup IP")
                        }
                        FilledTonalButton(
                            onClick = {
                                keyboardController?.hide()
                                ipQuery = ""
                                refreshAll(null)
                            },
                            enabled = !isLoading,
                            modifier = Modifier.testTag("ip_my_ip_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("My IP")
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickTargets.size) { idx ->
                            val (label, target) = quickTargets[idx]
                            val isSelected = (target.isEmpty() && activeTargetIp == null) ||
                                (target.isNotEmpty() && activeTargetIp == target)
                            LiquidGlassChip(
                                label = label,
                                selected = isSelected,
                                onClick = {
                                    keyboardController?.hide()
                                    ipQuery = target
                                    refreshAll(target)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Public IP Hero Card
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                elevated = true,
                tintColor = MaterialTheme.colorScheme.primary,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (activeTargetIp == null) "MY PUBLIC IP" else "IP LOOKUP RESULT",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        ipDetails?.let { details ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "${details.ipVersion} · ${details.providerName}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (isLoading && ipDetails == null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text(
                                text = "Resolving public IP & geolocation...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (errorMsg != null && ipDetails == null) {
                        Text(
                            text = errorMsg.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        OutlinedButton(
                            onClick = { refreshAll(activeTargetIp) },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Retry")
                        }
                    } else {
                        ipDetails?.let { details ->
                            Text(
                                text = details.ip,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("ip_info_address")
                            )

                            val locationSummary = buildString {
                                details.flagEmoji?.takeIf { it.isNotBlank() }?.let {
                                    append(it)
                                    append(' ')
                                }
                                append(details.formattedLocation())
                            }
                            if (locationSummary != "Unavailable") {
                                Text(
                                    text = locationSummary,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (isLoading) {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }

                            errorMsg?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(details.ip))
                                        copiedIp = true
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(if (copiedIp) "Copied" else "Copy IP")
                                }
                                OutlinedButton(
                                    onClick = { shareIpReport(details) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ip_share_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Share")
                                }
                                if (details.latitude != null && details.longitude != null) {
                                    OutlinedButton(
                                        onClick = {
                                            openCoordinatesInMap(details.latitude, details.longitude, details.ip)
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Map")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Geolocation & Timezone Card
        ipDetails?.let { details ->
            val geoRows = buildList {
                details.city?.takeIf { it.isNotBlank() }?.let { add("City" to it) }
                details.region?.takeIf { it.isNotBlank() }?.let { add("Region" to it) }
                val countryText = listOfNotNull(
                    details.flagEmoji?.takeIf { it.isNotBlank() },
                    details.country?.takeIf { it.isNotBlank() } ?: details.countryCode?.takeIf { it.isNotBlank() }
                ).joinToString(" ")
                if (countryText.isNotBlank()) add("Country" to countryText)
                details.continent?.takeIf { it.isNotBlank() }?.let { add("Continent" to it) }
                details.postal?.takeIf { it.isNotBlank() }?.let { add("Postal Code" to it) }
                details.formattedCoordinates()?.let { add("Coordinates" to it) }
                details.formattedTimezone()?.let { add("Timezone" to it) }
                details.currencyCode?.takeIf { it.isNotBlank() }?.let { add("Currency" to it) }
            }

            if (geoRows.isNotEmpty()) {
                item {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "GEOLOCATION & TIMEZONE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            geoRows.forEach { (key, value) ->
                                IpDetailRow(label = key, value = value)
                            }
                        }
                    }
                }
            }

            val ispRows = buildList {
                details.isp?.takeIf { it.isNotBlank() }?.let { add("ISP" to it) }
                details.organization?.takeIf { it.isNotBlank() }?.let { add("Organization" to it) }
                details.asn?.takeIf { it.isNotBlank() }?.let { add("ASN" to it) }
                details.domain?.takeIf { it.isNotBlank() }?.let { add("Domain" to it) }
                details.hostname?.takeIf { it.isNotBlank() }?.let { add("Hostname" to it) }
            }

            if (ispRows.isNotEmpty()) {
                item {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "ISP & ROUTING",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            ispRows.forEach { (key, value) ->
                                IpDetailRow(label = key, value = value)
                            }
                        }
                    }
                }
            }
        }

        // Local Device Network Telemetry Card
        deviceSnapshot?.let { net ->
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    elevated = true,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "THIS DEVICE NETWORK",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        IpDetailRow("Transport", net.transport)
                        IpDetailRow("Internet Validated", if (net.isInternetValidated) "Yes" else "No")
                        IpDetailRow("Metered Connection", if (net.isMetered) "Yes" else "No")
                        IpDetailRow("Link Bandwidth", net.linkDownstreamMbps?.let { "$it Mbps" } ?: "Unknown")
                        IpDetailRow("Local IPv4", net.localIpv4, monospace = true)
                        net.localIpv6?.let { IpDetailRow("Local IPv6", it, monospace = true) }
                        net.dnsServers?.let { IpDetailRow("DNS Servers", it, monospace = true) }

                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = { refreshAll(activeTargetIp) },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ip_refresh_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Refresh Network Details")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IpDetailRow(
    label: String,
    value: String,
    monospace: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
