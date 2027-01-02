package com.example

import com.example.data.logic.ApkAnalyzerLogic
import com.example.data.logic.DocumentScannerLogic
import com.example.data.logic.DocumentScannerLogic.NormalizedPoint
import com.example.data.logic.DocumentScannerLogic.NormalizedQuad
import com.example.data.logic.DocumentScannerLogic.ScanFilter
import com.example.data.logic.FileHashLogic
import com.example.data.logic.FileHashLogic.HashComparisonStatus
import com.example.data.logic.FileInspectorLogic
import com.example.data.logic.ImageConverterLogic
import com.example.data.logic.ImageConverterLogic.ConvertImageFormat
import com.example.data.logic.PdfCompressorLogic
import com.example.data.logic.PdfCompressorLogic.PdfCompressQuality
import com.example.data.logic.RefreshRateStatsTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class NewUtilityToolsLogicTest {

    // --- FileHashLogic ---

    @Test
    fun fileHash_matchesKnownVectorsForHelloWorld() {
        val data = "hello".toByteArray(Charsets.UTF_8)
        val digests = FileHashLogic.computeHashes(ByteArrayInputStream(data), data.size.toLong())
        assertEquals("5d41402abc4b2a76b9719d911017c592", digests.md5)
        assertEquals("aaf4c61ddcc5e8a2dabede0f3b482cd9aea9434d", digests.sha1)
        assertEquals("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824", digests.sha256)
        assertEquals(5L, digests.bytesProcessed)
    }

    @Test
    fun fileHash_streamsAcrossMultipleBuffers() {
        val payload = ByteArray(FileHashLogic.STREAM_BUFFER_BYTES * 3 + 17) { (it % 251).toByte() }
        var lastFraction = 0f
        val digests = FileHashLogic.computeHashes(
            input = ByteArrayInputStream(payload),
            expectedTotalBytes = payload.size.toLong(),
            onProgress = { _, f -> lastFraction = f },
        )
        assertEquals(payload.size.toLong(), digests.bytesProcessed)
        assertEquals(1f, lastFraction, 0.001f)
        assertEquals(32, digests.md5.length)
        assertEquals(40, digests.sha1.length)
        assertEquals(64, digests.sha256.length)
    }

    @Test
    fun fileHash_compareNormalizesCaseWhitespaceAndColons() {
        val digests = FileHashLogic.computeHashes(ByteArrayInputStream("hello".toByteArray()))
        val upperSpaced = "2CF2 4DBA:5FB0 A30E 26E8 3B2A C5B9 E29E 1B16 1E5C 1FA7 425E 7304 3362 938B 9824"
        val res = FileHashLogic.compareHashAgainstDigests(upperSpaced, digests)
        assertEquals(HashComparisonStatus.MATCH, res.status)
        assertEquals("SHA-256", res.matchedAlgorithm)

        val mismatch = FileHashLogic.compareHashAgainstDigests("deadbeef", digests)
        assertEquals(HashComparisonStatus.MISMATCH, mismatch.status)

        val invalid = FileHashLogic.compareHashAgainstDigests("zzzz-not-hex", digests)
        assertEquals(HashComparisonStatus.INVALID, invalid.status)

        assertEquals(HashComparisonStatus.MATCH, FileHashLogic.compareTwoHashes("AA:BB", "aa bb"))
        assertEquals(HashComparisonStatus.EMPTY, FileHashLogic.compareTwoHashes("   ", "aabb"))
    }

    // --- ApkAnalyzerLogic ---

    @Test
    fun apkAnalyzer_extractsAndSortsUniqueAbisFromZipEntries() {
        val entries = sequenceOf(
            "AndroidManifest.xml",
            "classes.dex",
            "lib/x86_64/libfoo.so",
            "lib/arm64-v8a/libfoo.so",
            "lib/arm64-v8a/libbar.so",
            "lib/armeabi-v7a/libfoo.so",
            "lib/not_a_so.txt",
        )
        assertEquals(
            listOf("arm64-v8a", "armeabi-v7a", "x86_64"),
            ApkAnalyzerLogic.extractAbisFromZipEntries(entries),
        )
    }

    @Test
    fun apkAnalyzer_formatsSha256FingerprintWithColons() {
        val fp = ApkAnalyzerLogic.formatSha256Fingerprint("test-cert".toByteArray())
        val parts = fp.split(":")
        assertEquals(32, parts.size)
        assertTrue(parts.all { it.length == 2 && it.all { ch -> ch in '0'..'9' || ch in 'A'..'F' } })
        assertEquals("Android 14", ApkAnalyzerLogic.sdkLevelName(34))
        assertEquals("API 99", ApkAnalyzerLogic.sdkLevelName(99))
    }

    // --- FileInspectorLogic ---

    @Test
    fun fileInspector_detectsMagicByteSignatures() {
        val pngHeader = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0)
        assertEquals("image/png", FileInspectorLogic.detectFileTypeByMagicBytes(pngHeader).mimeGuess)
        assertTrue(FileInspectorLogic.detectFileTypeByMagicBytes(pngHeader).matchedBySignature)

        val jpgHeader = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        assertEquals("image/jpeg", FileInspectorLogic.detectFileTypeByMagicBytes(jpgHeader).mimeGuess)

        val pdfHeader = "%PDF-1.7\n".toByteArray(Charsets.US_ASCII)
        assertEquals("application/pdf", FileInspectorLogic.detectFileTypeByMagicBytes(pdfHeader).mimeGuess)

        val zipHeader = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0, 0)
        assertEquals(
            "Android Package (APK / ZIP)",
            FileInspectorLogic.detectFileTypeByMagicBytes(zipHeader, fileName = "sample.apk").formatName,
        )
        assertEquals(
            "ZIP Archive",
            FileInspectorLogic.detectFileTypeByMagicBytes(zipHeader, fileName = "archive.zip").formatName,
        )

        val mp4Header = byteArrayOf(0, 0, 0, 0x20, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte())
        assertEquals("video/mp4", FileInspectorLogic.detectFileTypeByMagicBytes(mp4Header).mimeGuess)

        val unknownBin = byteArrayOf(0x00, 0x01, 0x02, 0x03)
        assertFalse(FileInspectorLogic.detectFileTypeByMagicBytes(unknownBin).matchedBySignature)
        assertEquals("application/octet-stream", FileInspectorLogic.detectFileTypeByMagicBytes(unknownBin, fallbackMime = "application/octet-stream").formatName)
    }

    @Test
    fun fileInspector_extractsExtensionAndFormatsDuration() {
        assertEquals("pdf", FileInspectorLogic.extractExtension("/storage/Report.PDF"))
        assertEquals("", FileInspectorLogic.extractExtension("README"))
        assertEquals("2:05", FileInspectorLogic.formatDurationMs(125_000L))
        assertEquals("1:01:01", FileInspectorLogic.formatDurationMs(3_661_000L))
        assertEquals("89 50 4E 47", FileInspectorLogic.hexPreview(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)))
    }

    // --- ImageConverterLogic ---

    @Test
    fun imageConverter_buildsFileNamesAndSizeDeltaLabels() {
        assertEquals("vacation_photo.webp", ImageConverterLogic.computeConvertedFileName("vacation photo.png", ConvertImageFormat.WEBP))
        assertEquals("shot.jpg", ImageConverterLogic.computeConvertedFileName("DCIM/shot.HEIC", ConvertImageFormat.JPEG))
        assertEquals(50f, ImageConverterLogic.computeSizeDeltaPercent(1000L, 500L), 0.01f)
        assertEquals("−50% smaller", ImageConverterLogic.formatSizeDeltaLabel(1000L, 500L))
        assertEquals("+20% larger", ImageConverterLogic.formatSizeDeltaLabel(1000L, 1200L))
        assertEquals("Same size", ImageConverterLogic.formatSizeDeltaLabel(1000L, 1000L))
    }

    // --- DocumentScannerLogic ---

    @Test
    fun documentScanner_validatesAndClampsQuadsAndColorMatrix() {
        val clamped = NormalizedQuad().updateCorner(0, NormalizedPoint(-0.5f, 1.8f))
        assertEquals(0f, clamped.topLeft.x, 0.0001f)
        assertEquals(1f, clamped.topLeft.y, 0.0001f)

        val tiny = NormalizedQuad(
            NormalizedPoint(0.5f, 0.5f),
            NormalizedPoint(0.51f, 0.5f),
            NormalizedPoint(0.51f, 0.51f),
            NormalizedPoint(0.5f, 0.51f),
        )
        assertFalse(tiny.isReasonableQuad())
        assertTrue(NormalizedQuad.DEFAULT_INSET.isReasonableQuad())

        val gray = DocumentScannerLogic.buildColorMatrixValues(ScanFilter.GRAYSCALE, 0f, 1f)
        assertEquals(20, gray.size)
        val bw = DocumentScannerLogic.buildColorMatrixValues(ScanFilter.BLACK_AND_WHITE, 0.1f, 1.2f)
        assertEquals(20, bw.size)
        assertEquals("aerokit_scan_3pages_1234.pdf", DocumentScannerLogic.buildScannedPdfFileName(3, 1234L))
    }

    // --- PdfCompressorLogic ---

    @Test
    fun pdfCompressor_neverReportsFakeSavingsWhenOutputIsLarger() {
        val smaller = PdfCompressorLogic.computeCompressionResult(1_000_000L, 400_000L)
        assertTrue(smaller.isActuallySmaller)
        assertEquals(600_000L, smaller.savedBytes)
        assertEquals(60f, smaller.reductionPercent, 0.01f)

        val larger = PdfCompressorLogic.computeCompressionResult(500_000L, 750_000L)
        assertFalse(larger.isActuallySmaller)
        assertEquals(0L, larger.savedBytes)
        assertTrue(larger.reductionPercent < 0f)

        assertEquals("invoice_2027_compressed.pdf", PdfCompressorLogic.buildCompressedFileName("invoice 2027.pdf"))
        val (w, h) = PdfCompressorLogic.computeRenderTargetSize(595, 842, PdfCompressQuality.COMPACT)
        assertTrue(w > 0 && h > 0 && maxOf(w, h) <= PdfCompressQuality.COMPACT.maxLongEdgePx)
    }

    // --- RefreshRateStatsTracker ---

    @Test
    fun refreshRate_tracksMinMaxAvgAndFiltersOutliers() {
        val tracker = RefreshRateStatsTracker()
        tracker.recordFrameRateSample(60f)
        tracker.recordFrameRateSample(90f)
        tracker.recordFrameRateSample(120f)
        tracker.recordFrameRateSample(Float.NaN)
        tracker.recordFrameRateSample(0.2f)
        tracker.recordFrameRateSample(900f)

        assertEquals(3, tracker.sampleCount)
        assertEquals(60f, tracker.minHz!!, 0.01f)
        assertEquals(120f, tracker.maxHz!!, 0.01f)
        assertEquals(90f, tracker.averageHz!!, 0.01f)

        assertFalse(tracker.recordReportedModeHz(120f))
        assertTrue(tracker.recordReportedModeHz(60f))
        assertEquals(1, tracker.modeSwitchCount)

        assertEquals(120f, RefreshRateStatsTracker.frameDeltaNsToHz(8_333_333L)!!, 0.5f)
        assertNull(RefreshRateStatsTracker.frameDeltaNsToHz(0L))
        assertEquals("120 Hz", RefreshRateStatsTracker.formatHz(120f))
        assertEquals("59.9 Hz", RefreshRateStatsTracker.formatHz(59.94f))

        tracker.reset()
        assertEquals(0, tracker.sampleCount)
        assertNull(tracker.minHz)
        assertEquals(0, tracker.modeSwitchCount)
    }
}
