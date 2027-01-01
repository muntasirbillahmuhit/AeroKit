package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.graphics.scale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

data class SelectedVideoInfo(
    val uri: Uri,
    val displayName: String,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val containerMime: String?,
    val thumbnail: Bitmap?,
    val audioTrack: AudioTrackInfo?,
    val evaluations: List<FormatEvaluation>,
)

data class ExtractionOutput(
    val file: File,
    val fileName: String,
    val format: AudioOutputFormat,
    val fileSizeBytes: Long,
    val durationMs: Long,
    val mode: FormatAvailability,
    val savedUri: Uri? = null,
    val savedLocationLabel: String? = null,
)

class VideoExtractionException(val error: ExtractionError, cause: Throwable? = null) :
    Exception(VideoToAudioLogic.mapErrorToMessage(error), cause)

object VideoToAudioExtractor {

    private const val MIN_FREE_SPACE_BYTES = 16L * 1024L * 1024L
    private const val DEFAULT_READ_BUFFER_SIZE = 256 * 1024
    private const val MAX_READ_BUFFER_SIZE = 4 * 1024 * 1024
    private const val MAX_THUMBNAIL_DIM = 360
    private const val CODEC_TIMEOUT_US = 10_000L
    private const val DEFAULT_AAC_BITRATE = 128_000

    fun outputDir(context: Context): File =
        File(context.filesDir, "extracted_audio").apply { mkdirs() }

    fun hasHardwareOrSoftwareEncoder(mime: String): Boolean = runCatching {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        list.codecInfos.any { info ->
            info.isEncoder && info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
        }
    }.getOrDefault(false)

    suspend fun inspectVideo(context: Context, uri: Uri): Result<SelectedVideoInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val appContext = context.applicationContext
                var displayName = "Selected video"
                var fileSizeBytes = 0L

                runCatching {
                    appContext.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                                cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                            }
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                fileSizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                            }
                        }
                    }
                }

                // Verify URI is actually readable before invoking native parsers.
                try {
                    appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (fileSizeBytes <= 0L && afd.length > 0L) {
                            fileSizeBytes = afd.length
                        }
                    } ?: throw VideoExtractionException(ExtractionError.AccessDenied)
                } catch (e: SecurityException) {
                    throw VideoExtractionException(ExtractionError.AccessDenied, e)
                } catch (e: VideoExtractionException) {
                    throw e
                } catch (e: Exception) {
                    throw VideoExtractionException(ExtractionError.AccessDenied, e)
                }

                val containerMime = runCatching { appContext.contentResolver.getType(uri) }.getOrNull()

                var durationMs = 0L
                var width = 0
                var height = 0
                var thumbnail: Bitmap? = null

                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(appContext, uri)
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    thumbnail = loadScaledThumbnail(retriever)
                } catch (e: Exception) {
                    throw VideoExtractionException(ExtractionError.InvalidOrCorrupted, e)
                } finally {
                    runCatching { retriever.release() }
                }

                val audioTrack = readAudioTrackInfo(appContext, uri)
                if (durationMs <= 0L && audioTrack != null && audioTrack.durationUs > 0L) {
                    durationMs = audioTrack.durationUs / 1000L
                }

                val hasAacEncoder = hasHardwareOrSoftwareEncoder(VideoToAudioLogic.MIME_AAC)
                val hasMp3Encoder = hasHardwareOrSoftwareEncoder(VideoToAudioLogic.MIME_MP3)
                val evaluations = VideoToAudioLogic.evaluateFormats(
                    track = audioTrack,
                    hasAacEncoder = hasAacEncoder,
                    hasMp3Encoder = hasMp3Encoder,
                    supports3gpMuxer = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
                )

                SelectedVideoInfo(
                    uri = uri,
                    displayName = displayName,
                    fileSizeBytes = fileSizeBytes,
                    durationMs = durationMs,
                    width = width,
                    height = height,
                    containerMime = containerMime,
                    thumbnail = thumbnail,
                    audioTrack = audioTrack,
                    evaluations = evaluations,
                )
            }
        }

    private fun loadScaledThumbnail(retriever: MediaMetadataRetriever): Bitmap? {
        return runCatching {
            val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    0L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    MAX_THUMBNAIL_DIM,
                    MAX_THUMBNAIL_DIM,
                )
            } else {
                retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } ?: return@runCatching null

            val maxSide = maxOf(raw.width, raw.height)
            if (maxSide <= MAX_THUMBNAIL_DIM) {
                raw
            } else {
                val scale = MAX_THUMBNAIL_DIM.toFloat() / maxSide.toFloat()
                val dstW = (raw.width * scale).toInt().coerceAtLeast(1)
                val dstH = (raw.height * scale).toInt().coerceAtLeast(1)
                val scaled = raw.scale(dstW, dstH)
                if (scaled !== raw) raw.recycle()
                scaled
            }
        }.getOrNull()
    }

    private fun readAudioTrackInfo(context: Context, uri: Uri): AudioTrackInfo? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (!mime.startsWith("audio/", ignoreCase = true)) continue
                val sampleRate = format.getIntOrDefault(MediaFormat.KEY_SAMPLE_RATE, 0)
                val channels = format.getIntOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 0)
                val bitrate = format.getIntOrDefault(MediaFormat.KEY_BIT_RATE, 0)
                val durationUs = format.getLongOrDefault(MediaFormat.KEY_DURATION, 0L)
                val profile = if (format.containsKey(MediaFormat.KEY_AAC_PROFILE)) {
                    runCatching { format.getInteger(MediaFormat.KEY_AAC_PROFILE) }.getOrNull()
                } else {
                    null
                }
                val csd0 = format.getByteBuffer("csd-0")?.let { buf ->
                    val dup = buf.duplicate()
                    dup.rewind()
                    val bytes = ByteArray(dup.remaining())
                    dup.get(bytes)
                    bytes
                }
                return AudioTrackInfo(
                    trackIndex = i,
                    mime = mime,
                    sampleRateHz = sampleRate,
                    channelCount = channels,
                    bitrateBps = bitrate,
                    durationUs = durationUs,
                    aacProfile = profile,
                    csd0 = csd0,
                )
            }
            null
        } catch (e: Exception) {
            throw VideoExtractionException(ExtractionError.InvalidOrCorrupted, e)
        } finally {
            runCatching { extractor.release() }
        }
    }

    suspend fun extractAudio(
        context: Context,
        video: SelectedVideoInfo,
        format: AudioOutputFormat,
        cancelFlag: AtomicBoolean,
        onProgress: (fraction: Float, status: String) -> Unit,
    ): ExtractionOutput = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val audioTrack = video.audioTrack ?: throw VideoExtractionException(ExtractionError.NoAudioTrack)
        val evaluation = video.evaluations.firstOrNull { it.format == format }
            ?: throw VideoExtractionException(ExtractionError.UnsupportedFormat(format.label, "Unsupported format."))
        if (!evaluation.isAvailable) {
            throw VideoExtractionException(ExtractionError.UnsupportedFormat(format.label, evaluation.detail))
        }

        val dir = outputDir(appContext)
        checkStorageSpace(dir, video.durationMs, audioTrack.bitrateBps)

        val existingNames = dir.listFiles()
            ?.map { it.name.lowercase() }
            ?.toSet()
            .orEmpty()
        val finalName = VideoToAudioLogic.buildUniqueFileName(
            baseName = video.displayName,
            extension = format.extension,
            existingNamesLower = existingNames,
        )
        val tempFile = File(dir, ".tmp_${System.nanoTime()}.${format.extension}")
        val finalFile = File(dir, finalName)

        try {
            if (cancelFlag.get()) throw VideoExtractionException(ExtractionError.Cancelled)
            onProgress(0f, "Preparing audio stream…")

            when (evaluation.availability) {
                FormatAvailability.LOSSLESS_COPY -> when (format) {
                    AudioOutputFormat.M4A -> copyWithMediaMuxer(
                        context = appContext,
                        uri = video.uri,
                        track = audioTrack,
                        outputFile = tempFile,
                        muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4,
                        cancelFlag = cancelFlag,
                        onProgress = { f -> onProgress(f, "Copying ${audioTrack.shortCodecLabel} audio track…") },
                    )
                    AudioOutputFormat.THREE_GP -> {
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                            throw VideoExtractionException(
                                ExtractionError.UnsupportedFormat(
                                    "3GP",
                                    "3GP container muxing requires Android 8.0 (API 26) or newer.",
                                ),
                            )
                        }
                        copyWithMediaMuxer(
                            context = appContext,
                            uri = video.uri,
                            track = audioTrack,
                            outputFile = tempFile,
                            muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_3GPP,
                            cancelFlag = cancelFlag,
                            onProgress = { f -> onProgress(f, "Copying ${audioTrack.shortCodecLabel} audio to 3GP…") },
                        )
                    }
                    AudioOutputFormat.AAC -> copyAacAsAdts(
                        context = appContext,
                        uri = video.uri,
                        track = audioTrack,
                        outputFile = tempFile,
                        cancelFlag = cancelFlag,
                        onProgress = { f -> onProgress(f, "Writing ADTS AAC stream…") },
                    )
                    AudioOutputFormat.MP3 -> copyRawMp3Stream(
                        context = appContext,
                        uri = video.uri,
                        track = audioTrack,
                        outputFile = tempFile,
                        cancelFlag = cancelFlag,
                        onProgress = { f -> onProgress(f, "Copying MP3 audio stream…") },
                    )
                }

                FormatAvailability.TRANSCODE_AAC -> when (format) {
                    AudioOutputFormat.M4A -> transcodeToAac(
                        context = appContext,
                        uri = video.uri,
                        track = audioTrack,
                        outputFile = tempFile,
                        writeAdts = false,
                        cancelFlag = cancelFlag,
                        onProgress = { f -> onProgress(f, "Re-encoding ${audioTrack.shortCodecLabel} to AAC (M4A)…") },
                    )
                    AudioOutputFormat.AAC -> transcodeToAac(
                        context = appContext,
                        uri = video.uri,
                        track = audioTrack,
                        outputFile = tempFile,
                        writeAdts = true,
                        cancelFlag = cancelFlag,
                        onProgress = { f -> onProgress(f, "Re-encoding ${audioTrack.shortCodecLabel} to AAC…") },
                    )
                    else -> throw VideoExtractionException(
                        ExtractionError.UnsupportedFormat(format.label, evaluation.detail),
                    )
                }

                FormatAvailability.UNSUPPORTED -> throw VideoExtractionException(
                    ExtractionError.UnsupportedFormat(format.label, evaluation.detail),
                )
            }

            currentCoroutineContext().ensureActive()
            if (cancelFlag.get()) throw VideoExtractionException(ExtractionError.Cancelled)

            onProgress(0.99f, "Finalizing output file…")
            if (!tempFile.exists() || tempFile.length() <= 0L) {
                throw VideoExtractionException(ExtractionError.InvalidOrCorrupted)
            }
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = false)
                tempFile.delete()
            }

            val measuredDurationMs = readOutputDurationMs(finalFile).let { if (it > 0L) it else video.durationMs }
            onProgress(1f, "Extraction complete")

            ExtractionOutput(
                file = finalFile,
                fileName = finalFile.name,
                format = format,
                fileSizeBytes = finalFile.length(),
                durationMs = measuredDurationMs,
                mode = evaluation.availability,
            )
        } catch (e: CancellationException) {
            tempFile.delete()
            finalFile.delete()
            throw e
        } catch (e: VideoExtractionException) {
            tempFile.delete()
            finalFile.delete()
            throw e
        } catch (e: IOException) {
            tempFile.delete()
            finalFile.delete()
            val msg = e.message.orEmpty().lowercase()
            if (msg.contains("enospc") || msg.contains("no space")) {
                throw VideoExtractionException(ExtractionError.InsufficientStorage, e)
            }
            throw VideoExtractionException(ExtractionError.Unexpected(e.message), e)
        } catch (e: SecurityException) {
            tempFile.delete()
            finalFile.delete()
            throw VideoExtractionException(ExtractionError.AccessDenied, e)
        } catch (e: Exception) {
            tempFile.delete()
            finalFile.delete()
            throw VideoExtractionException(ExtractionError.Unexpected(e.message), e)
        }
    }

    private suspend fun copyWithMediaMuxer(
        context: Context,
        uri: Uri,
        track: AudioTrackInfo,
        outputFile: File,
        muxerFormat: Int,
        cancelFlag: AtomicBoolean,
        onProgress: (Float) -> Unit,
    ) {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        try {
            extractor.setDataSource(context, uri, null)
            val format = extractor.getTrackFormat(track.trackIndex)
            extractor.selectTrack(track.trackIndex)

            val maxInput = format.getIntOrDefault(MediaFormat.KEY_MAX_INPUT_SIZE, DEFAULT_READ_BUFFER_SIZE)
                .coerceIn(DEFAULT_READ_BUFFER_SIZE, MAX_READ_BUFFER_SIZE)
            var buffer = ByteBuffer.allocateDirect(maxInput)
            val bufferInfo = MediaCodec.BufferInfo()

            muxer = MediaMuxer(outputFile.absolutePath, muxerFormat)
            val muxTrackIndex = try {
                muxer.addTrack(format)
            } catch (e: IllegalArgumentException) {
                throw VideoExtractionException(
                    ExtractionError.UnsupportedFormat(
                        formatLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                            muxerFormat == MediaMuxer.OutputFormat.MUXER_OUTPUT_3GPP
                        ) {
                            "3GP"
                        } else {
                            "M4A"
                        },
                        reason = "This device's muxer rejected ${track.shortCodecLabel}.",
                    ),
                    e,
                )
            }
            muxer.start()
            muxerStarted = true

            val durationUs = track.durationUs.coerceAtLeast(0L)
            var lastPtsUs = -1L
            var sampleCount = 0
            var lastReported = -1f

            while (true) {
                currentCoroutineContext().ensureActive()
                if (cancelFlag.get()) throw VideoExtractionException(ExtractionError.Cancelled)

                buffer.clear()
                var sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break

                if (sampleSize > buffer.capacity() && sampleSize <= MAX_READ_BUFFER_SIZE) {
                    buffer = ByteBuffer.allocateDirect(sampleSize)
                    sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                }

                val rawPts = extractor.sampleTime.coerceAtLeast(0L)
                val safePts = if (rawPts < lastPtsUs) lastPtsUs else rawPts
                lastPtsUs = safePts

                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = safePts
                bufferInfo.flags = mapSampleFlagsToBufferFlags(extractor.sampleFlags)

                muxer.writeSampleData(muxTrackIndex, buffer, bufferInfo)
                sampleCount++

                val p = VideoToAudioLogic.estimateProgress(safePts, durationUs)
                if (p - lastReported >= 0.01f || sampleCount == 1) {
                    lastReported = p
                    onProgress(p)
                }

                if (!extractor.advance()) break
            }

            if (sampleCount == 0) {
                throw VideoExtractionException(ExtractionError.NoAudioTrack)
            }
        } finally {
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private suspend fun copyAacAsAdts(
        context: Context,
        uri: Uri,
        track: AudioTrackInfo,
        outputFile: File,
        cancelFlag: AtomicBoolean,
        onProgress: (Float) -> Unit,
    ) {
        val aacConfig = VideoToAudioLogic.resolveAacConfig(track)
            ?: throw VideoExtractionException(
                ExtractionError.UnsupportedFormat("AAC", "Missing AAC sample rate or profile metadata."),
            )

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            extractor.selectTrack(track.trackIndex)
            val format = extractor.getTrackFormat(track.trackIndex)
            val maxInput = format.getIntOrDefault(MediaFormat.KEY_MAX_INPUT_SIZE, DEFAULT_READ_BUFFER_SIZE)
                .coerceIn(DEFAULT_READ_BUFFER_SIZE, MAX_READ_BUFFER_SIZE)
            var buffer = ByteBuffer.allocate(maxInput)
            var byteChunk = ByteArray(maxInput)
            val durationUs = track.durationUs.coerceAtLeast(0L)
            var lastReported = -1f
            var sampleCount = 0

            BufferedOutputStream(FileOutputStream(outputFile), 64 * 1024).use { out ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    if (cancelFlag.get()) throw VideoExtractionException(ExtractionError.Cancelled)

                    buffer.clear()
                    var size = extractor.readSampleData(buffer, 0)
                    if (size < 0) break

                    if (size > buffer.capacity() && size <= MAX_READ_BUFFER_SIZE) {
                        buffer = ByteBuffer.allocate(size)
                        byteChunk = ByteArray(size)
                        size = extractor.readSampleData(buffer, 0)
                        if (size < 0) break
                    }

                    if (size > 0) {
                        buffer.position(0)
                        buffer.get(byteChunk, 0, size)
                        if (!VideoToAudioLogic.hasAdtsSyncWord(byteChunk, size)) {
                            val header = VideoToAudioLogic.buildAdtsHeader(size, aacConfig)
                            out.write(header)
                        }
                        out.write(byteChunk, 0, size)
                        sampleCount++
                    }

                    val pts = extractor.sampleTime.coerceAtLeast(0L)
                    val p = VideoToAudioLogic.estimateProgress(pts, durationUs)
                    if (p - lastReported >= 0.01f || sampleCount == 1) {
                        lastReported = p
                        onProgress(p)
                    }

                    if (!extractor.advance()) break
                }
                out.flush()
            }

            if (sampleCount == 0) {
                throw VideoExtractionException(ExtractionError.NoAudioTrack)
            }
        } finally {
            runCatching { extractor.release() }
        }
    }

    private suspend fun copyRawMp3Stream(
        context: Context,
        uri: Uri,
        track: AudioTrackInfo,
        outputFile: File,
        cancelFlag: AtomicBoolean,
        onProgress: (Float) -> Unit,
    ) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            extractor.selectTrack(track.trackIndex)
            val format = extractor.getTrackFormat(track.trackIndex)
            val maxInput = format.getIntOrDefault(MediaFormat.KEY_MAX_INPUT_SIZE, DEFAULT_READ_BUFFER_SIZE)
                .coerceIn(DEFAULT_READ_BUFFER_SIZE, MAX_READ_BUFFER_SIZE)
            var buffer = ByteBuffer.allocate(maxInput)
            var byteChunk = ByteArray(maxInput)
            val durationUs = track.durationUs.coerceAtLeast(0L)
            var lastReported = -1f
            var sampleCount = 0

            BufferedOutputStream(FileOutputStream(outputFile), 64 * 1024).use { out ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    if (cancelFlag.get()) throw VideoExtractionException(ExtractionError.Cancelled)

                    buffer.clear()
                    var size = extractor.readSampleData(buffer, 0)
                    if (size < 0) break

                    if (size > buffer.capacity() && size <= MAX_READ_BUFFER_SIZE) {
                        buffer = ByteBuffer.allocate(size)
                        byteChunk = ByteArray(size)
                        size = extractor.readSampleData(buffer, 0)
                        if (size < 0) break
                    }

                    if (size > 0) {
                        buffer.position(0)
                        buffer.get(byteChunk, 0, size)
                        out.write(byteChunk, 0, size)
                        sampleCount++
                    }

                    val pts = extractor.sampleTime.coerceAtLeast(0L)
                    val p = VideoToAudioLogic.estimateProgress(pts, durationUs)
                    if (p - lastReported >= 0.01f || sampleCount == 1) {
                        lastReported = p
                        onProgress(p)
                    }

                    if (!extractor.advance()) break
                }
                out.flush()
            }

            if (sampleCount == 0) {
                throw VideoExtractionException(ExtractionError.NoAudioTrack)
            }
        } finally {
            runCatching { extractor.release() }
        }
    }

    private suspend fun transcodeToAac(
        context: Context,
        uri: Uri,
        track: AudioTrackInfo,
        outputFile: File,
        writeAdts: Boolean,
        cancelFlag: AtomicBoolean,
        onProgress: (Float) -> Unit,
    ) {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var adtsOut: BufferedOutputStream? = null

        try {
            extractor.setDataSource(context, uri, null)
            val inputFormat = extractor.getTrackFormat(track.trackIndex)
            extractor.selectTrack(track.trackIndex)

            val sampleRate = track.sampleRateHz.takeIf { it > 0 } ?: 44_100
            val channelCount = track.channelCount.coerceIn(1, 2)
            val targetBitrate = track.bitrateBps.takeIf { it in 64_000..256_000 } ?: DEFAULT_AAC_BITRATE

            val safeDecoder = try {
                MediaCodec.createDecoderByType(track.mime).apply {
                    configure(inputFormat, null, null, 0)
                    start()
                }
            } catch (e: Exception) {
                throw VideoExtractionException(ExtractionError.UnsupportedCodec, e)
            }
            decoder = safeDecoder

            val encFormat = MediaFormat.createAudioFormat(VideoToAudioLogic.MIME_AAC, sampleRate, channelCount).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, targetBitrate)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
            }
            val safeEncoder = try {
                MediaCodec.createEncoderByType(VideoToAudioLogic.MIME_AAC).apply {
                    configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    start()
                }
            } catch (e: Exception) {
                throw VideoExtractionException(
                    ExtractionError.UnsupportedFormat(if (writeAdts) "AAC" else "M4A", "Could not initialize AAC encoder."),
                    e,
                )
            }
            encoder = safeEncoder

            var muxTrackIndex = -1
            if (writeAdts) {
                adtsOut = BufferedOutputStream(FileOutputStream(outputFile), 64 * 1024)
            } else {
                muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            }

            val srIdx = VideoToAudioLogic.samplingFrequencyIndex(sampleRate).takeIf { it >= 0 } ?: 4
            val adtsConfig = AacAdtsConfig(
                audioObjectType = MediaCodecInfo.CodecProfileLevel.AACObjectLC,
                samplingFrequencyIndex = srIdx,
                channelConfiguration = channelCount,
            )

            val decInfo = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()
            var extractorDone = false
            var decoderDone = false
            var encoderDone = false
            var lastPtsUs = -1L
            var lastReported = -1f
            var encodedFrames = 0
            val durationUs = track.durationUs.coerceAtLeast(0L)
            var adtsScratch = ByteArray(16 * 1024)

            fun drainEncoderOnce() {
                while (!encoderDone) {
                    val encOutIdx = safeEncoder.dequeueOutputBuffer(encInfo, CODEC_TIMEOUT_US)
                    when {
                        encOutIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!writeAdts && !muxerStarted) {
                                muxTrackIndex = muxer!!.addTrack(safeEncoder.outputFormat)
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        encOutIdx >= 0 -> {
                            val encOutBuf = safeEncoder.getOutputBuffer(encOutIdx)
                            val isCodecConfig = (encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                            val isEos = (encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            if (!isCodecConfig && encInfo.size > 0 && encOutBuf != null) {
                                encOutBuf.position(encInfo.offset)
                                encOutBuf.limit(encInfo.offset + encInfo.size)
                                val safePts = if (encInfo.presentationTimeUs < lastPtsUs) lastPtsUs else encInfo.presentationTimeUs
                                lastPtsUs = safePts
                                encInfo.presentationTimeUs = safePts

                                if (writeAdts) {
                                    if (adtsScratch.size < encInfo.size) adtsScratch = ByteArray(encInfo.size)
                                    encOutBuf.get(adtsScratch, 0, encInfo.size)
                                    if (!VideoToAudioLogic.hasAdtsSyncWord(adtsScratch, encInfo.size)) {
                                        adtsOut?.write(VideoToAudioLogic.buildAdtsHeader(encInfo.size, adtsConfig))
                                    }
                                    adtsOut?.write(adtsScratch, 0, encInfo.size)
                                } else {
                                    if (!muxerStarted) {
                                        muxTrackIndex = muxer!!.addTrack(safeEncoder.outputFormat)
                                        muxer.start()
                                        muxerStarted = true
                                    }
                                    muxer!!.writeSampleData(muxTrackIndex, encOutBuf, encInfo)
                                }
                                encodedFrames++
                                val p = VideoToAudioLogic.estimateProgress(safePts, durationUs)
                                if (p - lastReported >= 0.01f || encodedFrames == 1) {
                                    lastReported = p
                                    onProgress(p)
                                }
                            }
                            safeEncoder.releaseOutputBuffer(encOutIdx, false)
                            if (isEos) encoderDone = true
                        }
                        else -> break
                    }
                }
            }

            while (!encoderDone) {
                currentCoroutineContext().ensureActive()
                if (cancelFlag.get()) throw VideoExtractionException(ExtractionError.Cancelled)

                // 1. Feed extractor samples -> decoder input
                if (!extractorDone) {
                    val inIdx = safeDecoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = safeDecoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val size = extractor.readSampleData(inBuf, 0)
                            if (size < 0) {
                                safeDecoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                extractorDone = true
                            } else {
                                val pts = extractor.sampleTime.coerceAtLeast(0L)
                                safeDecoder.queueInputBuffer(inIdx, 0, size, pts, 0)
                                if (!extractor.advance()) {
                                    extractorDone = true
                                }
                            }
                        }
                    }
                }

                // 2. Drain decoder PCM -> encoder input (draining encoder output if backpressured)
                if (!decoderDone) {
                    val decOutIdx = safeDecoder.dequeueOutputBuffer(decInfo, CODEC_TIMEOUT_US)
                    if (decOutIdx >= 0) {
                        val decOutBuf = safeDecoder.getOutputBuffer(decOutIdx)
                        val isEos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        if (decInfo.size > 0 && decOutBuf != null) {
                            decOutBuf.position(decInfo.offset)
                            decOutBuf.limit(decInfo.offset + decInfo.size)
                            while (decOutBuf.hasRemaining() && !cancelFlag.get()) {
                                currentCoroutineContext().ensureActive()
                                val encInIdx = safeEncoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                                if (encInIdx < 0) {
                                    drainEncoderOnce()
                                    continue
                                }
                                val encInBuf = safeEncoder.getInputBuffer(encInIdx) ?: break
                                encInBuf.clear()
                                val toCopy = minOf(decOutBuf.remaining(), encInBuf.remaining())
                                val oldLimit = decOutBuf.limit()
                                decOutBuf.limit(decOutBuf.position() + toCopy)
                                encInBuf.put(decOutBuf)
                                decOutBuf.limit(oldLimit)
                                safeEncoder.queueInputBuffer(encInIdx, 0, toCopy, decInfo.presentationTimeUs, 0)
                            }
                        }
                        safeDecoder.releaseOutputBuffer(decOutIdx, false)
                        if (isEos) {
                            decoderDone = true
                            queueEncoderEos(safeEncoder) { drainEncoderOnce() }
                        }
                    }
                }

                // 3. Drain encoder AAC -> muxer or ADTS file
                drainEncoderOnce()
            }

            adtsOut?.flush()
            if (encodedFrames == 0) {
                throw VideoExtractionException(ExtractionError.Unexpected("No audio frames were encoded."))
            }
        } finally {
            runCatching { adtsOut?.close() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun queueEncoderEos(encoder: MediaCodec, onBackpressure: () -> Unit) {
        var attempts = 0
        while (attempts < 40) {
            val idx = encoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
            if (idx >= 0) {
                encoder.queueInputBuffer(idx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                return
            }
            onBackpressure()
            attempts++
        }
    }

    /**
     * Saves an extracted file to shared Music/AeroKit via MediaStore (Android 10+),
     * requiring zero storage permissions. On Android 7–9 callers should use SAF CreateDocument.
     */
    suspend fun saveToMediaStore(
        context: Context,
        output: ExtractionOutput,
    ): Result<Pair<Uri, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.applicationContext.contentResolver
            val relativePath = "${Environment.DIRECTORY_MUSIC}/AeroKit"
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, output.fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, output.format.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Audio.Media.RELATIVE_PATH, relativePath)
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                if (output.durationMs > 0L) {
                    put(MediaStore.Audio.Media.DURATION, output.durationMs)
                }
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
            }

            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val uri = resolver.insert(collection, values)
                ?: throw IOException("Could not create MediaStore entry.")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    output.file.inputStream().use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                } ?: throw IOException("Could not open MediaStore output stream.")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val doneValues = ContentValues().apply {
                        put(MediaStore.Audio.Media.IS_PENDING, 0)
                    }
                    resolver.update(uri, doneValues, null, null)
                }
                uri to "Music/AeroKit"
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        }
    }

    suspend fun copyOutputToUri(
        context: Context,
        output: ExtractionOutput,
        destinationUri: Uri,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.applicationContext.contentResolver
            resolver.openOutputStream(destinationUri)?.use { out ->
                output.file.inputStream().use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            } ?: throw IOException("Unable to open destination file.")
            Unit
        }
    }

    private fun checkStorageSpace(dir: File, durationMs: Long, bitrateBps: Int) {
        val freeBytes = runCatching {
            val stat = StatFs(dir.absolutePath)
            stat.availableBytes
        }.getOrDefault(dir.usableSpace)

        val estimatedAudioBytes = if (durationMs > 0L && bitrateBps > 0) {
            ((durationMs / 1000.0) * (bitrateBps / 8.0) * 1.25).toLong()
        } else {
            0L
        }
        val required = maxOf(MIN_FREE_SPACE_BYTES, estimatedAudioBytes + 4L * 1024L * 1024L)
        if (freeBytes in 1L until required) {
            throw VideoExtractionException(ExtractionError.InsufficientStorage)
        }
    }

    private fun readOutputDurationMs(file: File): Long = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrDefault(0L)

    private fun mapSampleFlagsToBufferFlags(sampleFlags: Int): Int {
        var flags = 0
        if ((sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
            flags = flags or MediaCodec.BUFFER_FLAG_KEY_FRAME
        }
        return flags
    }

    private fun MediaFormat.getIntOrDefault(key: String, defaultValue: Int): Int =
        if (containsKey(key)) runCatching { getInteger(key) }.getOrDefault(defaultValue) else defaultValue

    private fun MediaFormat.getLongOrDefault(key: String, defaultValue: Long): Long =
        if (containsKey(key)) runCatching { getLong(key) }.getOrDefault(defaultValue) else defaultValue
}
