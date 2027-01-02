package com.example.data.logic

import kotlin.math.roundToInt

/**
 * Pure-Kotlin helpers for the Image Format Converter tool.
 */
object ImageConverterLogic {

    enum class ConvertImageFormat(
        val label: String,
        val extension: String,
        val mimeType: String,
        val supportsQuality: Boolean,
        val supportsAlpha: Boolean,
    ) {
        JPEG("JPEG", "jpg", "image/jpeg", supportsQuality = true, supportsAlpha = false),
        PNG("PNG", "png", "image/png", supportsQuality = false, supportsAlpha = true),
        WEBP("WebP", "webp", "image/webp", supportsQuality = true, supportsAlpha = true),
    }

    fun computeConvertedFileName(
        originalName: String,
        targetFormat: ConvertImageFormat,
    ): String {
        val base = originalName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .substringBeforeLast('.')
            .ifBlank { "aerokit_image" }
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return "${base}.${targetFormat.extension}"
    }

    /**
     * Positive percentage means size reduction (e.g., 40.0 = 40% smaller).
     * Negative percentage means output grew larger (e.g., -15.0 = 15% larger).
     */
    fun computeSizeDeltaPercent(originalBytes: Long, convertedBytes: Long): Float {
        if (originalBytes <= 0L) return 0f
        return ((originalBytes - convertedBytes).toFloat() / originalBytes.toFloat()) * 100f
    }

    fun formatSizeDeltaLabel(originalBytes: Long, convertedBytes: Long): String {
        if (originalBytes <= 0L) return "—"
        val delta = computeSizeDeltaPercent(originalBytes, convertedBytes)
        val absRounded = kotlin.math.abs(delta).roundToInt()
        return when {
            convertedBytes < originalBytes -> "−$absRounded% smaller"
            convertedBytes > originalBytes -> "+$absRounded% larger"
            else -> "Same size"
        }
    }
}

/**
 * Pure-Kotlin helpers for the Document Scanner tool.
 */
object DocumentScannerLogic {

    enum class ScanFilter(val label: String) {
        ORIGINAL("Original"),
        GRAYSCALE("Grayscale"),
        BLACK_AND_WHITE("B&W"),
    }

    data class NormalizedPoint(val x: Float, val y: Float) {
        fun clamped(): NormalizedPoint = NormalizedPoint(
            x = x.coerceIn(0f, 1f),
            y = y.coerceIn(0f, 1f),
        )
    }

    /**
     * Ordered corners: topLeft, topRight, bottomRight, bottomLeft in [0f..1f] image coordinates.
     */
    data class NormalizedQuad(
        val topLeft: NormalizedPoint = NormalizedPoint(0.05f, 0.05f),
        val topRight: NormalizedPoint = NormalizedPoint(0.95f, 0.05f),
        val bottomRight: NormalizedPoint = NormalizedPoint(0.95f, 0.95f),
        val bottomLeft: NormalizedPoint = NormalizedPoint(0.05f, 0.95f),
    ) {
        fun clamped(): NormalizedQuad = NormalizedQuad(
            topLeft = topLeft.clamped(),
            topRight = topRight.clamped(),
            bottomRight = bottomRight.clamped(),
            bottomLeft = bottomLeft.clamped(),
        )

        fun isReasonableQuad(): Boolean {
            val minSpan = 0.08f
            val topWidth = topRight.x - topLeft.x
            val bottomWidth = bottomRight.x - bottomLeft.x
            val leftHeight = bottomLeft.y - topLeft.y
            val rightHeight = bottomRight.y - topRight.y
            return topWidth >= minSpan && bottomWidth >= minSpan &&
                leftHeight >= minSpan && rightHeight >= minSpan
        }

        fun updateCorner(index: Int, point: NormalizedPoint): NormalizedQuad {
            val p = point.clamped()
            return when (index) {
                0 -> copy(topLeft = p)
                1 -> copy(topRight = p)
                2 -> copy(bottomRight = p)
                3 -> copy(bottomLeft = p)
                else -> this
            }
        }

        fun asList(): List<NormalizedPoint> = listOf(topLeft, topRight, bottomRight, bottomLeft)

        companion object {
            val FULL = NormalizedQuad(
                topLeft = NormalizedPoint(0f, 0f),
                topRight = NormalizedPoint(1f, 0f),
                bottomRight = NormalizedPoint(1f, 1f),
                bottomLeft = NormalizedPoint(0f, 1f),
            )
            val DEFAULT_INSET = NormalizedQuad()
        }
    }

    /**
     * Computes a 4x5 Android ColorMatrix array for scan filter, brightness [-0.5..0.5], and contrast [0.5..2.0].
     */
    fun buildColorMatrixValues(
        filter: ScanFilter,
        brightness: Float,
        contrast: Float,
    ): FloatArray {
        val c = contrast.coerceIn(0.5f, 2.0f)
        val b = brightness.coerceIn(-0.5f, 0.5f) * 255f
        val t = (1f - c) * 128f + b

        return when (filter) {
            ScanFilter.ORIGINAL -> floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f,
            )
            ScanFilter.GRAYSCALE -> {
                val r = 0.299f * c
                val g = 0.587f * c
                val bl = 0.114f * c
                floatArrayOf(
                    r, g, bl, 0f, t,
                    r, g, bl, 0f, t,
                    r, g, bl, 0f, t,
                    0f, 0f, 0f, 1f, 0f,
                )
            }
            ScanFilter.BLACK_AND_WHITE -> {
                // High-contrast document threshold curve applied via ColorMatrix luminance weights
                val boost = (c * 2.4f).coerceIn(1.5f, 4.5f)
                val offset = (1f - boost) * 138f + b * 1.4f
                val r = 0.299f * boost
                val g = 0.587f * boost
                val bl = 0.114f * boost
                floatArrayOf(
                    r, g, bl, 0f, offset,
                    r, g, bl, 0f, offset,
                    r, g, bl, 0f, offset,
                    0f, 0f, 0f, 1f, 0f,
                )
            }
        }
    }

    /**
     * Heuristic document edge-bound finder operating on a downsampled luminance grid [width x height].
     * Returns an inset fallback quad when no clear bright-page boundary stands out.
     */
    fun detectDocumentBoundsFromLuminance(
        luminance: IntArray,
        width: Int,
        height: Int,
    ): NormalizedQuad {
        if (width < 12 || height < 12 || luminance.size < width * height) {
            return NormalizedQuad.DEFAULT_INSET
        }
        var sum = 0L
        for (i in 0 until width * height) sum += luminance[i]
        val avg = (sum / (width * height)).toInt()
        val threshold = (avg + 14).coerceIn(70, 225)

        val rowHits = IntArray(height)
        val colHits = IntArray(width)
        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                if (luminance[rowOffset + x] >= threshold) {
                    rowHits[y]++
                    colHits[x]++
                }
            }
        }
        val minRowHits = (width * 0.30f).toInt().coerceAtLeast(3)
        val minColHits = (height * 0.30f).toInt().coerceAtLeast(3)

        val top = rowHits.indexOfFirst { it >= minRowHits }
        val bottom = rowHits.indexOfLast { it >= minRowHits }
        val left = colHits.indexOfFirst { it >= minColHits }
        val right = colHits.indexOfLast { it >= minColHits }

        if (top < 0 || bottom <= top || left < 0 || right <= left) {
            return NormalizedQuad.DEFAULT_INSET
        }

        val lNorm = (left.toFloat() / (width - 1)).coerceIn(0f, 0.35f)
        val rNorm = (right.toFloat() / (width - 1)).coerceIn(0.65f, 1f)
        val tNorm = (top.toFloat() / (height - 1)).coerceIn(0f, 0.35f)
        val bNorm = (bottom.toFloat() / (height - 1)).coerceIn(0.65f, 1f)

        val candidate = NormalizedQuad(
            topLeft = NormalizedPoint(lNorm, tNorm),
            topRight = NormalizedPoint(rNorm, tNorm),
            bottomRight = NormalizedPoint(rNorm, bNorm),
            bottomLeft = NormalizedPoint(lNorm, bNorm),
        )
        return if (candidate.isReasonableQuad()) candidate else NormalizedQuad.DEFAULT_INSET
    }

    fun buildScannedPdfFileName(pageCount: Int, timestampSuffix: Long): String {
        val label = if (pageCount == 1) "1page" else "${pageCount}pages"
        return "aerokit_scan_${label}_${timestampSuffix}.pdf"
    }
}

/**
 * Pure-Kotlin helpers for the PDF Compressor tool.
 * Enforces honest savings reporting — never claims reduction if output >= input.
 */
object PdfCompressorLogic {

    enum class PdfCompressQuality(
        val label: String,
        val subtitle: String,
        val jpegQuality: Int,
        val scaleFactor: Float,
        val maxLongEdgePx: Int,
    ) {
        HIGH("High", "Sharp text · 80% JPEG", jpegQuality = 80, scaleFactor = 1.6f, maxLongEdgePx = 2200),
        BALANCED("Balanced", "Recommended · 60% JPEG", jpegQuality = 60, scaleFactor = 1.25f, maxLongEdgePx = 1650),
        COMPACT("Compact", "Smallest file · 40% JPEG", jpegQuality = 40, scaleFactor = 1.0f, maxLongEdgePx = 1280),
    }

    data class CompressionResult(
        val originalBytes: Long,
        val compressedBytes: Long,
        val isActuallySmaller: Boolean,
        val savedBytes: Long,
        val reductionPercent: Float,
    )

    fun computeCompressionResult(originalBytes: Long, compressedBytes: Long): CompressionResult {
        val safeOriginal = originalBytes.coerceAtLeast(0L)
        val safeCompressed = compressedBytes.coerceAtLeast(0L)
        val smaller = safeOriginal > 0L && safeCompressed < safeOriginal
        val saved = if (smaller) safeOriginal - safeCompressed else 0L
        val pct = if (safeOriginal > 0L) {
            ((safeOriginal - safeCompressed).toFloat() / safeOriginal.toFloat()) * 100f
        } else {
            0f
        }
        return CompressionResult(
            originalBytes = safeOriginal,
            compressedBytes = safeCompressed,
            isActuallySmaller = smaller,
            savedBytes = saved,
            reductionPercent = pct,
        )
    }

    fun buildCompressedFileName(originalName: String): String {
        val base = originalName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .substringBeforeLast('.')
            .ifBlank { "document" }
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return "${base}_compressed.pdf"
    }

    fun computeRenderTargetSize(
        pageWidthPt: Int,
        pageHeightPt: Int,
        quality: PdfCompressQuality,
    ): Pair<Int, Int> {
        val safeW = pageWidthPt.coerceAtLeast(1)
        val safeH = pageHeightPt.coerceAtLeast(1)
        var targetW = (safeW * quality.scaleFactor).roundToInt().coerceAtLeast(1)
        var targetH = (safeH * quality.scaleFactor).roundToInt().coerceAtLeast(1)
        val longEdge = maxOf(targetW, targetH)
        if (longEdge > quality.maxLongEdgePx) {
            val down = quality.maxLongEdgePx.toFloat() / longEdge.toFloat()
            targetW = (targetW * down).roundToInt().coerceAtLeast(1)
            targetH = (targetH * down).roundToInt().coerceAtLeast(1)
        }
        return targetW to targetH
    }
}
