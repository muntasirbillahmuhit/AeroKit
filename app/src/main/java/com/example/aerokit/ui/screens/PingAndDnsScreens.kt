package com.example.aerokit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aerokit.R
import com.example.aerokit.data.DnsLookupResult
import com.example.aerokit.data.PingSample
import com.example.aerokit.data.PingTestResult
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import java.util.Locale

@Composable
fun PingTestScreen(
    onBackClick: () -> Unit,
    vm: PingTestViewModel = viewModel()
) {
    val palette = AeroThemeTokens.palette
    val keyboardController = LocalSoftwareKeyboardController.current

    val hostInput by vm.hostInput.collectAsStateWithLifecycle()
    val packetCount by vm.packetCount.collectAsStateWithLifecycle()
    val timeoutMs by vm.timeoutMs.collectAsStateWithLifecycle()
    val result by vm.result.collectAsStateWithLifecycle()
    val isRunning by vm.isRunning.collectAsStateWithLifecycle()

    val presets = remember { listOf("1.1.1.1", "8.8.8.8", "google.com", "cloudflare.com") }
    val counts = remember { listOf(4, 6, 10) }
    val timeouts = remember { listOf(1000, 2000, 4000) }

    ToolScreenScaffold(
        title = "Ping Test",
        subtitle = "LATENCY · PACKET LOSS · JITTER",
        tool = AeroTool.PING_TEST,
        onBackClick = onBackClick,
        toolId = "ping_test"
    ) {
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = hostInput,
                        onValueChange = { vm.setHostInput(it) },
                        label = { Text("Hostname or IP address") },
                        placeholder = { Text("e.g. 1.1.1.1 or google.com") },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = AeroMonoFontFamily),
                        singleLine = true,
                        trailingIcon = {
                            if (hostInput.isNotEmpty() && !isRunning) {
                                AeroActionIcon(
                                    vector = AeroVectors.Close,
                                    contentDescription = "Clear target host",
                                    tint = palette.textSecondary,
                                    onClick = { vm.setHostInput("") }
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                keyboardController?.hide()
                                vm.startPing()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ping_host_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presets) { host ->
                            AeroChip(
                                label = host,
                                selected = hostInput.trim().equals(host, ignoreCase = true),
                                onClick = {
                                    keyboardController?.hide()
                                    vm.selectPresetHost(host)
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PACKETS",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.textSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            counts.forEach { count ->
                                AeroChip(
                                    label = "$count",
                                    selected = packetCount == count,
                                    onClick = { if (!isRunning) vm.setPacketCount(count) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TIMEOUT",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.textSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            timeouts.forEach { ms ->
                                AeroChip(
                                    label = "${ms / 1000}s",
                                    selected = timeoutMs == ms,
                                    onClick = { if (!isRunning) vm.setTimeoutMs(ms) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AeroPrimaryButton(
                            onClick = {
                                keyboardController?.hide()
                                vm.startPing()
                            },
                            enabled = !isRunning,
                            useAccent = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ping_start_button")
                        ) {
                            Text(if (isRunning) "Pinging..." else "Start Ping")
                        }
                        if (isRunning) {
                            AeroSecondaryButton(
                                onClick = { vm.stopPing() },
                                modifier = Modifier.testTag("ping_stop_button")
                            ) {
                                Text("Stop")
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.network_ping_icmp_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }

        result?.let { res ->
            item {
                PingSummaryCard(result = res)
            }

            if (res.samples.isNotEmpty()) {
                item {
                    AeroCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ping_samples_card"),
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "PROBE SAMPLES (${res.samples.size}/$packetCount)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.accent
                            )
                            res.samples.forEachIndexed { idx, sample ->
                                PingSampleRow(sample = sample)
                                if (idx < res.samples.lastIndex) AeroDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PingSummaryCard(result: PingTestResult) {
    val palette = AeroThemeTokens.palette
    AeroCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ping_summary_card"),
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.host.ifBlank { "PING RESULT" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${result.resolvedIp ?: "Unresolved"} · ${result.methodSummary}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.textSecondary
                    )
                }
                if (result.isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = palette.accent
                    )
                }
            }

            if (result.isRunning) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = palette.accent,
                    trackColor = palette.divider
                )
            }

            result.errorMessage?.let { err ->
                AeroInfoNoticeCard(text = err, isError = result.received == 0)
            } ?: run {
                if (!result.isRunning && result.transmitted > 0 && result.received == 0) {
                    AeroInfoNoticeCard(
                        text = "All ${result.transmitted} probes timed out or were blocked (ICMP & TCP ports 443/80 unreachable).",
                        isError = true
                    )
                } else if (!result.isRunning && result.packetLossPercent > 0.0) {
                    AeroInfoNoticeCard(
                        text = String.format(
                            Locale.US,
                            "Warning: %.0f%% packet loss (%d of %d probes received).",
                            result.packetLossPercent,
                            result.received,
                            result.transmitted
                        ),
                        isError = false
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AeroStatBox(
                    label = "Avg RTT",
                    value = result.avgMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—",
                    highlightAccent = result.avgMs != null,
                    modifier = Modifier.weight(1f)
                )
                AeroStatBox(
                    label = "Loss",
                    value = String.format(Locale.US, "%.0f%%", result.packetLossPercent),
                    modifier = Modifier.weight(1f)
                )
                AeroStatBox(
                    label = "Jitter",
                    value = result.jitterMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AeroStatBox(
                    label = "Min",
                    value = result.minMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—",
                    modifier = Modifier.weight(1f)
                )
                AeroStatBox(
                    label = "Max",
                    value = result.maxMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—",
                    modifier = Modifier.weight(1f)
                )
                AeroStatBox(
                    label = "Recv / Sent",
                    value = "${result.received}/${result.transmitted}",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PingSampleRow(sample: PingSample) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "#${sample.sequence} · ${sample.targetIp ?: "—"}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.textPrimary
            )
            Text(
                text = if (sample.success) sample.method.label else (sample.errorReason ?: sample.method.label),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                color = if (sample.success) palette.textSecondary else palette.accent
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
                text = sample.rttMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "TIMEOUT",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (sample.success) palette.textPrimary else palette.accent
            )
        }
    }
}

@Composable
fun DnsLookupScreen(
    onBackClick: () -> Unit,
    vm: DnsLookupViewModel = viewModel()
) {
    val palette = AeroThemeTokens.palette
    val clipboard = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val domainInput by vm.domainInput.collectAsStateWithLifecycle()
    val result by vm.result.collectAsStateWithLifecycle()
    val isLoading by vm.isLoading.collectAsStateWithLifecycle()

    val presets = remember { listOf("cloudflare.com", "google.com", "github.com", "wikipedia.org") }

    ToolScreenScaffold(
        title = "DNS Lookup",
        subtitle = "A (IPV4) · AAAA (IPV6) RESOLUTION",
        tool = AeroTool.DNS_LOOKUP,
        onBackClick = onBackClick,
        toolId = "dns_lookup"
    ) {
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = domainInput,
                        onValueChange = { vm.setDomainInput(it) },
                        label = { Text("Domain name") },
                        placeholder = { Text("e.g. cloudflare.com") },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = AeroMonoFontFamily),
                        singleLine = true,
                        trailingIcon = {
                            if (domainInput.isNotEmpty() && !isLoading) {
                                AeroActionIcon(
                                    vector = AeroVectors.Close,
                                    contentDescription = "Clear domain input",
                                    tint = palette.textSecondary,
                                    onClick = { vm.setDomainInput("") }
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboardController?.hide()
                                vm.runLookup()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dns_domain_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presets) { domain ->
                            AeroChip(
                                label = domain,
                                selected = domainInput.trim().equals(domain, ignoreCase = true),
                                onClick = {
                                    keyboardController?.hide()
                                    vm.selectPresetDomain(domain)
                                }
                            )
                        }
                    }

                    AeroPrimaryButton(
                        onClick = {
                            keyboardController?.hide()
                            vm.runLookup()
                        },
                        enabled = !isLoading,
                        useAccent = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dns_lookup_button")
                    ) {
                        Text(if (isLoading) "Resolving..." else "Resolve DNS Records")
                    }
                }
            }
        }

        if (isLoading && result == null) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = palette.accent
                        )
                        Text(
                            text = "Querying system DNS resolver...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }

        result?.let { res ->
            item {
                DnsResultCard(
                    result = res,
                    isLoading = isLoading,
                    onCopyAddress = { addr -> clipboard.setText(AnnotatedString(addr)) }
                )
            }
        }
    }
}

@Composable
private fun DnsResultCard(
    result: DnsLookupResult,
    isLoading: Boolean,
    onCopyAddress: (String) -> Unit
) {
    val palette = AeroThemeTokens.palette
    AeroCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dns_result_card"),
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.domain,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.textPrimary
                    )
                    result.canonicalHostName?.let { cname ->
                        Text(
                            text = "Canonical: $cname",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.textSecondary
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceSecondary)
                        .border(1.dp, palette.divider, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${result.durationMs} ms",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.accent
                    )
                }
            }

            if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = palette.accent,
                    trackColor = palette.divider
                )
            }

            result.errorMessage?.let { err ->
                AeroInfoNoticeCard(text = err, isError = true)
            } ?: run {
                Text(
                    text = "A RECORDS (IPv4 · ${result.ipv4Addresses.size})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        letterSpacing = 1.sp
                    ),
                    color = palette.accent
                )
                if (result.ipv4Addresses.isEmpty()) {
                    Text(
                        text = "No IPv4 records returned.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                } else {
                    result.ipv4Addresses.forEachIndexed { idx, addr ->
                        DnsAddressRow(address = addr, onCopy = { onCopyAddress(addr) })
                        if (idx < result.ipv4Addresses.lastIndex) AeroDivider()
                    }
                }

                AeroDivider()

                Text(
                    text = "AAAA RECORDS (IPv6 · ${result.ipv6Addresses.size})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        letterSpacing = 1.sp
                    ),
                    color = palette.accent
                )
                if (result.ipv6Addresses.isEmpty()) {
                    Text(
                        text = "No IPv6 records returned on current network.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                } else {
                    result.ipv6Addresses.forEachIndexed { idx, addr ->
                        DnsAddressRow(address = addr, onCopy = { onCopyAddress(addr) })
                        if (idx < result.ipv6Addresses.lastIndex) AeroDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun DnsAddressRow(
    address: String,
    onCopy: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = address,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = AeroMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        AeroActionIcon(
            vector = AeroVectors.ContentCopy,
            contentDescription = "Copy DNS address $address",
            tint = palette.textSecondary,
            onClick = onCopy
        )
    }
}
