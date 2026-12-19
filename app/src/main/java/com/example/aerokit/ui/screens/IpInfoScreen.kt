package com.example.aerokit.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.data.DeviceNetworkSnapshot
import com.example.aerokit.data.DualStackPublicIpResult
import com.example.aerokit.data.IpInfoRepository
import com.example.aerokit.data.IpLookupDetails
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroSansFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun IpInfoScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val clipboard = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    var ipQuery by rememberSaveable { mutableStateOf("") }
    var activeTargetIp by rememberSaveable { mutableStateOf<String?>(null) }
    var dualStackIp by remember { mutableStateOf<DualStackPublicIpResult?>(null) }
    var isDualStackLoading by remember { mutableStateOf(false) }
    var ipDetails by remember { mutableStateOf<IpLookupDetails?>(null) }
    var deviceSnapshot by remember { mutableStateOf<DeviceNetworkSnapshot?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var copiedIp by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var dualStackJob by remember { mutableStateOf<Job?>(null) }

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
        dualStackJob?.cancel()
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
        if (normalized == null) {
            isDualStackLoading = true
            dualStackJob = scope.launch {
                dualStackIp = IpInfoRepository.fetchDualStackPublicIps()
                isDualStackLoading = false
            }
        } else {
            isDualStackLoading = false
        }
    }

    LaunchedEffect(Unit) {
        refreshAll(null)
    }

    DisposableEffect(Unit) {
        onDispose {
            activeJob?.cancel()
            dualStackJob?.cancel()
        }
    }

    fun shareIpReport(details: IpLookupDetails) {
        val opened = runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "IP Information: ${details.ip}")
                putExtra(Intent.EXTRA_TEXT, details.toShareSummary())
            }
            context.startActivity(Intent.createChooser(intent, "Share IP Information"))
        }.isSuccess
        if (!opened) {
            errorMsg = "No compatible share app is available on this device."
        }
    }

    fun openCoordinatesInMap(lat: Double, lon: Double, label: String) {
        val opened = runCatching {
            val geoUri = Uri.parse("geo:$lat,$lon?q=$lat,$lon(${Uri.encode(label)})")
            context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
        }.isSuccess
        if (!opened) {
            errorMsg = "No map application found to display coordinates."
        }
    }

    ToolScreenScaffold(
        title = "IP Information",
        subtitle = "PUBLIC IP · GEO · DEVICE NETWORK",
        tool = AeroTool.NETWORK_TOOLS,
        onBackClick = onBackClick,
        toolId = "ip_info"
    ) {
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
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
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = AeroMonoFontFamily),
                        singleLine = true,
                        trailingIcon = {
                            if (ipQuery.isNotEmpty()) {
                                AeroActionIcon(
                                    vector = AeroVectors.Close,
                                    contentDescription = "Clear IP input",
                                    tint = palette.textSecondary,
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
                        shape = RoundedCornerShape(12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AeroPrimaryButton(
                            onClick = {
                                keyboardController?.hide()
                                refreshAll(ipQuery)
                            },
                            enabled = !isLoading,
                            useAccent = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ip_lookup_button")
                        ) {
                            Text(if (ipQuery.isBlank()) "Check My IP" else "Lookup IP")
                        }
                        AeroSecondaryButton(
                            onClick = {
                                keyboardController?.hide()
                                ipQuery = ""
                                refreshAll(null)
                            },
                            enabled = !isLoading,
                            modifier = Modifier.testTag("ip_my_ip_button")
                        ) {
                            Text("My IP")
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickTargets.size) { idx ->
                            val (label, target) = quickTargets[idx]
                            val isSelected = (target.isEmpty() && activeTargetIp == null) ||
                                (target.isNotEmpty() && activeTargetIp == target)
                            AeroChip(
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

        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (activeTargetIp == null) "MY PUBLIC IP" else "IP LOOKUP RESULT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.accent
                        )
                        ipDetails?.let { details ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.surfaceSecondary)
                                    .border(1.dp, palette.divider, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${details.ipVersion} · ${details.providerName}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                    color = palette.textPrimary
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
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = palette.accent
                            )
                            Text(
                                text = "Resolving public IP & geolocation...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    } else if (errorMsg != null && ipDetails == null) {
                        AeroInfoNoticeCard(text = errorMsg.orEmpty(), isError = true)
                        AeroSecondaryButton(onClick = { refreshAll(activeTargetIp) }) {
                            Text("Retry")
                        }
                    } else {
                        ipDetails?.let { details ->
                            Text(
                                text = details.ip,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AeroMonoFontFamily
                                ),
                                color = palette.textPrimary,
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
                                    color = palette.textSecondary
                                )
                            }

                            if (isLoading) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = palette.accent,
                                    trackColor = palette.divider
                                )
                            }

                            errorMsg?.let { msg ->
                                AeroInfoNoticeCard(text = msg, isError = true)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AeroPrimaryButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(details.ip))
                                        copiedIp = true
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (copiedIp) "Copied" else "Copy IP")
                                }
                                AeroSecondaryButton(
                                    onClick = { shareIpReport(details) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ip_share_button")
                                ) {
                                    Text("Share")
                                }
                                if (details.latitude != null && details.longitude != null) {
                                    AeroSecondaryButton(
                                        onClick = {
                                            openCoordinatesInMap(details.latitude, details.longitude, details.ip)
                                        },
                                        modifier = Modifier.weight(1f)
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

        if (activeTargetIp == null && (dualStackIp != null || isDualStackLoading)) {
            item {
                AeroCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ip_dual_stack_card"),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "PUBLIC DUAL-STACK CHECK",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                letterSpacing = 1.sp
                            ),
                            color = palette.accent
                        )
                        IpDetailRow(
                            label = "Public IPv4",
                            value = dualStackIp?.ipv4 ?: if (isDualStackLoading) "Checking..." else (dualStackIp?.ipv4Status ?: "Unavailable"),
                            monospace = true
                        )
                        AeroDivider()
                        IpDetailRow(
                            label = "Public IPv6",
                            value = dualStackIp?.ipv6 ?: if (isDualStackLoading) "Checking..." else (dualStackIp?.ipv6Status ?: "Unavailable"),
                            monospace = true
                        )
                        val ds = dualStackIp
                        if (!isDualStackLoading && ds != null && ds.ipv4 == null && ds.ipv6 == null) {
                            AeroInfoNoticeCard(
                                text = "Could not reach dual-stack endpoints (api.ipify.org / api6.ipify.org). Check your internet connection.",
                                isError = true
                            )
                        }
                    }
                }
            }
        }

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
                    AeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "GEOLOCATION & TIMEZONE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.accent
                            )
                            geoRows.forEachIndexed { idx, (key, value) ->
                                IpDetailRow(label = key, value = value)
                                if (idx < geoRows.lastIndex) AeroDivider()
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
                    AeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "ISP & ROUTING",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.accent
                            )
                            ispRows.forEachIndexed { idx, (key, value) ->
                                IpDetailRow(label = key, value = value)
                                if (idx < ispRows.lastIndex) AeroDivider()
                            }
                        }
                    }
                }
            }
        }

        deviceSnapshot?.let { net ->
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "THIS DEVICE NETWORK",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                letterSpacing = 1.sp
                            ),
                            color = palette.accent
                        )
                        IpDetailRow("Transport", net.transport)
                        AeroDivider()
                        IpDetailRow("Internet Validated", if (net.isInternetValidated) "Yes" else "No")
                        AeroDivider()
                        IpDetailRow("Metered Connection", if (net.isMetered) "Yes" else "No")
                        AeroDivider()
                        IpDetailRow("Link Bandwidth", net.linkDownstreamMbps?.let { "$it Mbps" } ?: "Unknown")
                        AeroDivider()
                        IpDetailRow("Local IPv4", net.localIpv4, monospace = true)
                        net.localIpv6?.let {
                            AeroDivider()
                            IpDetailRow("Local IPv6", it, monospace = true)
                        }
                        net.dnsServers?.let {
                            AeroDivider()
                            IpDetailRow("DNS Servers", it, monospace = true)
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        AeroPrimaryButton(
                            onClick = { refreshAll(activeTargetIp) },
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ip_refresh_button")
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
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
