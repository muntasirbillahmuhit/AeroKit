package com.example.aerokit.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aerokit.device.DeviceSpecItem
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.viewmodel.DeviceInfoUiState
import com.example.aerokit.viewmodel.DeviceInfoViewModel
import kotlinx.coroutines.delay

@Composable
fun DeviceInfoScreen(
    onBackClick: () -> Unit,
    viewModel: DeviceInfoViewModel = viewModel()
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = AeroThemeTokens.palette

    var copiedAll by remember { mutableStateOf(false) }
    var lastCopiedId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.load(context)
    }

    LaunchedEffect(copiedAll) {
        if (copiedAll) {
            delay(1600L)
            copiedAll = false
        }
    }

    LaunchedEffect(lastCopiedId) {
        if (lastCopiedId != null) {
            delay(1400L)
            lastCopiedId = null
        }
    }

    ToolScreenScaffold(
        title = "Device Information",
        subtitle = "Device, Android system, hardware & display",
        tool = AeroTool.DEVICE_INFO,
        toolId = "device_info",
        onBackClick = onBackClick
    ) {
        when (val state = uiState) {
            is DeviceInfoUiState.Loading -> {
                item {
                    AeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(32.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = palette.accent)
                        }
                    }
                }
            }

            is DeviceInfoUiState.Error -> {
                item {
                    AeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        borderColor = palette.accent,
                        contentPadding = PaddingValues(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Device Information Unavailable",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.accent
                            )
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            AeroPrimaryButton(
                                onClick = { viewModel.load(context, forceRefresh = true) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            is DeviceInfoUiState.Ready -> {
                val snapshot = state.snapshot

                // Device Overview Card
                item {
                    AeroCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("device_overview_card"),
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                AeroToolIcon(
                                    tool = AeroTool.DEVICE_INFO,
                                    size = 50.dp,
                                    cornerRadius = 14.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = snapshot.manufacturerBadge.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = AeroMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp
                                        ),
                                        color = palette.accent
                                    )
                                    Text(
                                        text = snapshot.deviceModelTitle,
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = palette.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("device_model_title")
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.surfaceSecondary)
                                            .border(1.dp, palette.divider, RoundedCornerShape(8.dp))
                                    ) {
                                        Text(
                                            text = snapshot.androidVersionBadge,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = AeroMonoFontFamily,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = palette.textPrimary,
                                            modifier = Modifier
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                                .testTag("device_android_badge")
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AeroPrimaryButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(snapshot.toShareableSummary()))
                                        copiedAll = true
                                    },
                                    useAccent = copiedAll,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("device_copy_all_button")
                                ) {
                                    Icon(
                                        imageVector = if (copiedAll) AeroVectors.Check else AeroVectors.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (copiedAll) "Copied All" else "Copy All")
                                }

                                AeroSecondaryButton(
                                    onClick = {
                                        try {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "${snapshot.deviceModelTitle} Specs")
                                                putExtra(Intent.EXTRA_TEXT, snapshot.toShareableSummary())
                                            }
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, "Share Device Information")
                                            )
                                        } catch (_: Exception) {
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("device_share_button")
                                ) {
                                    Icon(
                                        imageVector = AeroVectors.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share")
                                }
                            }
                        }
                    }
                }

                // Organized Spec Sections
                snapshot.allSections().forEach { (sectionTitle, items) ->
                    item(key = "section_$sectionTitle") {
                        DeviceSpecSectionCard(
                            sectionTitle = sectionTitle,
                            items = items,
                            lastCopiedId = lastCopiedId,
                            onCopyItem = { spec ->
                                clipboard.setText(AnnotatedString("${spec.label}: ${spec.value}"))
                                lastCopiedId = spec.id
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceSpecSectionCard(
    sectionTitle: String,
    items: List<DeviceSpecItem>,
    lastCopiedId: String?,
    onCopyItem: (DeviceSpecItem) -> Unit
) {
    val palette = AeroThemeTokens.palette
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AeroSectionHeader(
            title = sectionTitle,
            count = "${items.size}",
            trailing = {
                Text(
                    text = "TAP TO COPY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontSize = 10.sp
                    ),
                    color = palette.textSecondary
                )
            }
        )

        AeroCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                items.forEachIndexed { index, item ->
                    val isCopied = lastCopiedId == item.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onCopyItem(item) }
                            .minimumInteractiveComponentSize()
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                            .testTag("device_spec_${item.id}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.weight(0.44f)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Row(
                            modifier = Modifier.weight(0.56f),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.value,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = AeroMonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (isCopied) palette.accent else palette.textPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = if (isCopied) AeroVectors.Check else AeroVectors.ContentCopy,
                                contentDescription = "Copy ${item.label}",
                                tint = if (isCopied) palette.accent else palette.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    if (index < items.lastIndex) {
                        AeroDivider()
                    }
                }
            }
        }
    }
}
