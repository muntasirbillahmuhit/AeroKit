package com.example.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RootCheckerTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("root_checker")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var isScanning by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<RootCheckReport?>(null) }

    fun runScan() {
        if (isScanning) return
        isScanning = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { RootCheckerEngine.runChecks(ctx) }
            report = result
            isScanning = false
        }
    }

    StandardToolScreen(maxContentWidth = 600.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            bottomSpacing = 0.dp,
        )

        val currentReport = report
        when {
            isScanning -> {
                AeroCard(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(c.surface2),
                        ) {
                            CircularProgressIndicator(
                                color = c.accent,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        Text(
                            text = "Checking Device…",
                            color = c.ink,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Running safe read-only checks for known root indicators.",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            currentReport == null -> {
                AeroCard(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 30.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(c.accent.copy(alpha = 0.12f)),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = "Root security check",
                                tint = c.accent,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = "Root Status Check",
                            color = c.ink,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Tap below to check if your device is rooted.",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 13.5.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp,
                        )
                        Spacer(Modifier.height(22.dp))
                        AeroButton(
                            text = "Check Root Status",
                            icon = Icons.Outlined.Shield,
                            variant = AeroButtonVariant.ACCENT,
                            enabled = !isScanning,
                            onClick = { runScan() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("root_check_button"),
                        )
                    }
                }

                ToolInfoBanner(
                    text = "Some OEMs may restrict detection. Results may not be 100% accurate. This check does not request root access.",
                    icon = Icons.Outlined.Info,
                )
            }

            else -> {
                val statusColor = if (currentReport.isRooted) c.accent else c.ok
                val statusIcon = if (currentReport.isRooted) Icons.Outlined.GppMaybe else Icons.Outlined.VerifiedUser
                val statusTitle = if (currentReport.isRooted) "ROOT DETECTED" else "NOT ROOTED"
                val statusDesc = if (currentReport.isRooted) {
                    "Indicators of root access were detected on this device."
                } else {
                    "No root access detected on this device."
                }
                val summaryLine = buildString {
                    append("${currentReport.foundCount} found")
                    append(" · ${currentReport.notFoundCount} not found")
                    if (currentReport.inconclusiveCount > 0) {
                        append(" · ${currentReport.inconclusiveCount} inconclusive")
                    }
                }

                AeroCard(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 26.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(statusColor.copy(alpha = 0.14f)),
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = statusTitle,
                                tint = statusColor,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = statusTitle,
                            color = statusColor,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = statusDesc,
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 13.5.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        AeroMeterConditionBadge(
                            label = summaryLine,
                            dotColor = statusColor,
                        )
                    }
                }

                AeroCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                    AeroSectionHeader("Detection Methods", count = "${currentReport.checks.size}")
                    Spacer(Modifier.height(10.dp))
                    currentReport.checks.forEachIndexed { idx, item ->
                        RootCheckRow(item)
                        if (idx < currentReport.checks.lastIndex) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = c.divider,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                }

                AeroButton(
                    text = "Check Again",
                    icon = Icons.Outlined.Refresh,
                    variant = AeroButtonVariant.ACCENT,
                    enabled = !isScanning,
                    onClick = { runScan() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("root_check_again_button"),
                )

                ToolInfoBanner(
                    text = "Root detection is heuristic and read-only. Passing checks does not guarantee a device is unmodified, and no data leaves this device.",
                    icon = Icons.Outlined.PrivacyTip,
                )
            }
        }
    }
}

@Composable
private fun RootCheckRow(item: RootCheckItem) {
    val c = AeroTheme.colors
    val (statusIcon, statusColor) = when (item.status) {
        RootCheckStatus.FOUND -> Icons.Outlined.WarningAmber to c.accent
        RootCheckStatus.NOT_FOUND -> Icons.Outlined.CheckCircle to c.ok
        RootCheckStatus.INCONCLUSIVE -> Icons.AutoMirrored.Outlined.HelpOutline to c.muted
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = statusIcon,
            contentDescription = item.status.label,
            tint = statusColor,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                color = c.ink,
                fontFamily = AeroSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.detail,
                color = c.muted,
                fontFamily = AeroSans,
                fontSize = 11.5.sp,
                lineHeight = 15.5.sp,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(statusColor.copy(alpha = 0.12f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                text = item.status.label.uppercase(),
                color = statusColor,
                fontFamily = AeroMono,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 0.5.sp,
                maxLines = 1,
            )
        }
    }
}
