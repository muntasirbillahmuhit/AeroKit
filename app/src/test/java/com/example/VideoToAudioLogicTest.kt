package com.example

import com.example.media.AudioOutputFormat
import com.example.media.AudioTrackInfo
import com.example.media.ExtractionError
import com.example.media.FormatAvailability
import com.example.media.VideoToAudioLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoToAudioLogicTest {

    private fun aacTrack(
        sampleRateHz: Int = 48_000,
        channels: Int = 2,
        csd0: ByteArray? = byteArrayOf(0x11.toByte(), 0x90.toByte()), // AAC-LC, 48kHz, stereo
    ) = AudioTrackInfo(
        trackIndex = 1,
        mime = VideoToAudioLogic.MIME_AAC,
        sampleRateHz = sampleRateHz,
        channelCount = channels,
        bitrateBps = 128_000,
        durationUs = 120_000_000L,
        aacProfile = 2,
        csd0 = csd0,
    )

    private fun opusTrack() = AudioTrackInfo(
        trackIndex = 1,
        mime = "audio/opus",
        sampleRateHz = 48_000,
        channelCount = 2,
        bitrateBps = 96_000,
        durationUs = 60_000_000L,
    )

    private fun mp3Track() = AudioTrackInfo(
        trackIndex = 1,
        mime = VideoToAudioLogic.MIME_MP3,
        sampleRateHz = 44_100,
        channelCount = 2,
        bitrateBps = 192_000,
        durationUs = 90_000_000L,
    )

    private fun amrNbTrack() = AudioTrackInfo(
        trackIndex = 1,
        mime = VideoToAudioLogic.MIME_AMR_NB,
        sampleRateHz = 8_000,
        channelCount = 1,
        bitrateBps = 12_200,
        durationUs = 30_000_000L,
    )

    @Test
    fun aacSourceEvaluatesLosslessForM4aAacAnd3gpAndUnsupportedForMp3() {
        val evals = VideoToAudioLogic.evaluateFormats(
            track = aacTrack(),
            hasAacEncoder = true,
            hasMp3Encoder = false,
        )
        val byFmt = evals.associateBy { it.format }

        assertEquals(FormatAvailability.LOSSLESS_COPY, byFmt[AudioOutputFormat.M4A]?.availability)
        assertTrue(byFmt[AudioOutputFormat.M4A]!!.isAvailable)

        assertEquals(FormatAvailability.LOSSLESS_COPY, byFmt[AudioOutputFormat.AAC]?.availability)
        assertTrue(byFmt[AudioOutputFormat.AAC]!!.isAvailable)

        assertEquals(FormatAvailability.LOSSLESS_COPY, byFmt[AudioOutputFormat.THREE_GP]?.availability)
        assertTrue(byFmt[AudioOutputFormat.THREE_GP]!!.isAvailable)

        // Never fake MP3 output when Android has no MP3 encoder and source isn't MP3.
        assertEquals(FormatAvailability.UNSUPPORTED, byFmt[AudioOutputFormat.MP3]?.availability)
        assertFalse(byFmt[AudioOutputFormat.MP3]!!.isAvailable)
    }

    @Test
    fun opusSourceMarksM4aAndAacAsReEncodeNotLossless() {
        val evals = VideoToAudioLogic.evaluateFormats(
            track = opusTrack(),
            hasAacEncoder = true,
            hasMp3Encoder = false,
        )
        val byFmt = evals.associateBy { it.format }

        assertEquals(FormatAvailability.TRANSCODE_AAC, byFmt[AudioOutputFormat.M4A]?.availability)
        assertEquals("RE-ENCODE", byFmt[AudioOutputFormat.M4A]?.modeBadge)
        assertTrue(byFmt[AudioOutputFormat.M4A]!!.detail.contains("not a lossless copy"))

        assertEquals(FormatAvailability.TRANSCODE_AAC, byFmt[AudioOutputFormat.AAC]?.availability)
        assertFalse(byFmt[AudioOutputFormat.MP3]!!.isAvailable)
        assertFalse(byFmt[AudioOutputFormat.THREE_GP]!!.isAvailable)
    }

    @Test
    fun mp3SourceEnablesDirectLosslessMp3Copy() {
        val evals = VideoToAudioLogic.evaluateFormats(
            track = mp3Track(),
            hasAacEncoder = true,
            hasMp3Encoder = false,
        )
        val byFmt = evals.associateBy { it.format }
        assertEquals(FormatAvailability.LOSSLESS_COPY, byFmt[AudioOutputFormat.MP3]?.availability)
        assertTrue(byFmt[AudioOutputFormat.MP3]!!.isAvailable)
        assertEquals(FormatAvailability.TRANSCODE_AAC, byFmt[AudioOutputFormat.M4A]?.availability)
    }

    @Test
    fun amrSourceSupportsLossless3gpAndFallsBackProperly() {
        val evals = VideoToAudioLogic.evaluateFormats(
            track = amrNbTrack(),
            hasAacEncoder = false,
            hasMp3Encoder = false,
        )
        val byFmt = evals.associateBy { it.format }
        assertEquals(FormatAvailability.LOSSLESS_COPY, byFmt[AudioOutputFormat.THREE_GP]?.availability)
        assertFalse(byFmt[AudioOutputFormat.M4A]!!.isAvailable)
        assertFalse(byFmt[AudioOutputFormat.AAC]!!.isAvailable)
        assertEquals(
            AudioOutputFormat.THREE_GP,
            VideoToAudioLogic.pickBestOutputFormat(evals, AudioOutputFormat.M4A),
        )
    }

    @Test
    fun threeGpUnsupportedWhenMuxerUnavailable() {
        val evals = VideoToAudioLogic.evaluateFormats(
            track = amrNbTrack(),
            hasAacEncoder = true,
            hasMp3Encoder = false,
            supports3gpMuxer = false,
        )
        val threeGp = evals.first { it.format == AudioOutputFormat.THREE_GP }
        assertFalse(threeGp.isAvailable)
        assertEquals(FormatAvailability.UNSUPPORTED, threeGp.availability)
    }

    @Test
    fun noAudioTrackMarksAllFormatsUnavailable() {
        val evals = VideoToAudioLogic.evaluateFormats(
            track = null,
            hasAacEncoder = true,
            hasMp3Encoder = false,
        )
        assertTrue(evals.all { !it.isAvailable })
    }

    @Test
    fun parseAacAudioSpecificConfigAndBuildValidAdtsHeader() {
        val cfg = VideoToAudioLogic.parseAacAudioSpecificConfig(byteArrayOf(0x11.toByte(), 0x90.toByte()))
        assertNotNull(cfg)
        assertEquals(2, cfg!!.audioObjectType) // AAC-LC
        assertEquals(3, cfg.samplingFrequencyIndex) // 48000 Hz
        assertEquals(2, cfg.channelConfiguration) // Stereo

        val payloadLen = 250
        val header = VideoToAudioLogic.buildAdtsHeader(payloadLen, cfg)
        assertEquals(7, header.size)
        assertTrue(VideoToAudioLogic.hasAdtsSyncWord(header, header.size))
        val encodedPacketLen = ((header[3].toInt() and 0x03) shl 11) or
            ((header[4].toInt() and 0xFF) shl 3) or
            ((header[5].toInt() and 0xE0) shr 5)
        assertEquals(payloadLen + 7, encodedPacketLen)

        assertNull(VideoToAudioLogic.parseAacAudioSpecificConfig(byteArrayOf(0x00)))
    }

    @Test
    fun sanitizeAndDeduplicateOutputFileNames() {
        assertEquals("my_vacation_clip", VideoToAudioLogic.sanitizeBaseFileName("my:vacation/clip?.mp4"))
        assertEquals("extracted_audio", VideoToAudioLogic.sanitizeBaseFileName("   .mp4"))

        val existing = setOf("clip.m4a", "clip_1.m4a")
        assertEquals("clip_2.m4a", VideoToAudioLogic.buildUniqueFileName("clip.mp4", "m4a", existing))
        assertEquals("other.aac", VideoToAudioLogic.buildUniqueFileName("other.mov", ".AAC", existing))
    }

    @Test
    fun estimateProgressAndFormatDurationAreBounded() {
        assertEquals(0f, VideoToAudioLogic.estimateProgress(500L, 0L), 0.0001f)
        assertEquals(0f, VideoToAudioLogic.estimateProgress(-10L, 1000L), 0.0001f)
        assertEquals(0.5f, VideoToAudioLogic.estimateProgress(500L, 1000L), 0.0001f)
        assertEquals(0.99f, VideoToAudioLogic.estimateProgress(1500L, 1000L), 0.0001f)

        assertEquals("00:00", VideoToAudioLogic.formatDuration(-500L))
        assertEquals("02:05", VideoToAudioLogic.formatDuration(125_000L))
        assertEquals("1:01:05", VideoToAudioLogic.formatDuration(3_665_000L))
    }

    @Test
    fun errorMessagesAreReadableAndNonEmpty() {
        val errors = listOf(
            ExtractionError.NoVideoSelected,
            ExtractionError.NoAudioTrack,
            ExtractionError.UnsupportedCodec,
            ExtractionError.UnsupportedFormat("MP3", "No encoder"),
            ExtractionError.InvalidOrCorrupted,
            ExtractionError.InsufficientStorage,
            ExtractionError.AccessDenied,
            ExtractionError.Cancelled,
            ExtractionError.Unexpected("boom"),
        )
        errors.forEach { err ->
            assertTrue(VideoToAudioLogic.mapErrorToMessage(err).isNotBlank())
        }
    }
}
