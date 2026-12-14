package com.example.aerokit.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.aerokit.data.CodeSymbology
import com.example.aerokit.data.QrBarcodeEngine
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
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
    onShareTextClick: () -> Unit
) {
    // Symbology selector
    item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "FORMAT (${if (symbology.isTwoDimensional) "2D MATRIX" else "BARCODE"})",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CodeSymbology.entries) { itemFormat ->
                    LiquidGlassChip(
                        label = itemFormat.label,
                        selected = symbology == itemFormat,
                        onClick = { onSymbologyChange(itemFormat) },
                        modifier = Modifier.testTag("barcode_format_${itemFormat.name.lowercase()}")
                    )
                }
            }
        }
    }

    // Payload input field
    item {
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
                shape = RoundedCornerShape(16.dp)
            )
            Text(
                text = symbology.hintText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    // Quick preset chips & QR error correction options
    item {
        if (symbology == CodeSymbology.QR_CODE) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        LiquidGlassChip(
                            label = "URL",
                            selected = payload.startsWith("https://"),
                            onClick = { onPayloadChange("https://aerokit.app") }
                        )
                    }
                    item {
                        LiquidGlassChip(
                            label = "Wi-Fi",
                            selected = payload.startsWith("WIFI:"),
                            onClick = { onPayloadChange("WIFI:T:WPA;S:MyNetwork;P:MyPassword;;") }
                        )
                    }
                    item {
                        LiquidGlassChip(
                            label = "Email",
                            selected = payload.startsWith("mailto:"),
                            onClick = { onPayloadChange("mailto:hello@example.com") }
                        )
                    }
                    item {
                        LiquidGlassChip(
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
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ErrorCorrectionLevel.entries.forEach { level ->
                        LiquidGlassChip(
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
                LiquidGlassChip(
                    label = "Sample: ${symbology.samplePayload}",
                    selected = payload.trim() == symbology.samplePayload,
                    onClick = { onPayloadChange(symbology.samplePayload) },
                    modifier = Modifier.testTag("barcode_sample_chip")
                )
            }
        }
    }

    // Rendered Code Preview Card
    item {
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
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                elevated = true,
                contentPadding = PaddingValues(22.dp)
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
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${bitmap.width}×${bitmap.height} px",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White)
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
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onExportPngClick,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("barcode_export_png_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Export PNG")
                        }
                        OutlinedButton(
                            onClick = onShareTextClick,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("barcode_share_text_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Share Text")
                        }
                    }

                    exportNotice?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        } else if (errorMessage != null) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                tintColor = MaterialTheme.colorScheme.error,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${symbology.label} Format Check",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
