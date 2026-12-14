package com.example.aerokit.ui.screens

import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.BatteryManager
import android.os.Build
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun JsonFormatterScreen(onBackClick: () -> Unit) {
    var input by rememberSaveable { mutableStateOf("{\"app\":\"AeroKit\",\"offline\":true,\"tools\":37}") }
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
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp),
                shape = RoundedCornerShape(18.dp)
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassChip(
                    label = "2 spaces",
                    selected = !minified && indentSpaces == 2,
                    onClick = { minified = false; indentSpaces = 2 }
                )
                LiquidGlassChip(
                    label = "4 spaces",
                    selected = !minified && indentSpaces == 4,
                    onClick = { minified = false; indentSpaces = 4 }
                )
                LiquidGlassChip(
                    label = "Minify",
                    selected = minified,
                    onClick = { minified = true }
                )
            }
        }
        item {
            if (error != null) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    tintColor = MaterialTheme.colorScheme.error,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = "Invalid JSON: $error",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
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
    var savedMsg by remember { mutableStateOf<String?>(null) }

    val qrBitmap = remember(content) {
        if (content.isBlank()) null else generateQrBitmap(content, 512)
    }

    val exportQrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { destUri ->
        val bmp = qrBitmap
        if (destUri != null && bmp != null) {
            scope.launch(Dispatchers.IO) {
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                withContext(Dispatchers.Main) {
                    savedMsg = "QR code exported as PNG."
                }
            }
        }
    }

    ToolScreenScaffold(
        title = "QR Generator",
        subtitle = "Generate & export scannable QR codes",
        tool = AeroTool.QR_GENERATOR,
        onBackClick = onBackClick
    ) {
        item {
            OutlinedTextField(
                value = content,
                onValueChange = { content = it; savedMsg = null },
                label = { Text("Text, URL, or payload") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            )
        }

        qrBitmap?.let { bmp ->
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 26.dp,
                    elevated = true,
                    contentPadding = PaddingValues(24.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .padding(12.dp)
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Generated QR code",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { exportQrLauncher.launch("aerokit_qr_${System.currentTimeMillis()}.png") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Export QR as PNG")
                        }
                        savedMsg?.let {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

private fun generateQrBitmap(text: String, sizePx: Int): Bitmap? {
    return try {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(
                    x,
                    y,
                    if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                )
            }
        }
        bmp
    } catch (_: Exception) {
        null
    }
}

@Composable
fun PasswordGeneratorScreen(onBackClick: () -> Unit) {
    var length by rememberSaveable { mutableIntStateOf(16) }
    var useUpper by rememberSaveable { mutableStateOf(true) }
    var useLower by rememberSaveable { mutableStateOf(true) }
    var useDigits by rememberSaveable { mutableStateOf(true) }
    var useSymbols by rememberSaveable { mutableStateOf(true) }
    var seed by rememberSaveable { mutableIntStateOf(0) }

    val password = remember(length, useUpper, useLower, useDigits, useSymbols, seed) {
        val pool = buildString {
            if (useUpper) append("ABCDEFGHIJKLMNOPQRSTUVWXYZ")
            if (useLower) append("abcdefghijklmnopqrstuvwxyz")
            if (useDigits) append("0123456789")
            if (useSymbols) append("!@#\$%^&*()-_=+[]{}?")
            if (isEmpty()) append("abcdefghijklmnopqrstuvwxyz0123456789")
        }
        val rng = SecureRandom()
        CharArray(length) { pool[rng.nextInt(pool.length)] }.concatToString()
    }

    ToolScreenScaffold(
        title = "Password Generator",
        subtitle = "Cryptographically random passwords",
        tool = AeroTool.PASSWORD_GENERATOR,
        onBackClick = onBackClick
    ) {
        item {
            CopyableOutputCard(
                label = "Generated Password",
                output = password,
                monospace = true
            )
        }
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                elevated = true,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column {
                    Text("Length: $length characters", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Slider(
                        value = length.toFloat(),
                        onValueChange = { length = it.roundToInt() },
                        valueRange = 8f..48f
                    )
                    CleanSwitch("Uppercase (A–Z)", useUpper) { useUpper = it }
                    CleanSwitch("Lowercase (a–z)", useLower) { useLower = it }
                    CleanSwitch("Digits (0–9)", useDigits) { useDigits = it }
                    CleanSwitch("Symbols (!@#...)", useSymbols) { useSymbols = it }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { seed++ },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Generate New Password")
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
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
                    LiquidGlassChip(label = "$n", selected = count == n, onClick = { count = n })
                }
            }
        }
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Column {
                    CleanSwitch("Uppercase", uppercase) { uppercase = it }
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
            Button(
                onClick = { seed++ },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Regenerate UUIDs")
            }
        }
    }
}

@Composable
fun TimestampConverterScreen(onBackClick: () -> Unit) {
    var epochInput by rememberSaveable { mutableStateOf((System.currentTimeMillis() / 1000L).toString()) }

    val parsedDisplay = remember(epochInput) {
        val raw = epochInput.trim().toLongOrNull()
        if (raw == null) {
            "Enter a valid integer Unix timestamp (seconds or milliseconds)."
        } else {
            val millis = if (kotlin.math.abs(raw) < 100_000_000_000L) raw * 1000L else raw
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
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                singleLine = true
            )
        }
        item {
            Button(
                onClick = { epochInput = (System.currentTimeMillis() / 1000L).toString() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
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
                LiquidGlassChip(label = "Encode", selected = !decodeMode, onClick = { decodeMode = false })
                LiquidGlassChip(label = "Decode", selected = decodeMode, onClick = { decodeMode = true })
                LiquidGlassChip(label = "URL-Safe", selected = urlSafe, onClick = { urlSafe = !urlSafe })
            }
        }
        item {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text(if (decodeMode) "Base64 string" else "Plain text") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp),
                shape = RoundedCornerShape(16.dp)
            )
        }
        item {
            if (error != null) {
                Text("Decode error: $error", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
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

@Composable
fun BatteryInfoScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val batteryIntent = remember {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else 0
    val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
    val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    val tech = batteryIntent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Li-ion"
    val statusCode = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val healthCode = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1
    val pluggedCode = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0

    val statusText = when (statusCode) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
        BatteryManager.BATTERY_STATUS_FULL -> "Full"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
        else -> "Unknown"
    }
    val healthText = when (healthCode) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
        else -> "Normal"
    }
    val pluggedText = when (pluggedCode) {
        BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
        BatteryManager.BATTERY_PLUGGED_USB -> "USB"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
        else -> "On Battery"
    }

    val rows = listOf(
        "Charge Level" to "$pct%",
        "Status" to statusText,
        "Power Source" to pluggedText,
        "Health" to healthText,
        "Temperature" to String.format(Locale.US, "%.1f °C", tempTenths / 10.0),
        "Voltage" to "${voltageMv} mV",
        "Technology" to tech
    )

    ToolScreenScaffold(
        title = "Battery Information",
        subtitle = "Live device power telemetry",
        tool = AeroTool.BATTERY_INFO,
        onBackClick = onBackClick
    ) {
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                elevated = true,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rows.forEach { (k, v) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(k, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(v, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DeviceInfoScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val storage = remember { WidgetDataRepository.getStorageInfo() }
    val ram = remember { WidgetDataRepository.getMemoryInfo(context) }

    val specs = remember {
        listOf(
            "Manufacturer" to Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            "Model" to Build.MODEL,
            "Device" to Build.DEVICE,
            "Android Version" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "Supported ABIs" to Build.SUPPORTED_ABIS.joinToString(", "),
            "RAM Usage" to ram,
            "Internal Storage" to "${storage.first} (${storage.second} used)",
            "CPU Cores" to Runtime.getRuntime().availableProcessors().toString()
        )
    }

    ToolScreenScaffold(
        title = "Device Information",
        subtitle = "Hardware, OS, memory & storage",
        tool = AeroTool.DEVICE_INFO,
        onBackClick = onBackClick
    ) {
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                elevated = true,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    specs.forEach { (k, v) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(k, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(v, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }
    }
}
