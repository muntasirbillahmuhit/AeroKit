package com.example.aerokit.data

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.MultiFormatWriter
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

enum class CodeSymbology(
    val format: BarcodeFormat,
    val label: String,
    val isTwoDimensional: Boolean,
    val widthPx: Int,
    val heightPx: Int,
    val samplePayload: String,
    val hintText: String
) {
    QR_CODE(
        format = BarcodeFormat.QR_CODE,
        label = "QR Code",
        isTwoDimensional = true,
        widthPx = 512,
        heightPx = 512,
        samplePayload = "https://aerokit.app",
        hintText = "Any text, URL, Wi-Fi, email, or UTF-8 payload"
    ),
    CODE_128(
        format = BarcodeFormat.CODE_128,
        label = "Code 128",
        isTwoDimensional = false,
        widthPx = 760,
        heightPx = 240,
        samplePayload = "AEROKIT-2026",
        hintText = "Alphanumeric & ASCII symbols (shipping, labels, IDs)"
    ),
    EAN_13(
        format = BarcodeFormat.EAN_13,
        label = "EAN-13",
        isTwoDimensional = false,
        widthPx = 720,
        heightPx = 240,
        samplePayload = "4006381333931",
        hintText = "12 or 13 digits (13th digit is check digit)"
    ),
    UPC_A(
        format = BarcodeFormat.UPC_A,
        label = "UPC-A",
        isTwoDimensional = false,
        widthPx = 720,
        heightPx = 240,
        samplePayload = "036000291452",
        hintText = "11 or 12 digits (12th digit is check digit)"
    ),
    CODE_39(
        format = BarcodeFormat.CODE_39,
        label = "Code 39",
        isTwoDimensional = false,
        widthPx = 760,
        heightPx = 240,
        samplePayload = "AERO-104",
        hintText = "Uppercase A–Z, 0–9, and - . space $ / + %"
    ),
    EAN_8(
        format = BarcodeFormat.EAN_8,
        label = "EAN-8",
        isTwoDimensional = false,
        widthPx = 640,
        heightPx = 240,
        samplePayload = "96385074",
        hintText = "7 or 8 digits (compact retail barcode)"
    ),
    ITF(
        format = BarcodeFormat.ITF,
        label = "ITF-14",
        isTwoDimensional = false,
        widthPx = 760,
        heightPx = 240,
        samplePayload = "12345678901231",
        hintText = "Even number of digits (carton & logistics)"
    ),
    DATA_MATRIX(
        format = BarcodeFormat.DATA_MATRIX,
        label = "Data Matrix",
        isTwoDimensional = true,
        widthPx = 440,
        heightPx = 440,
        samplePayload = "AEROKIT-DM-2026",
        hintText = "Compact 2D square code for parts & electronics"
    ),
    AZTEC(
        format = BarcodeFormat.AZTEC,
        label = "Aztec",
        isTwoDimensional = true,
        widthPx = 480,
        heightPx = 480,
        samplePayload = "AEROKIT-PASS-01",
        hintText = "Compact 2D bullseye code for tickets & transit"
    ),
    PDF_417(
        format = BarcodeFormat.PDF_417,
        label = "PDF417",
        isTwoDimensional = false,
        widthPx = 760,
        heightPx = 260,
        samplePayload = "AeroKit ID Payload 2026",
        hintText = "Stacked 2D barcode for passes & documents"
    );

    fun validateInput(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty()) return "Enter content to generate a ${label}."
        return when (this) {
            EAN_13 -> if (!text.matches(Regex("^\\d{12,13}$"))) {
                "EAN-13 requires 12 or 13 digits."
            } else null
            EAN_8 -> if (!text.matches(Regex("^\\d{7,8}$"))) {
                "EAN-8 requires 7 or 8 digits."
            } else null
            UPC_A -> if (!text.matches(Regex("^\\d{11,12}$"))) {
                "UPC-A requires 11 or 12 digits."
            } else null
            ITF -> if (!text.matches(Regex("^\\d{2,}$")) || text.length % 2 != 0) {
                "ITF requires an even number of digits (at least 2)."
            } else null
            CODE_39 -> if (!text.matches(Regex("^[0-9A-Z\\-. $/+%]+$"))) {
                "Code 39 only supports A–Z, 0–9, and - . space $ / + %."
            } else null
            CODE_128 -> if (text.any { it.code > 127 }) {
                "Code 128 supports standard ASCII characters."
            } else null
            else -> null
        }
    }
}

enum class ScannedPayloadType(val label: String) {
    URL("Web Link"),
    WIFI("Wi-Fi Network"),
    EMAIL("Email"),
    PHONE("Phone"),
    PRODUCT("Product Barcode"),
    TEXT("Text / Data")
}

data class ScannedPayloadSummary(
    val type: ScannedPayloadType,
    val detailHint: String? = null
)

object QrBarcodeEngine {

    val SUPPORTED_SCAN_FORMATS: List<BarcodeFormat> = listOf(
        BarcodeFormat.QR_CODE,
        BarcodeFormat.DATA_MATRIX,
        BarcodeFormat.AZTEC,
        BarcodeFormat.PDF_417,
        BarcodeFormat.EAN_13,
        BarcodeFormat.EAN_8,
        BarcodeFormat.UPC_A,
        BarcodeFormat.UPC_E,
        BarcodeFormat.CODE_128,
        BarcodeFormat.CODE_39,
        BarcodeFormat.CODE_93,
        BarcodeFormat.ITF,
        BarcodeFormat.CODABAR
    )

    fun createDecodeHints(): Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.POSSIBLE_FORMATS to SUPPORTED_SCAN_FORMATS
    )

    fun encodeCodeBitmap(
        rawPayload: String,
        symbology: CodeSymbology = CodeSymbology.QR_CODE,
        errorCorrection: ErrorCorrectionLevel = ErrorCorrectionLevel.M,
        widthPx: Int = symbology.widthPx,
        heightPx: Int = symbology.heightPx,
        margin: Int = 2
    ): Result<Bitmap> {
        val payload = if (symbology == CodeSymbology.QR_CODE) rawPayload else rawPayload.trim()
        if (payload.isBlank() || widthPx <= 0 || heightPx <= 0) {
            return Result.failure(IllegalArgumentException("Enter content to generate a ${symbology.label}."))
        }
        symbology.validateInput(payload)?.let { validationMsg ->
            return Result.failure(IllegalArgumentException(validationMsg))
        }

        return try {
            val hints = buildMap<EncodeHintType, Any> {
                put(EncodeHintType.CHARACTER_SET, "UTF-8")
                when (symbology) {
                    CodeSymbology.QR_CODE -> {
                        put(EncodeHintType.MARGIN, margin)
                        put(EncodeHintType.ERROR_CORRECTION, errorCorrection)
                    }
                    CodeSymbology.DATA_MATRIX,
                    CodeSymbology.AZTEC -> Unit
                    CodeSymbology.PDF_417 -> put(EncodeHintType.MARGIN, 24)
                    else -> put(EncodeHintType.MARGIN, 28) // 1D barcodes use pixel quiet zone
                }
            }
            val matrix = MultiFormatWriter().encode(
                payload,
                symbology.format,
                widthPx,
                heightPx,
                hints
            )
            val actualW = matrix.width
            val actualH = matrix.height
            val pixels = IntArray(actualW * actualH)
            for (y in 0 until actualH) {
                val offset = y * actualW
                for (x in 0 until actualW) {
                    pixels[offset + x] = if (matrix.get(x, y)) {
                        android.graphics.Color.BLACK
                    } else {
                        android.graphics.Color.WHITE
                    }
                }
            }
            val bmp = Bitmap.createBitmap(actualW, actualH, Bitmap.Config.ARGB_8888)
            bmp.setPixels(pixels, 0, actualW, 0, 0, actualW, actualH)
            Result.success(bmp)
        } catch (e: Exception) {
            Result.failure(
                IllegalArgumentException(e.message?.takeIf { it.isNotBlank() } ?: "Invalid input for ${symbology.label}.")
            )
        }
    }

    fun decodeBitmap(bitmap: Bitmap): Pair<String, String>? {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val reader = MultiFormatReader().apply {
            setHints(createDecodeHints())
        }

        decodeLuminance(RGBLuminanceSource(w, h, pixels), reader)?.let { return it }

        // Retry rotated 90 degrees clockwise to handle vertical 1D barcodes in photos
        val rotatedPixels = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                rotatedPixels[x * h + (h - 1 - y)] = pixels[y * w + x]
            }
        }
        return decodeLuminance(RGBLuminanceSource(h, w, rotatedPixels), reader)
    }

    fun decodeYuvBytes(
        yBytes: ByteArray,
        width: Int,
        height: Int,
        reader: MultiFormatReader
    ): Pair<String, String>? {
        if (width <= 0 || height <= 0 || yBytes.size < width * height) return null
        val uprightSource = PlanarYUVLuminanceSource(
            yBytes, width, height, 0, 0, width, height, false
        )
        decodeLuminance(uprightSource, reader)?.let { return it }

        // Rotate Y-plane 90 deg so vertical 1D barcodes scan cleanly in portrait camera orientation
        val rotated = ByteArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                rotated[x * height + (height - 1 - y)] = yBytes[y * width + x]
            }
        }
        val rotatedSource = PlanarYUVLuminanceSource(
            rotated, height, width, 0, 0, height, width, false
        )
        return decodeLuminance(rotatedSource, reader)
    }

    private fun decodeLuminance(
        source: LuminanceSource,
        reader: MultiFormatReader
    ): Pair<String, String>? {
        return try {
            val result = reader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))
            result.text to result.barcodeFormat.name
        } catch (_: Exception) {
            try {
                reader.reset()
                val fallback = reader.decodeWithState(BinaryBitmap(GlobalHistogramBinarizer(source)))
                fallback.text to fallback.barcodeFormat.name
            } catch (_: Exception) {
                null
            }
        } finally {
            reader.reset()
        }
    }

    fun classifyPayload(rawText: String, formatName: String): ScannedPayloadSummary {
        val text = rawText.trim()
        return when {
            text.startsWith("http://", ignoreCase = true) ||
                text.startsWith("https://", ignoreCase = true) -> {
                ScannedPayloadSummary(ScannedPayloadType.URL)
            }
            text.startsWith("WIFI:", ignoreCase = true) -> {
                val ssid = Regex("S:([^;]+)").find(text)?.groupValues?.getOrNull(1)
                ScannedPayloadSummary(
                    type = ScannedPayloadType.WIFI,
                    detailHint = ssid?.let { "SSID: $it" }
                )
            }
            text.startsWith("mailto:", ignoreCase = true) -> {
                ScannedPayloadSummary(
                    type = ScannedPayloadType.EMAIL,
                    detailHint = text.removePrefix("mailto:").substringBefore('?')
                )
            }
            text.startsWith("tel:", ignoreCase = true) -> {
                ScannedPayloadSummary(
                    type = ScannedPayloadType.PHONE,
                    detailHint = text.removePrefix("tel:")
                )
            }
            formatName in setOf("EAN_13", "EAN_8", "UPC_A", "UPC_E") -> {
                ScannedPayloadSummary(
                    type = ScannedPayloadType.PRODUCT,
                    detailHint = "Retail GTIN ($formatName)"
                )
            }
            else -> ScannedPayloadSummary(ScannedPayloadType.TEXT)
        }
    }
}
