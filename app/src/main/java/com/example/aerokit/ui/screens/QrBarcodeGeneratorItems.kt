package com.example.aerokit.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.remember
import com.example.aerokit.data.CodeSymbology
import com.example.aerokit.data.QrBarcodeEngine
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

fun LazyListScope.qrBarcodeGeneratorItems(
    payload: String,
    onPayloadChange: (String) -> Unit,
    symbology: CodeSymbology,
    onSymbologyChange: (CodeSymbology) -> Unit,
    errorCorrection: ErrorCorrectionLevel,
    onErrorCorrectionChange: (ErrorCorrectionLevel) -> Unit,
    exportNotice: String?,
    onExportPngClick: () -> Unit,
    onShareTextClick: () -> Unit,
    exportNoticeIsError: Boolean = false
) {
    item {
        val palette = AeroThemeTokens.palette
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "FORMAT (${if (symbology.isTwoDimensional) "2D MATRIX" else "BARCODE"})",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = palette.textSecondary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CodeSymbology.entries) { itemFormat ->
                    AeroChip(
                        label = itemFormat.label,
                        selected = symbology == itemFormat,
                        onClick = { onSymbologyChange(itemFormat) },
                        modifier = Modifier.testTag("barcode_format_${itemFormat.name.lowercase()}")
                    )
                }
            }
        }
    }

    item {
        val palette = AeroThemeTokens.palette
        val numericKeyboard = symbology in setOf(
            CodeSymbology.EAN_13,
            CodeSymbology.EAN_8,
            CodeSymbology.UPC_A,
            CodeSymbology.ITF
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = payload,
                onValueChange = onPayloadChange,
                label = { Text("${symbology.label} payload") },
                placeholder = { Text(symbology.samplePayload) },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = AeroMonoFontFamily),
                trailingIcon = {
                    if (payload.isNotEmpty()) {
                        AeroActionIcon(
                            vector = AeroVectors.Close,
                            contentDescription = "Clear payload",
                            onClick = { onPayloadChange("") }
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (numericKeyboard) KeyboardType.Number else KeyboardType.Text
                ),
                singleLine = !symbology.isTwoDimensional,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qr_studio_input"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.textPrimary,
                    unfocusedBorderColor = palette.divider,
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface
                )
            )
            Text(
                text = symbology.hintText,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }

    item {
        val palette = AeroThemeTokens.palette
        if (symbology == CodeSymbology.QR_CODE) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        AeroChip(
                            label = "URL",
                            selected = payload.startsWith("https://"),
                            onClick = { onPayloadChange("https://aerokit.app") }
                        )
                    }
                    item {
                        AeroChip(
                            label = "Wi-Fi",
                            selected = payload.startsWith("WIFI:"),
                            onClick = { onPayloadChange("WIFI:T:WPA;S:MyNetwork;P:MyPassword;;") }
                        )
                    }
                    item {
                        AeroChip(
                            label = "Email",
                            selected = payload.startsWith("mailto:"),
                            onClick = { onPayloadChange("mailto:hello@example.com") }
                        )
                    }
                    item {
                        AeroChip(
                            label = "Phone",
                            selected = payload.startsWith("tel:"),
                            onClick = { onPayloadChange("tel:+15550199") }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ECC",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.textSecondary
                    )
                    ErrorCorrectionLevel.entries.forEach { level ->
                        AeroChip(
                            label = level.name,
                            selected = errorCorrection == level,
                            onClick = { onErrorCorrectionChange(level) },
                            modifier = Modifier.testTag("qr_ec_${level.name.lowercase()}")
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AeroChip(
                    label = "Sample: ${symbology.samplePayload}",
                    selected = payload.trim() == symbology.samplePayload,
                    onClick = { onPayloadChange(symbology.samplePayload) },
                    modifier = Modifier.testTag("barcode_sample_chip")
                )
            }
        }
    }

    item {
        val palette = AeroThemeTokens.palette
        val encodeResult = remember(payload, symbology, errorCorrection) {
            QrBarcodeEngine.encodeCodeBitmap(
                rawPayload = payload,
                symbology = symbology,
                errorCorrection = errorCorrection
            )
        }

        val bitmap = encodeResult.getOrNull()
        val errorMessage = encodeResult.exceptionOrNull()?.message

        if (bitmap != null) {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ZXING ${symbology.label.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.textSecondary
                        )
                        Text(
                            text = "${bitmap.width}×${bitmap.height} PX",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.textSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .then(
                                if (symbology.isTwoDimensional) {
                                    Modifier.size(220.dp)
                                } else {
                                    Modifier
                                        .fillMaxWidth()
                                        .height(148.dp)
                                }
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Generated ${symbology.label}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if (!symbology.isTwoDimensional) {
                        Text(
                            text = payload.trim(),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.textPrimary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AeroPrimaryButton(
                            onClick = onExportPngClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("barcode_export_png_button")
                        ) {
                            Text("Export PNG")
                        }
                        AeroSecondaryButton(
                            onClick = onShareTextClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("barcode_share_text_button")
                        ) {
                            Text("Share Text")
                        }
                    }

                    exportNotice?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (exportNoticeIsError) palette.accent else palette.instrumentOk
                        )
                    }
                }
            }
        } else if (errorMessage != null) {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                borderColor = palette.accent,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${symbology.label} Format Check",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.accent
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}
