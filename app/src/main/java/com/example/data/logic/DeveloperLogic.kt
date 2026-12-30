package com.example.data.logic

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import androidx.core.graphics.createBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.MultiFormatWriter
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.log2

data class PasswordConfig(
    val length: Int = 16,
    val includeUppercase: Boolean = true,
    val includeLowercase: Boolean = true,
    val includeDigits: Boolean = true,
    val includeSymbols: Boolean = true,
    val excludeAmbiguous: Boolean = false,
    val requireEachSelectedType: Boolean = true,
    val customSymbols: String = DeveloperLogic.DEFAULT_SYMBOLS,
)

data class PasswordStrengthReport(
    val entropyBits: Double,
    val poolSize: Int,
    val level: String,
    val progress: Float,
    val upperCount: Int,
    val lowerCount: Int,
    val digitCount: Int,
    val symbolCount: Int,
)

data class BarcodeSymbology(
    val id: String,
    val label: String,
    val format: BarcodeFormat,
    val sample: String,
    val hint: String,
    val is2d: Boolean,
)

data class TimestampOutcome(
    val utc: String = "",
    val local: String = "",
    val millis: Long = 0L,
    val seconds: Long = 0L,
    val unitDetected: String = "",
    val error: String? = null,
)

data class PayloadClassification(val type: String, val detailHint: String? = null)

object DeveloperLogic {
    const val UPPERCASE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    const val LOWERCASE_CHARS = "abcdefghijklmnopqrstuvwxyz"
    const val DIGIT_CHARS = "0123456789"
    const val DEFAULT_SYMBOLS = "!@#$%^&*()-_=+[]{}?~"
    private val AMBIGUOUS = setOf('0', 'O', 'o', '1', 'l', 'I')
    private val rng = SecureRandom()

    val BARCODE_SYMBOLOGIES = listOf(
        BarcodeSymbology("qrcode", "QR Code", BarcodeFormat.QR_CODE, "https://aerokit.app", "Any text, URL, Wi-Fi, email, or UTF-8 payload", true),
        BarcodeSymbology("code128", "Code 128", BarcodeFormat.CODE_128, "AEROKIT-2026", "Alphanumeric & ASCII symbols", false),
        BarcodeSymbology("ean13", "EAN-13", BarcodeFormat.EAN_13, "4006381333931", "12 or 13 digits", false),
        BarcodeSymbology("upca", "UPC-A", BarcodeFormat.UPC_A, "036000291452", "11 or 12 digits", false),
        BarcodeSymbology("code39", "Code 39", BarcodeFormat.CODE_39, "AERO-104", "Uppercase A–Z, 0–9, - . space $ / + %", false),
        BarcodeSymbology("ean8", "EAN-8", BarcodeFormat.EAN_8, "96385074", "7 or 8 digits", false),
        BarcodeSymbology("itf", "ITF", BarcodeFormat.ITF, "12345678901231", "Even number of digits", false),
        BarcodeSymbology("datamatrix", "Data Matrix", BarcodeFormat.DATA_MATRIX, "AEROKIT-DM-2026", "Compact 2D square code", true),
        BarcodeSymbology("aztec", "Aztec", BarcodeFormat.AZTEC, "AEROKIT-PASS-01", "Compact 2D bullseye code", true),
        BarcodeSymbology("pdf417", "PDF417", BarcodeFormat.PDF_417, "AeroKit ID Payload 2026", "Stacked 2D barcode", false),
    )

    private val INTEGER_REGEX = Regex("^-?\\d+$")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val URL_PREFIX_REGEX = Regex("^https?://", RegexOption.IGNORE_CASE)
    private val WIFI_PREFIX_REGEX = Regex("^WIFI:", RegexOption.IGNORE_CASE)
    private val WIFI_SSID_REGEX = Regex("S:([^;]+)")
    private val MAILTO_PREFIX_REGEX = Regex("^mailto:", RegexOption.IGNORE_CASE)
    private val TEL_PREFIX_REGEX = Regex("^tel:", RegexOption.IGNORE_CASE)
    private val RETAIL_BARCODE_FORMATS = setOf("EAN_13", "EAN_8", "UPC_A", "UPC_E")

    @OptIn(ExperimentalSerializationApi::class)
    private val pretty2 = Json { prettyPrint = true; prettyPrintIndent = "  " }
    @OptIn(ExperimentalSerializationApi::class)
    private val pretty4 = Json { prettyPrint = true; prettyPrintIndent = "    " }
    private val compactJson = Json { prettyPrint = false }

    fun formatJson(raw: String, indentSpaces: Int, minified: Boolean): Pair<String, String?> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "" to null
        return try {
            val el = Json.parseToJsonElement(trimmed)
            val out = when {
                minified -> compactJson.encodeToString(JsonElement.serializer(), el)
                indentSpaces == 4 -> pretty4.encodeToString(JsonElement.serializer(), el)
                else -> pretty2.encodeToString(JsonElement.serializer(), el)
            }
            out to null
        } catch (e: Exception) {
            "" to (e.message ?: "Invalid JSON")
        }
    }

    fun generateUuids(count: Int, uppercase: Boolean, removeHyphens: Boolean): String {
        val safe = count.coerceIn(1, 50)
        return (1..safe).joinToString("\n") {
            var id = UUID.randomUUID().toString()
            if (removeHyphens) id = id.replace("-", "")
            if (uppercase) id = id.uppercase()
            id
        }
    }

    fun parseEpochTimestamp(rawInput: String, forceMillis: Boolean? = null): TimestampOutcome {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return TimestampOutcome(error = "Enter a Unix timestamp in seconds or milliseconds.")
        if (!INTEGER_REGEX.matches(trimmed)) return TimestampOutcome(error = "Enter a valid integer Unix timestamp.")
        val num = trimmed.toLongOrNull() ?: return TimestampOutcome(error = "Timestamp exceeds integer range.")
        val isMillis = forceMillis ?: (num < -99_999_999_999L || num > 99_999_999_999L)
        val millis = if (isMillis) num else num * 1000L
        val date = Date(millis)
        val utcFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val localFmt = SimpleDateFormat("EEE, MMM d, yyyy HH:mm:ss z", Locale.getDefault())
        return TimestampOutcome(
            utc = utcFmt.format(date),
            local = localFmt.format(date),
            millis = millis,
            seconds = millis / 1000L,
            unitDetected = if (isMillis) "Milliseconds" else "Seconds",
        )
    }

    fun transformBase64(input: String, decodeMode: Boolean, urlSafe: Boolean): Pair<String, String?> {
        return try {
            if (decodeMode) {
                val compact = input.replace(WHITESPACE_REGEX, "")
                if (compact.isEmpty()) return "" to null
                val flags = if (urlSafe) Base64.URL_SAFE or Base64.NO_WRAP else Base64.DEFAULT
                val bytes = Base64.decode(compact, flags)
                String(bytes, Charsets.UTF_8) to null
            } else {
                val flags = if (urlSafe) Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING else Base64.NO_WRAP
                Base64.encodeToString(input.toByteArray(Charsets.UTF_8), flags) to null
            }
        } catch (e: Exception) {
            "" to (e.message ?: "Invalid Base64 input")
        }
    }

    fun sanitizeSymbols(raw: String): String {
        val cleaned = raw.filter { !it.isWhitespace() && !it.isLetterOrDigit() }.toSet().joinToString("")
        return cleaned.ifEmpty { DEFAULT_SYMBOLS }
    }

    fun generatePassword(config: PasswordConfig): Pair<String, PasswordStrengthReport> {
        val length = config.length.coerceIn(4, 64)
        fun filterAmb(s: String) = if (config.excludeAmbiguous) s.filterNot { it in AMBIGUOUS } else s
        val pools = mutableListOf<String>()
        if (config.includeUppercase) filterAmb(UPPERCASE_CHARS).takeIf { it.isNotEmpty() }?.let { pools.add(it) }
        if (config.includeLowercase) filterAmb(LOWERCASE_CHARS).takeIf { it.isNotEmpty() }?.let { pools.add(it) }
        if (config.includeDigits) filterAmb(DIGIT_CHARS).takeIf { it.isNotEmpty() }?.let { pools.add(it) }
        if (config.includeSymbols) filterAmb(sanitizeSymbols(config.customSymbols)).takeIf { it.isNotEmpty() }?.let { pools.add(it) }
        if (pools.isEmpty()) {
            pools.add(filterAmb(LOWERCASE_CHARS))
            pools.add(filterAmb(DIGIT_CHARS))
        }
        val masterPool = pools.joinToString("").toSet().toList()
        val chars = mutableListOf<Char>()
        if (config.requireEachSelectedType) {
            pools.take(length).forEach { pool -> chars.add(pool[rng.nextInt(pool.length)]) }
        }
        while (chars.size < length) chars.add(masterPool[rng.nextInt(masterPool.size)])
        for (i in chars.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = chars[i]; chars[i] = chars[j]; chars[j] = tmp
        }
        val password = chars.joinToString("")
        return password to evaluatePasswordStrength(password, masterPool.size)
    }

    fun evaluatePasswordStrength(password: String, poolSize: Int = 0): PasswordStrengthReport {
        var upper = 0; var lower = 0; var digit = 0; var symbol = 0
        for (ch in password) {
            when {
                ch in 'A'..'Z' -> upper++
                ch in 'a'..'z' -> lower++
                ch in '0'..'9' -> digit++
                else -> symbol++
            }
        }
        var effPool = poolSize
        if (effPool <= 0) {
            if (upper > 0) effPool += 26
            if (lower > 0) effPool += 26
            if (digit > 0) effPool += 10
            if (symbol > 0) effPool += DEFAULT_SYMBOLS.length
            effPool = maxOf(1, effPool)
        }
        val entropy = if (password.isEmpty() || effPool <= 1) 0.0 else password.length * log2(effPool.toDouble())
        val level = when {
            entropy < 36 -> "Weak"
            entropy < 56 -> "Fair"
            entropy < 76 -> "Good"
            entropy < 100 -> "Strong"
            else -> "Very Strong"
        }
        return PasswordStrengthReport(
            entropyBits = entropy,
            poolSize = effPool,
            level = level,
            progress = (entropy / 112.0).toFloat().coerceIn(0.08f, 1f),
            upperCount = upper,
            lowerCount = lower,
            digitCount = digit,
            symbolCount = symbol,
        )
    }

    fun classifyScannedPayload(rawText: String, formatName: String = "QR_CODE"): PayloadClassification {
        val t = rawText.trim()
        if (URL_PREFIX_REGEX.containsMatchIn(t)) return PayloadClassification("Web Link")
        if (WIFI_PREFIX_REGEX.containsMatchIn(t)) {
            val ssid = WIFI_SSID_REGEX.find(t)?.groupValues?.getOrNull(1)
            return PayloadClassification("Wi-Fi Network", ssid?.let { "SSID: $it" })
        }
        if (MAILTO_PREFIX_REGEX.containsMatchIn(t)) {
            return PayloadClassification("Email", t.drop(7).substringBefore('?'))
        }
        if (TEL_PREFIX_REGEX.containsMatchIn(t)) {
            return PayloadClassification("Phone", t.drop(4))
        }
        if (formatName in RETAIL_BARCODE_FORMATS) {
            return PayloadClassification("Product Barcode", "Retail GTIN ($formatName)")
        }
        return PayloadClassification("Text / Data")
    }

    fun renderBarcodeBitmap(spec: BarcodeSymbology, payload: String): Result<Bitmap> {
        return try {
            val width = if (spec.is2d) 640 else 760
            val height = if (spec.is2d) 640 else 280
            val hints = mapOf(EncodeHintType.MARGIN to 2)
            val matrix = MultiFormatWriter().encode(payload.trim(), spec.format, width, height, hints)
            val bmp = createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(matrix.width * matrix.height)
            for (y in 0 until matrix.height) {
                val offset = y * matrix.width
                for (x in 0 until matrix.width) {
                    pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            bmp.setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
            Result.success(bmp)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeBarcodeFromBitmap(bmp: Bitmap): Pair<String, String>? {
        return try {
            val w = bmp.width
            val h = bmp.height
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            val source = RGBLuminanceSource(w, h, pixels)
            val result = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)))
            result.text to result.barcodeFormat.name
        } catch (_: Exception) {
            null
        }
    }
}
