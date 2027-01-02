package com.example.media

import com.example.data.AeroMimeTypes
import java.util.Locale

enum class AudioOutputFormat(
    val id: String,
    val label: String,
    val extension: String,
    val mimeType: String,
    val baseDescription: String,
) {
    M4A(
        id = "m4a",
        label = "M4A",
        extension = "m4a",
        mimeType = AeroMimeTypes.AUDIO_MP4,
        baseDescription = "AAC audio in an MP4 container. Widely supported across Android, iOS, and desktop players.",
    ),
    AAC(
        id = "aac",
        label = "AAC",
        extension = "aac",
        mimeType = AeroMimeTypes.AUDIO_AAC,
        baseDescription = "Raw ADTS AAC audio stream. Lightweight format with direct framing when the source is AAC.",
    ),
    MP3(
        id = "mp3",
        label = "MP3",
        extension = "mp3",
        mimeType = AeroMimeTypes.AUDIO_MPEG,
        baseDescription = "Direct stream copy only for MP3 audio tracks. Standard Android has no built-in MP3 encoder.",
    ),
    THREE_GP(
        id = "3gp",
        label = "3GP",
        extension = "3gp",
        mimeType = AeroMimeTypes.AUDIO_3GPP,
        baseDescription = "Compact 3GPP container for AMR-NB, AMR-WB, or compatible AAC audio streams.",
    ),
}

enum class FormatAvailability {
    LOSSLESS_COPY,
    TRANSCODE_AAC,
    UNSUPPORTED,
}

data class AudioTrackInfo(
    val trackIndex: Int,
    val mime: String,
    val sampleRateHz: Int,
    val channelCount: Int,
    val bitrateBps: Int,
    val durationUs: Long,
    val aacProfile: Int? = null,
    val csd0: ByteArray? = null,
) {
    val shortCodecLabel: String
        get() = VideoToAudioLogic.codecDisplayName(mime)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioTrackInfo) return false
        return trackIndex == other.trackIndex &&
            mime == other.mime &&
            sampleRateHz == other.sampleRateHz &&
            channelCount == other.channelCount &&
            bitrateBps == other.bitrateBps &&
            durationUs == other.durationUs &&
            aacProfile == other.aacProfile &&
            (csd0?.contentEquals(other.csd0) ?: (other.csd0 == null))
    }

    override fun hashCode(): Int {
        var result = trackIndex
        result = 31 * result + mime.hashCode()
        result = 31 * result + sampleRateHz
        result = 31 * result + channelCount
        result = 31 * result + bitrateBps
        result = 31 * result + durationUs.hashCode()
        result = 31 * result + (aacProfile ?: 0)
        result = 31 * result + (csd0?.contentHashCode() ?: 0)
        return result
    }
}

data class FormatEvaluation(
    val format: AudioOutputFormat,
    val availability: FormatAvailability,
    val isAvailable: Boolean,
    val modeBadge: String,
    val detail: String,
)

data class AacAdtsConfig(
    val audioObjectType: Int,
    val samplingFrequencyIndex: Int,
    val channelConfiguration: Int,
)

sealed interface ExtractionError {
    data object NoVideoSelected : ExtractionError
    data object NoAudioTrack : ExtractionError
    data object UnsupportedCodec : ExtractionError
    data class UnsupportedFormat(val formatLabel: String, val reason: String) : ExtractionError
    data object InvalidOrCorrupted : ExtractionError
    data object InsufficientStorage : ExtractionError
    data object AccessDenied : ExtractionError
    data object Cancelled : ExtractionError
    data class Unexpected(val detail: String?) : ExtractionError
}

object VideoToAudioLogic {
    const val MIME_AAC = "audio/mp4a-latm"
    const val MIME_MP3 = "audio/mpeg"
    const val MIME_AMR_NB = "audio/3gpp"
    const val MIME_AMR_WB = "audio/amr-wb"

    private val ILLEGAL_FILE_CHARS = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+")
    private val SAMPLE_RATES_HZ = intArrayOf(
        96_000, 88_200, 64_000, 48_000, 44_100, 32_000,
        24_000, 22_050, 16_000, 12_000, 11_025, 8_000, 7_350,
    )

    fun codecDisplayName(mime: String): String = when (mime.lowercase(Locale.US)) {
        MIME_AAC, "audio/aac" -> "AAC"
        MIME_MP3 -> "MP3"
        "audio/opus" -> "Opus"
        "audio/vorbis" -> "Vorbis"
        "audio/flac" -> "FLAC"
        MIME_AMR_NB -> "AMR-NB"
        MIME_AMR_WB -> "AMR-WB"
        "audio/raw" -> "PCM"
        "audio/ac3" -> "AC-3"
        "audio/eac3" -> "E-AC-3"
        else -> mime.substringAfter('/').uppercase(Locale.US).ifBlank { "Unknown" }
    }

    fun isAacMime(mime: String): Boolean {
        val m = mime.lowercase(Locale.US)
        return m == MIME_AAC || m == "audio/aac"
    }

    fun isMp3Mime(mime: String): Boolean = mime.equals(MIME_MP3, ignoreCase = true)

    fun isAmrMime(mime: String): Boolean {
        val m = mime.lowercase(Locale.US)
        return m == MIME_AMR_NB || m == MIME_AMR_WB
    }

    fun evaluateFormats(
        track: AudioTrackInfo?,
        hasAacEncoder: Boolean,
        hasMp3Encoder: Boolean,
        supports3gpMuxer: Boolean = true,
    ): List<FormatEvaluation> {
        if (track == null) {
            return AudioOutputFormat.entries.map { fmt ->
                FormatEvaluation(
                    format = fmt,
                    availability = FormatAvailability.UNSUPPORTED,
                    isAvailable = false,
                    modeBadge = "UNAVAILABLE",
                    detail = fmt.baseDescription,
                )
            }
        }
        val mime = track.mime.lowercase(Locale.US)
        val sourceIsAac = isAacMime(mime)
        val sourceIsMp3 = isMp3Mime(mime)
        val sourceIsAmr = isAmrMime(mime)

        return AudioOutputFormat.entries.map { fmt ->
            when (fmt) {
                AudioOutputFormat.M4A -> when {
                    sourceIsAac -> FormatEvaluation(
                        format = fmt,
                        availability = FormatAvailability.LOSSLESS_COPY,
                        isAvailable = true,
                        modeBadge = "LOSSLESS",
                        detail = "Direct stream copy into M4A container. Preserves original AAC audio without re-encoding.",
                    )
                    hasAacEncoder -> FormatEvaluation(
                        format = fmt,
                        availability = FormatAvailability.TRANSCODE_AAC,
                        isAvailable = true,
                        modeBadge = "RE-ENCODE",
                        detail = "Source is ${track.shortCodecLabel}. Will re-encode to AAC inside M4A (not a lossless copy).",
                    )
                    else -> FormatEvaluation(
                        format = fmt,
                        availability = FormatAvailability.UNSUPPORTED,
                        isAvailable = false,
                        modeBadge = "UNSUPPORTED",
                        detail = "Device has no AAC encoder available to transcode ${track.shortCodecLabel} into M4A.",
                    )
                }

                AudioOutputFormat.AAC -> {
                    val hasValidAdtsConfig = resolveAacConfig(track) != null
                    when {
                        sourceIsAac && hasValidAdtsConfig -> FormatEvaluation(
                            format = fmt,
                            availability = FormatAvailability.LOSSLESS_COPY,
                            isAvailable = true,
                            modeBadge = "LOSSLESS",
                            detail = "Direct stream copy with ADTS framing. Preserves original AAC audio without re-encoding.",
                        )
                        hasAacEncoder -> FormatEvaluation(
                            format = fmt,
                            availability = FormatAvailability.TRANSCODE_AAC,
                            isAvailable = true,
                            modeBadge = "RE-ENCODE",
                            detail = if (sourceIsAac) {
                                "Source AAC metadata lacks ADTS header parameters; will re-encode to standard AAC."
                            } else {
                                "Source is ${track.shortCodecLabel}. Will re-encode to AAC with ADTS headers (not lossless)."
                            },
                        )
                        else -> FormatEvaluation(
                            format = fmt,
                            availability = FormatAvailability.UNSUPPORTED,
                            isAvailable = false,
                            modeBadge = "UNSUPPORTED",
                            detail = "Unable to produce a valid ADTS AAC stream on this device.",
                        )
                    }
                }

                AudioOutputFormat.MP3 -> when {
                    sourceIsMp3 -> FormatEvaluation(
                        format = fmt,
                        availability = FormatAvailability.LOSSLESS_COPY,
                        isAvailable = true,
                        modeBadge = "LOSSLESS",
                        detail = "Direct MP3 stream copy. Preserves the original MPEG audio track without re-encoding.",
                    )
                    hasMp3Encoder -> FormatEvaluation(
                        format = fmt,
                        availability = FormatAvailability.UNSUPPORTED,
                        isAvailable = false,
                        modeBadge = "COPY ONLY",
                        detail = "Direct MP3 extraction is only enabled for MP3 source tracks; transcoding to MP3 is not supported here.",
                    )
                    else -> FormatEvaluation(
                        format = fmt,
                        availability = FormatAvailability.UNSUPPORTED,
                        isAvailable = false,
                        modeBadge = "UNSUPPORTED",
                        detail = "Source is ${track.shortCodecLabel}. Android has no built-in MP3 encoder, so MP3 output is unavailable without renaming extensions.",
                    )
                }

                AudioOutputFormat.THREE_GP -> when {
                    !supports3gpMuxer -> FormatEvaluation(
                        format = fmt,
                        availability = FormatAvailability.UNSUPPORTED,
                        isAvailable = false,
                        modeBadge = "API 26+",
                        detail = "3GP container muxing requires Android 8.0 (API 26) or newer.",
                    )
                    sourceIsAmr -> FormatEvaluation(
                        format = fmt,
                        availability = FormatAvailability.LOSSLESS_COPY,
                        isAvailable = true,
                        modeBadge = "LOSSLESS",
                        detail = "Direct stream copy into 3GP container. Preserves original ${track.shortCodecLabel} audio.",
                    )
                    sourceIsAac -> FormatEvaluation(
                        format = fmt,
                        availability = FormatAvailability.LOSSLESS_COPY,
                        isAvailable = true,
                        modeBadge = "LOSSLESS",
                        detail = "Direct stream copy of AAC audio into a 3GP container (compatibility varies on older players).",
                    )
                    else -> FormatEvaluation(
                        format = fmt,
                        availability = FormatAvailability.UNSUPPORTED,
                        isAvailable = false,
                        modeBadge = "UNSUPPORTED",
                        detail = "3GP supports direct copy of AMR-NB, AMR-WB, or AAC tracks. Source is ${track.shortCodecLabel}.",
                    )
                }
            }
        }
    }

    fun pickBestOutputFormat(
        evaluations: List<FormatEvaluation>,
        preferred: AudioOutputFormat,
    ): AudioOutputFormat {
        val preferredEval = evaluations.firstOrNull { it.format == preferred }
        if (preferredEval?.isAvailable == true) return preferred
        return evaluations.firstOrNull { it.availability == FormatAvailability.LOSSLESS_COPY }?.format
            ?: evaluations.firstOrNull { it.isAvailable }?.format
            ?: AudioOutputFormat.M4A
    }

    fun resolveAacConfig(track: AudioTrackInfo): AacAdtsConfig? {
        val fromCsd = track.csd0?.let(::parseAacAudioSpecificConfig)
        if (fromCsd != null) return fromCsd
        val srIdx = samplingFrequencyIndex(track.sampleRateHz)
        if (srIdx < 0) return null
        val channelCfg = track.channelCount
        if (channelCfg !in 1..7) return null
        val profile = (track.aacProfile ?: 2).coerceIn(1, 4)
        return AacAdtsConfig(
            audioObjectType = profile,
            samplingFrequencyIndex = srIdx,
            channelConfiguration = channelCfg,
        )
    }

    fun samplingFrequencyIndex(sampleRateHz: Int): Int {
        for (i in SAMPLE_RATES_HZ.indices) {
            if (SAMPLE_RATES_HZ[i] == sampleRateHz) return i
        }
        return -1
    }

    /**
     * Parses an ISO/IEC 14496-3 AudioSpecificConfig (csd-0) for ADTS framing.
     */
    fun parseAacAudioSpecificConfig(csd0: ByteArray): AacAdtsConfig? {
        if (csd0.size < 2) return null
        val b0 = csd0[0].toInt() and 0xFF
        val b1 = csd0[1].toInt() and 0xFF
        val audioObjectType = (b0 shr 3) and 0x1F
        val freqIndex = ((b0 and 0x07) shl 1) or ((b1 shr 7) and 0x01)
        val channelConfig = (b1 shr 3) and 0x0F
        if (audioObjectType !in 1..4) return null
        if (freqIndex !in 0..12) return null
        if (channelConfig !in 1..7) return null
        return AacAdtsConfig(
            audioObjectType = audioObjectType,
            samplingFrequencyIndex = freqIndex,
            channelConfiguration = channelConfig,
        )
    }

    /**
     * Builds a valid 7-byte ADTS header (no CRC) for a single raw AAC access unit.
     */
    fun buildAdtsHeader(
        frameSize: Int,
        config: AacAdtsConfig,
    ): ByteArray {
        val safeFrameSize = frameSize.coerceAtLeast(0)
        val packetLen = safeFrameSize + 7
        val profile = (config.audioObjectType - 1).coerceIn(0, 3)
        val freqIdx = config.samplingFrequencyIndex.coerceIn(0, 12)
        val chanCfg = config.channelConfiguration.coerceIn(1, 7)

        return byteArrayOf(
            0xFF.toByte(),
            0xF9.toByte(),
            (((profile shl 6) or (freqIdx shl 2) or (chanCfg shr 2)) and 0xFF).toByte(),
            ((((chanCfg and 0x03) shl 6) or ((packetLen shr 11) and 0x03)) and 0xFF).toByte(),
            (((packetLen shr 3) and 0xFF)).toByte(),
            ((((packetLen and 0x07) shl 5) or 0x1F) and 0xFF).toByte(),
            0xFC.toByte(),
        )
    }

    fun hasAdtsSyncWord(buffer: ByteArray, length: Int): Boolean {
        if (length < 7 || buffer.size < 2) return false
        val b0 = buffer[0].toInt() and 0xFF
        val b1 = buffer[1].toInt() and 0xFF
        return b0 == 0xFF && (b1 and 0xF0) == 0xF0
    }

    private val WHITESPACE_REGEX = Regex("\\s+")

    fun sanitizeBaseFileName(raw: String?): String {
        if (raw.isNullOrBlank()) return "extracted_audio"
        val trimmed = raw.trim()
        val withoutExt = trimmed.substringBeforeLast('.', missingDelimiterValue = trimmed)
        val cleaned = withoutExt
            .replace(ILLEGAL_FILE_CHARS, "_")
            .replace(WHITESPACE_REGEX, "_")
            .trim('_', '.', ' ')
            .take(64)
            .trimEnd('_', '.')
        return cleaned.ifBlank { "extracted_audio" }
    }

    fun buildUniqueFileName(
        baseName: String,
        extension: String,
        existingNamesLower: Set<String>,
    ): String {
        val safeBase = sanitizeBaseFileName(baseName)
        val safeExt = extension.trim().trimStart('.').lowercase(Locale.US).ifBlank { "m4a" }
        var candidate = "$safeBase.$safeExt"
        if (candidate.lowercase(Locale.US) !in existingNamesLower) return candidate
        var counter = 1
        while (counter < 10_000) {
            candidate = "${safeBase}_$counter.$safeExt"
            if (candidate.lowercase(Locale.US) !in existingNamesLower) return candidate
            counter++
        }
        return "${safeBase}_${System.currentTimeMillis()}.$safeExt"
    }

    fun estimateProgress(sampleTimeUs: Long, durationUs: Long): Float {
        if (durationUs <= 0L) return 0f
        return (sampleTimeUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 0.99f)
    }

    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun mapErrorToMessage(error: ExtractionError): String = when (error) {
        ExtractionError.NoVideoSelected -> "Please select a video file first."
        ExtractionError.NoAudioTrack -> "This video does not contain an audio track."
        ExtractionError.UnsupportedCodec -> "The audio codec inside this video is not supported by this device."
        is ExtractionError.UnsupportedFormat -> "${error.formatLabel} is unavailable: ${error.reason}"
        ExtractionError.InvalidOrCorrupted -> "This file could not be read. It may be corrupted or an unsupported container."
        ExtractionError.InsufficientStorage -> "Not enough free storage space to save the extracted audio."
        ExtractionError.AccessDenied -> "Unable to access the selected video. Please choose it again."
        ExtractionError.Cancelled -> "Audio extraction was cancelled."
        is ExtractionError.Unexpected -> error.detail?.takeIf { it.isNotBlank() }
            ?: "An unexpected error occurred while extracting audio."
    }
}
