package com.example.aerokit.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.aerokit.data.CodeSymbology
import com.example.aerokit.data.QrBarcodeEngine
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

@Composable
fun JsonFormatterScreen(onBackClick: () -> Unit) {
    val palette = AeroThemeTokens.palette
    var input by rememberSaveable { mutableStateOf("{\"app\":\"AeroKit\",\"offline\":true,\"tools\":43}") }
    var indentSpaces by rememberSaveable { mutableIntStateOf(2) }
    var minified by rememberSaveable { mutableStateOf(false) }

    val (formatted, error) = remember(input, indentSpaces, minified) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            "" to null
        } else {
            try {
                val out = if (trimmed.startsWith("[")) {
                    val arr = JSONArray(trimmed)
                    if (minified) arr.toString() else arr.toString(indentSpaces)
                } else {
                    val obj = JSONObject(trimmed)
                    if (minified) obj.toString() else obj.toString(indentSpaces)
                }
                out to null
            } catch (e: Exception) {
                "" to (e.message ?: "Invalid JSON")
            }
        }
    }

    ToolScreenScaffold(
        title = "JSON Formatter",
        subtitle = "Validate, pretty-print & minify JSON",
        tool = AeroTool.JSON_FORMATTER,
        onBackClick = onBackClick
    ) {
        item {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("JSON input") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = AeroMonoFontFamily),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.textPrimary,
                    unfocusedBorderColor = palette.divider,
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface
                )
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AeroChip(
                    label = "2 spaces",
                    selected = !minified && indentSpaces == 2,
                    onClick = { minified = false; indentSpaces = 2 }
                )
                AeroChip(
                    label = "4 spaces",
                    selected = !minified && indentSpaces == 4,
                    onClick = { minified = false; indentSpaces = 4 }
                )
                AeroChip(
                    label = "Minify",
                    selected = minified,
                    onClick = { minified = true }
                )
            }
        }
        item {
            if (error != null) {
                AeroInfoNoticeCard(
                    text = "Invalid JSON: $error",
                    isError = true
                )
            } else {
                CopyableOutputCard(
                    label = "Formatted JSON",
                    output = formatted,
                    monospace = true
                )
            }
        }
    }
}

@Composable
fun QrGeneratorScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var content by rememberSaveable { mutableStateOf("https://aerokit.app") }
    var symbologyName by rememberSaveable { mutableStateOf(CodeSymbology.QR_CODE.name) }
    var errorCorrectionName by rememberSaveable { mutableStateOf(ErrorCorrectionLevel.M.name) }
    var savedMsg by remember { mutableStateOf<String?>(null) }
    var savedMsgIsError by remember { mutableStateOf(false) }

    val symbology = remember(symbologyName) {
        CodeSymbology.entries.firstOrNull { it.name == symbologyName } ?: CodeSymbology.QR_CODE
    }
    val errorCorrection = remember(errorCorrectionName) {
        ErrorCorrectionLevel.entries.firstOrNull { it.name == errorCorrectionName } ?: ErrorCorrectionLevel.M
    }

    val exportQrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { destUri ->
        if (destUri != null) {
            val encoded = QrBarcodeEngine.encodeCodeBitmap(
                rawPayload = content,
                symbology = symbology,
                errorCorrection = errorCorrection
            )
            val bmp = encoded.getOrNull()
            if (bmp == null) {
                savedMsgIsError = true
                savedMsg = "Unable to generate ${symbology.label}: ${encoded.exceptionOrNull()?.message ?: "Invalid input"}."
                return@rememberLauncherForActivityResult
            }
            scope.launch(Dispatchers.IO) {
                try {
                    val stream = context.contentResolver.openOutputStream(destUri)
                        ?: error("Unable to open destination file.")
                    stream.use { out ->
                        if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                            error("PNG compression failed.")
                        }
                    }
                    withContext(Dispatchers.Main) {
                        savedMsgIsError = false
                        savedMsg = "${symbology.label} exported as PNG."
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        savedMsgIsError = true
                        savedMsg = "Unable to export PNG: ${e.message ?: "Storage error"}."
                    }
                } finally {
                    bmp.recycle()
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "QR & Barcode Generator",
        subtitle = "Generate & export QR, Code 128, EAN & 2D codes",
        tool = AeroTool.QR_GENERATOR,
        onBackClick = onBackClick
    ) {
        qrBarcodeGeneratorItems(
            payload = content,
            onPayloadChange = {
                content = it
                savedMsg = null
            },
            symbology = symbology,
            onSymbologyChange = { nextFormat ->
                symbologyName = nextFormat.name
                savedMsg = null
                if (nextFormat.validateInput(content) != null || content.isBlank()) {
                    content = nextFormat.samplePayload
                }
            },
            errorCorrection = errorCorrection,
            onErrorCorrectionChange = {
                errorCorrectionName = it.name
                savedMsg = null
            },
            exportNotice = savedMsg,
            exportNoticeIsError = savedMsgIsError,
            onExportPngClick = {
                val prefix = symbology.name.lowercase()
                exportQrLauncher.launch("aerokit_${prefix}_${System.currentTimeMillis()}.png")
            },
            onShareTextClick = {
                try {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, content)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Code Content"))
                } catch (_: Exception) {
                    savedMsgIsError = true
                    savedMsg = "No compatible app found to share this code content."
                }
            }
        )
    }
}

@Composable
private fun CleanSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = {
                AeroHaptics.tick(context)
                onChange(it)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.surfaceSecondary
            )
        )
    }
}

@Composable
fun UuidGeneratorScreen(onBackClick: () -> Unit) {
    var count by rememberSaveable { mutableIntStateOf(5) }
    var uppercase by rememberSaveable { mutableStateOf(false) }
    var removeHyphens by rememberSaveable { mutableStateOf(false) }
    var seed by rememberSaveable { mutableIntStateOf(0) }

    val output = remember(count, uppercase, removeHyphens, seed) {
        (1..count).joinToString("\n") {
            var uuid = UUID.randomUUID().toString()
            if (removeHyphens) uuid = uuid.replace("-", "")
            if (uppercase) uuid = uuid.uppercase(Locale.US)
            uuid
        }
    }

    ToolScreenScaffold(
        title = "UUID Generator",
        subtitle = "Generate RFC 4122 v4 identifiers",
        tool = AeroTool.UUID_GENERATOR,
        onBackClick = onBackClick
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 5, 10, 20).forEach { n ->
                    AeroChip(label = "$n", selected = count == n, onClick = { count = n })
                }
            }
        }
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CleanSwitch("Uppercase", uppercase) { uppercase = it }
                    AeroDivider()
                    CleanSwitch("Remove hyphens", removeHyphens) { removeHyphens = it }
                }
            }
        }
        item {
            CopyableOutputCard(
                label = "Generated UUIDs ($count)",
                output = output,
                monospace = true
            )
        }
        item {
            AeroPrimaryButton(
                onClick = { seed++ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Regenerate UUIDs")
            }
        }
    }
}

@Composable
fun TimestampConverterScreen(onBackClick: () -> Unit) {
    val palette = AeroThemeTokens.palette
    var epochInput by rememberSaveable { mutableStateOf((System.currentTimeMillis() / 1000L).toString()) }

    val parsedDisplay = remember(epochInput) {
        val raw = epochInput.trim().toLongOrNull()
        if (raw == null) {
            "Enter a valid integer Unix timestamp (seconds or milliseconds)."
        } else {
            val millis = if (raw in -99_999_999_999L..99_999_999_999L) raw * 1000L else raw
            val utcFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val localFmt = SimpleDateFormat("EEE, MMM d, yyyy HH:mm:ss z", Locale.getDefault())
            "UTC: ${utcFmt.format(Date(millis))}\nLocal: ${localFmt.format(Date(millis))}\nMillis: $millis"
        }
    }

    ToolScreenScaffold(
        title = "Timestamp Converter",
        subtitle = "Unix epoch seconds/millis to ISO & local",
        tool = AeroTool.TIMESTAMP_CONVERTER,
        onBackClick = onBackClick
    ) {
        item {
            OutlinedTextField(
                value = epochInput,
                onValueChange = { epochInput = it },
                label = { Text("Unix timestamp (s or ms)") },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = AeroMonoFontFamily),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.textPrimary,
                    unfocusedBorderColor = palette.divider,
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface
                )
            )
        }
        item {
            AeroPrimaryButton(
                onClick = { epochInput = (System.currentTimeMillis() / 1000L).toString() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Use Current Timestamp")
            }
        }
        item {
            CopyableOutputCard(
                label = "Converted Dates",
                output = parsedDisplay,
                monospace = true
            )
        }
    }
}

@Composable
fun Base64EncoderScreen(onBackClick: () -> Unit) {
    val palette = AeroThemeTokens.palette
    var input by rememberSaveable { mutableStateOf("AeroKit Offline Tools") }
    var decodeMode by rememberSaveable { mutableStateOf(false) }
    var urlSafe by rememberSaveable { mutableStateOf(false) }

    val (output, error) = remember(input, decodeMode, urlSafe) {
        try {
            val flags = if (urlSafe) Base64.NO_WRAP or Base64.URL_SAFE else Base64.NO_WRAP
            if (decodeMode) {
                val decoded = Base64.decode(input.trim(), flags)
                String(decoded, StandardCharsets.UTF_8) to null
            } else {
                val encoded = Base64.encodeToString(input.toByteArray(StandardCharsets.UTF_8), flags)
                encoded to null
            }
        } catch (e: Exception) {
            "" to (e.message ?: "Invalid Base64 input")
        }
    }

    ToolScreenScaffold(
        title = "Base64 Encoder",
        subtitle = "Encode & decode UTF-8 and URL-safe Base64",
        tool = AeroTool.BASE64,
        onBackClick = onBackClick
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroChip(label = "Encode", selected = !decodeMode, onClick = { decodeMode = false })
                AeroChip(label = "Decode", selected = decodeMode, onClick = { decodeMode = true })
                AeroChip(label = "URL-Safe", selected = urlSafe, onClick = { urlSafe = !urlSafe })
            }
        }
        item {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text(if (decodeMode) "Base64 string" else "Plain text") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = AeroMonoFontFamily),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.textPrimary,
                    unfocusedBorderColor = palette.divider,
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface
                )
            )
        }
        item {
            if (error != null) {
                AeroInfoNoticeCard(text = "Decode error: $error", isError = true)
            } else {
                CopyableOutputCard(
                    label = if (decodeMode) "Decoded Text" else "Encoded Base64",
                    output = output,
                    monospace = true
                )
            }
        }
    }
}
