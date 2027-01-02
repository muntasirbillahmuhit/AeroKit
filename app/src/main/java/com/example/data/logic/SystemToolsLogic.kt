package com.example.data.logic

import java.io.InputStream
import java.security.MessageDigest
import kotlin.math.abs

/**
 * Pure-Kotlin helpers for the File Hash Generator tool.
 * Uses buffered streaming digests so large files are never loaded into memory.
 */
object FileHashLogic {
    const val STREAM_BUFFER_BYTES = 64 * 1024

    data class HashDigests(
        val md5: String,
        val sha1: String,
        val sha256: String,
        val bytesProcessed: Long,
    )

    enum class HashComparisonStatus {
        EMPTY,
        MATCH,
        MISMATCH,
        INVALID,
    }

    data class HashComparisonResult(
        val status: HashComparisonStatus,
        val matchedAlgorithm: String? = null,
    )

    fun computeHashes(
        input: InputStream,
        expectedTotalBytes: Long = -1L,
        isCancelled: () -> Boolean = { false },
        onProgress: (bytesRead: Long, fraction: Float) -> Unit = { _, _ -> },
    ): HashDigests {
        val md5 = MessageDigest.getInstance("MD5")
        val sha1 = MessageDigest.getInstance("SHA-1")
        val sha256 = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(STREAM_BUFFER_BYTES)
        var total = 0L
        var lastReport = 0L

        while (true) {
            if (isCancelled()) throw InterruptedException("Hash calculation cancelled")
            val read = input.read(buffer)
            if (read <= 0) break
            md5.update(buffer, 0, read)
            sha1.update(buffer, 0, read)
            sha256.update(buffer, 0, read)
            total += read
            if (total - lastReport >= 256 * 1024L || (expectedTotalBytes > 0 && total >= expectedTotalBytes)) {
                val fraction = if (expectedTotalBytes > 0) {
                    (total.toFloat() / expectedTotalBytes.toFloat()).coerceIn(0f, 1f)
                } else {
                    -1f
                }
                onProgress(total, fraction)
                lastReport = total
            }
        }
        onProgress(total, 1f)
        return HashDigests(
            md5 = md5.digest().toHexLower(),
            sha1 = sha1.digest().toHexLower(),
            sha256 = sha256.digest().toHexLower(),
            bytesProcessed = total,
        )
    }

    fun normalizeHash(raw: String): String = raw
        .trim()
        .replace(":", "")
        .replace(" ", "")
        .lowercase()

    fun isValidHexHash(normalized: String): Boolean =
        normalized.isNotEmpty() && normalized.all { it in '0'..'9' || it in 'a'..'f' }

    fun compareHashAgainstDigests(
        referenceInput: String,
        digests: HashDigests,
    ): HashComparisonResult {
        val norm = normalizeHash(referenceInput)
        if (norm.isEmpty()) return HashComparisonResult(HashComparisonStatus.EMPTY)
        if (!isValidHexHash(norm)) return HashComparisonResult(HashComparisonStatus.INVALID)
        return when (norm) {
            digests.md5.lowercase() -> HashComparisonResult(HashComparisonStatus.MATCH, "MD5")
            digests.sha1.lowercase() -> HashComparisonResult(HashComparisonStatus.MATCH, "SHA-1")
            digests.sha256.lowercase() -> HashComparisonResult(HashComparisonStatus.MATCH, "SHA-256")
            else -> HashComparisonResult(HashComparisonStatus.MISMATCH)
        }
    }

    fun compareTwoHashes(first: String, second: String): HashComparisonStatus {
        val a = normalizeHash(first)
        val b = normalizeHash(second)
        if (a.isEmpty() || b.isEmpty()) return HashComparisonStatus.EMPTY
        if (!isValidHexHash(a) || !isValidHexHash(b)) return HashComparisonStatus.INVALID
        return if (a == b) HashComparisonStatus.MATCH else HashComparisonStatus.MISMATCH
    }

    private fun ByteArray.toHexLower(): String {
        val out = CharArray(size * 2)
        val digits = "0123456789abcdef"
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            out[i * 2] = digits[v ushr 4]
            out[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(out)
    }
}

/**
 * Pure-Kotlin helpers for the APK Analyzer tool.
 */
object ApkAnalyzerLogic {

    fun formatSha256Fingerprint(certBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        return digest.joinToString(":") { "%02X".format(it.toInt() and 0xFF) }
    }

    fun extractAbisFromZipEntries(entryNames: Sequence<String>): List<String> {
        val abis = sortedSetOf<String>()
        for (name in entryNames) {
            if (!name.startsWith("lib/")) continue
            val parts = name.split('/')
            if (parts.size >= 3 && parts[1].isNotBlank() && parts[2].endsWith(".so")) {
                abis.add(parts[1])
            }
        }
        return abis.toList()
    }

    fun sdkLevelName(api: Int): String = when (api) {
        21 -> "Android 5.0 (Lollipop)"
        22 -> "Android 5.1 (Lollipop)"
        23 -> "Android 6.0 (Marshmallow)"
        24 -> "Android 7.0 (Nougat)"
        25 -> "Android 7.1 (Nougat)"
        26 -> "Android 8.0 (Oreo)"
        27 -> "Android 8.1 (Oreo)"
        28 -> "Android 9 (Pie)"
        29 -> "Android 10"
        30 -> "Android 11"
        31 -> "Android 12"
        32 -> "Android 12L"
        33 -> "Android 13"
        34 -> "Android 14"
        35 -> "Android 15"
        36 -> "Android 16"
        else -> "API $api"
    }
}

/**
 * Pure-Kotlin magic-byte signature detector and metadata helpers for File Inspector.
 */
object FileInspectorLogic {

    data class DetectedFileType(
        val formatName: String,
        val mimeGuess: String?,
        val category: String,
        val matchedBySignature: Boolean,
    )

    fun extractExtension(fileName: String?): String {
        if (fileName.isNullOrBlank()) return ""
        val clean = fileName.substringAfterLast('/').substringAfterLast('\\')
        val dot = clean.lastIndexOf('.')
        if (dot <= 0 || dot == clean.lastIndex) return ""
        return clean.substring(dot + 1).lowercase()
    }

    fun detectFileTypeByMagicBytes(
        header: ByteArray,
        fallbackMime: String? = null,
        fileName: String? = null,
    ): DetectedFileType {
        fun startsWith(vararg bytes: Int): Boolean {
            if (header.size < bytes.size) return false
            for (i in bytes.indices) {
                if ((header[i].toInt() and 0xFF) != bytes[i]) return false
            }
            return true
        }

        fun asciiAt(offset: Int, text: String): Boolean {
            if (header.size < offset + text.length) return false
            for (i in text.indices) {
                if ((header[offset + i].toInt() and 0xFF).toChar() != text[i]) return false
            }
            return true
        }

        val ext = extractExtension(fileName)

        return when {
            startsWith(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) ->
                DetectedFileType("PNG Image", "image/png", "Image", true)

            startsWith(0xFF, 0xD8, 0xFF) ->
                DetectedFileType("JPEG Image", "image/jpeg", "Image", true)

            asciiAt(0, "GIF87a") || asciiAt(0, "GIF89a") ->
                DetectedFileType("GIF Image", "image/gif", "Image", true)

            asciiAt(0, "RIFF") && asciiAt(8, "WEBP") ->
                DetectedFileType("WebP Image", "image/webp", "Image", true)

            startsWith(0x42, 0x4D) ->
                DetectedFileType("BMP Image", "image/bmp", "Image", true)

            asciiAt(0, "%PDF-") ->
                DetectedFileType("PDF Document", "application/pdf", "Document", true)

            startsWith(0x50, 0x4B, 0x03, 0x04) || startsWith(0x50, 0x4B, 0x05, 0x06) || startsWith(0x50, 0x4B, 0x07, 0x08) -> {
                when (ext) {
                    "apk" -> DetectedFileType("Android Package (APK / ZIP)", "application/vnd.android.package-archive", "Package", true)
                    "docx" -> DetectedFileType("Word Document (DOCX / ZIP)", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Document", true)
                    "xlsx" -> DetectedFileType("Excel Workbook (XLSX / ZIP)", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Document", true)
                    "pptx" -> DetectedFileType("PowerPoint Deck (PPTX / ZIP)", "application/vnd.openxmlformats-officedocument.presentationml.presentation", "Document", true)
                    "jar" -> DetectedFileType("JAR Archive (ZIP)", "application/java-archive", "Archive", true)
                    else -> DetectedFileType("ZIP Archive", "application/zip", "Archive", true)
                }
            }

            startsWith(0x1F, 0x8B) ->
                DetectedFileType("GZIP Compressed Archive", "application/gzip", "Archive", true)

            startsWith(0x7F, 0x45, 0x4C, 0x46) ->
                DetectedFileType("ELF Binary", "application/x-elf", "Binary", true)

            asciiAt(0, "SQLite format 3") ->
                DetectedFileType("SQLite 3 Database", "application/vnd.sqlite3", "Database", true)

            asciiAt(4, "ftyp") -> {
                val brand = if (header.size >= 12) String(header, 8, 4, Charsets.US_ASCII) else ""
                when {
                    brand.startsWith("heic") || brand.startsWith("heix") || brand.startsWith("mif1") ->
                        DetectedFileType("HEIF / HEIC Image", "image/heif", "Image", true)
                    brand.startsWith("M4A") ->
                        DetectedFileType("MPEG-4 Audio (M4A)", "audio/mp4", "Audio", true)
                    brand.startsWith("qt") ->
                        DetectedFileType("QuickTime Video (MOV)", "video/quicktime", "Video", true)
                    else ->
                        DetectedFileType("ISO Media / MP4", "video/mp4", "Video / Audio", true)
                }
            }

            startsWith(0x1A, 0x45, 0xDF, 0xA3) -> {
                if (ext == "webm") DetectedFileType("WebM Media (EBML)", "video/webm", "Video / Audio", true)
                else DetectedFileType("Matroska / WebM Media (EBML)", "video/x-matroska", "Video / Audio", true)
            }

            asciiAt(0, "RIFF") && asciiAt(8, "WAVE") ->
                DetectedFileType("WAV Audio", "audio/wav", "Audio", true)

            asciiAt(0, "RIFF") && asciiAt(8, "AVI ") ->
                DetectedFileType("AVI Video", "video/x-msvideo", "Video", true)

            asciiAt(0, "ID3") || (header.size >= 2 && (header[0].toInt() and 0xFF) == 0xFF && ((header[1].toInt() and 0xE0) == 0xE0)) ->
                DetectedFileType("MP3 Audio", "audio/mpeg", "Audio", true)

            asciiAt(0, "OggS") ->
                DetectedFileType("Ogg Media Container", "audio/ogg", "Audio / Video", true)

            asciiAt(0, "fLaC") ->
                DetectedFileType("FLAC Lossless Audio", "audio/flac", "Audio", true)

            startsWith(0x7B) || startsWith(0x5B) -> {
                if (isProbablyUtf8Text(header)) DetectedFileType("JSON / Text Data", "application/json", "Text", false)
                else DetectedFileType("Binary Data", fallbackMime, "Binary", false)
            }

            header.isNotEmpty() && isProbablyUtf8Text(header) -> {
                val preview = String(header, Charsets.UTF_8).trimStart()
                when {
                    preview.startsWith("<?xml", ignoreCase = true) || preview.startsWith("<svg", ignoreCase = true) ->
                        DetectedFileType("XML / SVG Document", fallbackMime ?: "application/xml", "Text", true)
                    preview.startsWith("<!doctype html", ignoreCase = true) || preview.startsWith("<html", ignoreCase = true) ->
                        DetectedFileType("HTML Document", "text/html", "Text", true)
                    else ->
                        DetectedFileType("Plain Text (UTF-8)", fallbackMime ?: "text/plain", "Text", false)
                }
            }

            else -> DetectedFileType(
                formatName = if (!fallbackMime.isNullOrBlank()) fallbackMime else "Unknown Binary",
                mimeGuess = fallbackMime,
                category = "Unknown",
                matchedBySignature = false,
            )
        }
    }

    private fun isProbablyUtf8Text(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        var controlCount = 0
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            if (v == 0) return false
            if (v < 0x20 && v != 0x09 && v != 0x0A && v != 0x0D) {
                controlCount++
            }
        }
        return controlCount * 10 <= bytes.size
    }

    fun formatDurationMs(durationMs: Long): String {
        if (durationMs <= 0L) return "Unknown"
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
        else "%d:%02d".format(minutes, seconds)
    }

    fun hexPreview(bytes: ByteArray, maxBytes: Int = 16): String {
        val count = bytes.size.coerceAtMost(maxBytes)
        if (count == 0) return ""
        return (0 until count).joinToString(" ") { "%02X".format(bytes[it].toInt() and 0xFF) }
    }
}

/**
 * Pure-Kotlin statistics tracker for the Refresh Rate Monitor tool.
 * Tracks observed Hz samples cleanly and converts Choreographer frame intervals to measured FPS.
 */
class RefreshRateStatsTracker {
    var minHz: Float? = null
        private set
    var maxHz: Float? = null
        private set
    var sampleCount: Int = 0
        private set
    private var sumHz: Double = 0.0
    var lastHz: Float? = null
        private set
    var modeSwitchCount: Int = 0
        private set
    private var lastReportedModeHz: Float? = null

    val averageHz: Float?
        get() = if (sampleCount > 0) (sumHz / sampleCount).toFloat() else null

    fun recordFrameRateSample(hz: Float) {
        if (!hz.isFinite() || hz <= 1f || hz > 480f) return
        lastHz = hz
        sampleCount++
        sumHz += hz
        minHz = minHz?.let { minOf(it, hz) } ?: hz
        maxHz = maxHz?.let { maxOf(it, hz) } ?: hz
    }

    fun recordReportedModeHz(modeHz: Float): Boolean {
        if (!modeHz.isFinite() || modeHz <= 0f) return false
        val previous = lastReportedModeHz
        lastReportedModeHz = modeHz
        if (previous != null && abs(previous - modeHz) >= 0.5f) {
            modeSwitchCount++
            return true
        }
        return false
    }

    fun reset() {
        minHz = null
        maxHz = null
        sampleCount = 0
        sumHz = 0.0
        lastHz = null
        modeSwitchCount = 0
        lastReportedModeHz = null
    }

    companion object {
        fun frameDeltaNsToHz(deltaNs: Long): Float? {
            if (deltaNs < 1_000_000L || deltaNs > 1_000_000_000L) return null
            val hz = 1_000_000_000.0 / deltaNs.toDouble()
            return if (hz in 1.0..480.0) hz.toFloat() else null
        }

        fun formatHz(hz: Float?): String {
            if (hz == null || !hz.isFinite()) return "—"
            val rounded = kotlin.math.round(hz * 10f) / 10f
            return if (abs(rounded - kotlin.math.round(rounded)) < 0.05f) {
                "${kotlin.math.round(rounded).toInt()} Hz"
            } else {
                "%.1f Hz".format(rounded)
            }
        }
    }
}
