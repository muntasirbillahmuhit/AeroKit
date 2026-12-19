package com.example.aerokit.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.data.AeroReportExporter
import com.example.aerokit.data.ExportFormat
import com.example.aerokit.data.ExportPayload
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AeroReportExportDialog(
    title: String,
    onDismissRequest: () -> Unit,
    generatePayload: (ExportFormat) -> ExportPayload
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val palette = AeroThemeTokens.palette
    val scope = rememberCoroutineScope()

    var selectedFormat by remember { mutableStateOf(ExportFormat.CSV) }
    var copied by remember { mutableStateOf(false) }
    var saveStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val payload = remember(selectedFormat) { generatePayload(selectedFormat) }

    fun handleSaveUri(uri: android.net.Uri?, activePayload: ExportPayload) {
        if (uri == null) return
        scope.launch(Dispatchers.IO) {
            val result = AeroReportExporter.writePayloadToUri(context, uri, activePayload)
            withContext(Dispatchers.Main) {
                if (result.isSuccess) {
                    AeroHaptics.click(context)
                    saveStatus = true to "Saved ${activePayload.format.label} file (${activePayload.content.length} bytes)"
                } else {
                    val reason = result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() } ?: "Storage error"
                    saveStatus = false to "Unable to write ${activePayload.format.label} file: $reason"
                }
            }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        handleSaveUri(uri, payload)
    }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        handleSaveUri(uri, payload)
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600L)
            copied = false
        }
    }

    AeroDialog(onDismissRequest = onDismissRequest) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.accent)
                        )
                        Text(
                            text = "EXPORT REPORT",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = AeroDotMatrixFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.textPrimary
                        )
                    }
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            letterSpacing = 0.8.sp
                        ),
                        color = palette.textSecondary
                    )
                }
                AeroActionIcon(
                    vector = AeroVectors.Close,
                    contentDescription = "Close export dialog",
                    tint = palette.textPrimary,
                    onClick = onDismissRequest
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExportFormat.entries.forEach { format ->
                    AeroChip(
                        label = format.label,
                        selected = selectedFormat == format,
                        onClick = {
                            selectedFormat = format
                            saveStatus = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_format_${format.name.lowercase()}")
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 170.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceSecondary)
                    .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                val scrollStateV = rememberScrollState()
                val scrollStateH = rememberScrollState()
                Text(
                    text = payload.content,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    ),
                    color = palette.textPrimary,
                    modifier = Modifier
                        .verticalScroll(scrollStateV)
                        .horizontalScroll(scrollStateH)
                        .testTag("export_preview_text")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${payload.lineCount} LINES · ${payload.content.length} BYTES",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontSize = 9.5.sp
                    ),
                    color = palette.textSecondary
                )
                Text(
                    text = ".${payload.format.extension.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.accent
                )
            }

            saveStatus?.let { (ok, message) ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (ok) palette.surfaceSecondary else palette.accent.copy(alpha = 0.12f))
                        .border(1.dp, if (ok) palette.divider else palette.accent, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                        color = if (ok) palette.textPrimary else palette.accent,
                        modifier = Modifier.testTag("export_save_status")
                    )
                }
            }

            AeroDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AeroSecondaryButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(payload.content))
                        copied = true
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_copy_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (copied) AeroVectors.Check else AeroVectors.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = if (copied) palette.accent else palette.textPrimary
                        )
                        Text(if (copied) "Copied" else "Copy", maxLines = 1)
                    }
                }

                AeroSecondaryButton(
                    onClick = {
                        val fileName = AeroReportExporter.suggestedFileName(payload.filePrefix, payload.format)
                        if (payload.format == ExportFormat.CSV) {
                            saveCsvLauncher.launch(fileName)
                        } else {
                            saveJsonLauncher.launch(fileName)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_save_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = AeroVectors.Download,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = palette.textPrimary
                        )
                        Text("Save", maxLines = 1)
                    }
                }

                AeroPrimaryButton(
                    onClick = {
                        val shared = AeroReportExporter.shareReport(context, payload)
                        if (shared) {
                            onDismissRequest()
                        } else {
                            saveStatus = false to "No compatible app found to share this ${payload.format.label} export."
                        }
                    },
                    useAccent = true,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_share_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = AeroVectors.Send,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Text("Share", maxLines = 1)
                    }
                }
            }
        }
    }
}
