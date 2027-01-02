package com.example.ui.tools

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToolRegistry
import com.example.data.logic.MacOuiLookupLogic
import com.example.data.logic.SubnetCalculatorLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme

@Composable
fun SubnetCalculatorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("subnet_calculator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val c = AeroTheme.colors

    var input by remember { mutableStateOf("192.168.1.0/24") }
    val outcome = remember(input) { SubnetCalculatorLogic.calculate(input) }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        AeroCard {
            AeroTextField(
                value = input,
                onValueChange = { input = it },
                label = "IPv4 Address / CIDR",
                placeholder = "192.168.1.0/24",
                mono = true,
                modifier = Modifier.testTag("subnet_cidr_input"),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("10.0.0.0/8", "172.16.0.0/16", "192.168.1.0/24", "192.168.1.10/30").forEach { sample ->
                    AeroChip(
                        label = "/${sample.substringAfter('/')}",
                        selected = input.trim() == sample,
                        onClick = { input = sample },
                    )
                }
            }
        }

        outcome.onFailure { err ->
            AeroCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = "Invalid CIDR", tint = c.accent, modifier = Modifier.size(18.dp))
                    Text(err.message ?: "Invalid CIDR input.", color = c.muted, fontFamily = AeroSans, fontSize = 13.sp)
                }
            }
        }.onSuccess { res ->
            AeroCard {
                AeroSectionHeader(
                    title = "Subnet Breakdown",
                    trailing = {
                        CopyButton(
                            text = buildString {
                                appendLine("CIDR: ${res.networkAddress}/${res.prefixLength}")
                                appendLine("Subnet Mask: ${res.subnetMask}")
                                appendLine("Wildcard Mask: ${res.wildcardMask}")
                                appendLine("Broadcast: ${res.broadcastAddress}")
                                appendLine("Usable Range: ${res.firstUsableHost} - ${res.lastUsableHost}")
                                appendLine("Usable Hosts: ${res.usableHosts}")
                            }.trim(),
                            label = "Copy",
                            onCopy = { vm.copyText(it, "Subnet details copied") },
                        )
                    },
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Network", res.networkAddress, modifier = Modifier.weight(1f))
                    ImageMetricTile("Broadcast", res.broadcastAddress, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Subnet Mask", res.subnetMask, modifier = Modifier.weight(1f))
                    ImageMetricTile("Wildcard", res.wildcardMask, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("First Host", res.firstUsableHost, modifier = Modifier.weight(1f))
                    ImageMetricTile("Last Host", res.lastUsableHost, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Total IPs", res.totalAddresses.toString(), modifier = Modifier.weight(1f))
                    ImageMetricTile("Usable Hosts", res.usableHosts.toString(), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                ImageMetricTile(
                    "Classification",
                    "${res.ipClass} · " + when {
                        res.isPrivate -> "Private (RFC 1918)"
                        res.isLoopback -> "Loopback"
                        else -> "Public / Other"
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                res.note?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = c.muted, fontFamily = AeroSans, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun MacAddressLookupTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("mac_address_lookup")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val c = AeroTheme.colors

    var input by remember { mutableStateOf("") }
    val result = remember(input) { if (input.isBlank()) null else MacOuiLookupLogic.lookup(input) }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        ToolInfoBanner(
            text = "Android privacy note: Modern Android randomizes Wi-Fi MAC addresses and blocks apps from reading hardware MAC addresses. This tool validates and looks up prefixes you enter against a built-in offline OUI table.",
            icon = Icons.Outlined.Router,
        )

        AeroCard {
            AeroTextField(
                value = input,
                onValueChange = { input = it },
                label = "MAC Address",
                placeholder = "00:1A:11:22:33:44",
                mono = true,
                modifier = Modifier.testTag("mac_input"),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("00:1A:11:00:00:01", "B8:27:EB:12:34:56", "02:AA:BB:CC:DD:EE").forEach { ex ->
                    AeroChip(label = ex.take(8), selected = input == ex, onClick = { input = ex })
                }
            }
        }

        result?.onFailure { err ->
            AeroCard {
                Text(err.message ?: "Invalid MAC address", color = c.accent, fontFamily = AeroSans, fontSize = 13.sp)
            }
        }?.onSuccess { info ->
            AeroCard {
                AeroSectionHeader(
                    title = "Lookup Result",
                    trailing = {
                        CopyButton(text = info.normalizedMac, label = "Copy MAC", onCopy = { vm.copyText(it, "MAC copied") })
                    },
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Normalized", info.normalizedMac, modifier = Modifier.weight(1.4f))
                    ImageMetricTile("OUI Prefix", info.ouiPrefix, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                ImageMetricTile(
                    label = "Vendor",
                    value = info.vendor ?: "Not in offline dataset",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Bit 1 (Local/Random)", if (info.isLocallyAdministered) "Yes" else "No (Global)", modifier = Modifier.weight(1f))
                    ImageMetricTile("Bit 0 (Multicast)", if (info.isMulticast) "Multicast" else "Unicast", modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Text(info.note, color = c.muted, fontFamily = AeroSans, fontSize = 12.5.sp)
            }
        }
    }
}
