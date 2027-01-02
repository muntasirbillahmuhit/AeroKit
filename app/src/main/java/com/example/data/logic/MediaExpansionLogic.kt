package com.example.data.logic

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure-Kotlin dominant color palette extractor and RGB/HEX/HSL converter.
 */
object ColorExtractorLogic {

    data class ExtractedColor(
        val r: Int,
        val g: Int,
        val b: Int,
        val hex: String,
        val hsl: String,
        val sharePercent: Float,
    )

    fun rgbToHex(r: Int, g: Int, b: Int): String =
        "#%02X%02X%02X".format(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))

    fun rgbToHslString(r: Int, g: Int, b: Int): String {
        val rf = r.coerceIn(0, 255) / 255f
        val gf = g.coerceIn(0, 255) / 255f
        val bf = b.coerceIn(0, 255) / 255f
        val maxVal = max(rf, max(gf, bf))
        val minVal = min(rf, min(gf, bf))
        val delta = maxVal - minVal
        val l = (maxVal + minVal) / 2f
        val s = if (delta == 0f) 0f else delta / (1f - kotlin.math.abs(2f * l - 1f)).coerceAtLeast(1e-6f)
        val h = when {
            delta == 0f -> 0f
            maxVal == rf -> 60f * (((gf - bf) / delta) % 6f)
            maxVal == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }
        return "${h.roundToInt()}°, ${(s * 100f).roundToInt()}%, ${(l * 100f).roundToInt()}%"
    }

    /**
     * Extracts up to [maxColors] dominant representative colors using 4-bit-per-channel histogram quantization.
     */
    fun extractDominantColors(argbPixels: IntArray, maxColors: Int = 8): List<ExtractedColor> {
        if (argbPixels.isEmpty() || maxColors <= 0) return emptyList()
        val buckets = HashMap<Int, IntArray>() // key -> [count, sumR, sumG, sumB]
        var totalOpaque = 0

        for (px in argbPixels) {
            val a = (px ushr 24) and 0xFF
            if (a < 128) continue
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
            val acc = buckets.getOrPut(key) { IntArray(4) }
            acc[0]++
            acc[1] += r
            acc[2] += g
            acc[3] += b
            totalOpaque++
        }
        if (totalOpaque == 0) return emptyList()

        return buckets.values
            .sortedByDescending { it[0] }
            .take(maxColors)
            .map { acc ->
                val count = acc[0]
                val avgR = acc[1] / count
                val avgG = acc[2] / count
                val avgB = acc[3] / count
                ExtractedColor(
                    r = avgR,
                    g = avgG,
                    b = avgB,
                    hex = rgbToHex(avgR, avgG, avgB),
                    hsl = rgbToHslString(avgR, avgG, avgB),
                    sharePercent = (count.toFloat() / totalOpaque.toFloat()) * 100f,
                )
            }
    }
}

/**
 * Pure-Kotlin fast separable multi-pass box blur (approximates Gaussian blur smoothly).
 * Works directly on ARGB IntArray pixels so it is memory-bounded and unit-testable.
 */
object ImageBlurLogic {

    fun applyBoxBlur(pixels: IntArray, width: Int, height: Int, radius: Int, passes: Int = 2): IntArray {
        val r = radius.coerceIn(0, 40)
        if (r == 0 || width <= 0 || height <= 0 || (width == 1 && height == 1) || pixels.size < width * height) {
            return pixels.copyOf()
        }
        var current = pixels.copyOf()
        val temp = IntArray(width * height)
        repeat(passes.coerceIn(1, 3)) {
            if (width > 1) {
                blurHorizontal(current, temp, width, height, r)
            } else {
                System.arraycopy(current, 0, temp, 0, width * height)
            }
            if (height > 1) {
                blurVertical(temp, current, width, height, r)
            } else {
                System.arraycopy(temp, 0, current, 0, width * height)
            }
        }
        return current
    }

    private fun blurHorizontal(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
        val windowSize = radius * 2 + 1
        for (y in 0 until height) {
            val rowOffset = y * width
            var sumA = 0
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (k in -radius..radius) {
                val px = src[rowOffset + k.coerceIn(0, width - 1)]
                sumA += (px ushr 24) and 0xFF
                sumR += (px ushr 16) and 0xFF
                sumG += (px ushr 8) and 0xFF
                sumB += px and 0xFF
            }
            for (x in 0 until width) {
                dst[rowOffset + x] =
                    ((sumA / windowSize) shl 24) or
                        ((sumR / windowSize) shl 16) or
                        ((sumG / windowSize) shl 8) or
                        (sumB / windowSize)
                val outPx = src[rowOffset + (x - radius).coerceIn(0, width - 1)]
                val inPx = src[rowOffset + (x + radius + 1).coerceIn(0, width - 1)]
                sumA += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
                sumR += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                sumG += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                sumB += (inPx and 0xFF) - (outPx and 0xFF)
            }
        }
    }

    private fun blurVertical(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int) {
        val windowSize = radius * 2 + 1
        for (x in 0 until width) {
            var sumA = 0
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (k in -radius..radius) {
                val px = src[k.coerceIn(0, height - 1) * width + x]
                sumA += (px ushr 24) and 0xFF
                sumR += (px ushr 16) and 0xFF
                sumG += (px ushr 8) and 0xFF
                sumB += px and 0xFF
            }
            for (y in 0 until height) {
                dst[y * width + x] =
                    ((sumA / windowSize) shl 24) or
                        ((sumR / windowSize) shl 16) or
                        ((sumG / windowSize) shl 8) or
                        (sumB / windowSize)
                val outPx = src[(y - radius).coerceIn(0, height - 1) * width + x]
                val inPx = src[(y + radius + 1).coerceIn(0, height - 1) * width + x]
                sumA += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
                sumR += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                sumG += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                sumB += (inPx and 0xFF) - (outPx and 0xFF)
            }
        }
    }
}

/**
 * Pure-Kotlin MP3 ID3v2.3 tag builder/stripper for safe copy-based Audio Tag Editor.
 * Clearly distinguishes editable MP3 (ID3v2) from read-only formats (M4A/FLAC/OGG/WAV).
 */
object AudioTagLogic {

    data class AudioTags(
        val title: String = "",
        val artist: String = "",
        val album: String = "",
        val year: String = "",
        val genre: String = "",
        val comment: String = "",
    )

    fun isMp3Bytes(bytes: ByteArray, fileName: String? = null): Boolean {
        val ext = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
        if (bytes.size >= 3 && bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()) {
            return true
        }
        if (bytes.size >= 2 && (bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xE0) == 0xE0) {
            return true
        }
        return ext == "mp3"
    }

    /**
     * Returns byte offset immediately after an existing ID3v2 tag header (or 0 if none).
     */
    fun findId3v2EndOffset(headerBytes: ByteArray): Int {
        if (headerBytes.size < 10) return 0
        if (headerBytes[0] != 'I'.code.toByte() || headerBytes[1] != 'D'.code.toByte() || headerBytes[2] != '3'.code.toByte()) {
            return 0
        }
        val b0 = headerBytes[6].toInt() and 0x7F
        val b1 = headerBytes[7].toInt() and 0x7F
        val b2 = headerBytes[8].toInt() and 0x7F
        val b3 = headerBytes[9].toInt() and 0x7F
        val tagSize = (b0 shl 21) or (b1 shl 14) or (b2 shl 7) or b3
        return 10 + tagSize
    }

    /**
     * Encodes an ID3v2.3 header containing UTF-16 text frames for standard tags.
     */
    fun buildId3v23TagBytes(tags: AudioTags): ByteArray {
        val frames = mutableListOf<ByteArray>()
        fun addTextFrame(id: String, value: String) {
            val clean = value.trim()
            if (clean.isEmpty()) return
            // Encoding 0x01 = UTF-16 with BOM (0xFF 0xFE little-endian) for full Unicode support
            val textBytes = clean.toByteArray(Charsets.UTF_16LE)
            val payload = ByteArray(1 + 2 + textBytes.size)
            payload[0] = 0x01
            payload[1] = 0xFF.toByte()
            payload[2] = 0xFE.toByte()
            System.arraycopy(textBytes, 0, payload, 3, textBytes.size)
            frames.add(buildFrame(id, payload))
        }
        addTextFrame("TIT2", tags.title)
        addTextFrame("TPE1", tags.artist)
        addTextFrame("TALB", tags.album)
        addTextFrame("TYER", tags.year)
        addTextFrame("TCON", tags.genre)

        val cleanComment = tags.comment.trim()
        if (cleanComment.isNotEmpty()) {
            // COMM: encoding (1) + lang "eng" (3) + BOM (2) + empty desc term (2) + BOM (2) + text
            val textBytes = cleanComment.toByteArray(Charsets.UTF_16LE)
            val payload = ByteArray(1 + 3 + 2 + 2 + 2 + textBytes.size)
            payload[0] = 0x01
            payload[1] = 'e'.code.toByte()
            payload[2] = 'n'.code.toByte()
            payload[3] = 'g'.code.toByte()
            payload[4] = 0xFF.toByte()
            payload[5] = 0xFE.toByte()
            payload[6] = 0x00
            payload[7] = 0x00
            payload[8] = 0xFF.toByte()
            payload[9] = 0xFE.toByte()
            System.arraycopy(textBytes, 0, payload, 10, textBytes.size)
            frames.add(buildFrame("COMM", payload))
        }

        val bodySize = frames.sumOf { it.size }
        val result = ByteArray(10 + bodySize)
        result[0] = 'I'.code.toByte()
        result[1] = 'D'.code.toByte()
        result[2] = '3'.code.toByte()
        result[3] = 0x03 // version 2.3
        result[4] = 0x00
        result[5] = 0x00
        // Syncsafe 28-bit integer size
        result[6] = ((bodySize ushr 21) and 0x7F).toByte()
        result[7] = ((bodySize ushr 14) and 0x7F).toByte()
        result[8] = ((bodySize ushr 7) and 0x7F).toByte()
        result[9] = (bodySize and 0x7F).toByte()

        var pos = 10
        for (frame in frames) {
            System.arraycopy(frame, 0, result, pos, frame.size)
            pos += frame.size
        }
        return result
    }

    private fun buildFrame(id: String, payload: ByteArray): ByteArray {
        val out = ByteArray(10 + payload.size)
        val idBytes = id.toByteArray(Charsets.US_ASCII)
        System.arraycopy(idBytes, 0, out, 0, 4)
        val sz = payload.size
        out[4] = ((sz ushr 24) and 0xFF).toByte()
        out[5] = ((sz ushr 16) and 0xFF).toByte()
        out[6] = ((sz ushr 8) and 0xFF).toByte()
        out[7] = (sz and 0xFF).toByte()
        out[8] = 0x00
        out[9] = 0x00
        System.arraycopy(payload, 0, out, 10, payload.size)
        return out
    }
}
