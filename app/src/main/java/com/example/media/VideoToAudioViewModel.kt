package com.example.media

import android.app.Application
import android.media.MediaPlayer
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

enum class VideoExtractionPhase {
    IDLE,
    INSPECTING,
    PROCESSING,
    SUCCESS,
    CANCELLED,
    ERROR,
}

data class AudioPreviewState(
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

data class VideoToAudioUiState(
    val phase: VideoExtractionPhase = VideoExtractionPhase.IDLE,
    val selectedVideo: SelectedVideoInfo? = null,
    val selectedFormat: AudioOutputFormat = AudioOutputFormat.M4A,
    val progressFraction: Float = 0f,
    val statusMessage: String = "",
    val errorMessage: String? = null,
    val output: ExtractionOutput? = null,
    val isSaving: Boolean = false,
    val preview: AudioPreviewState = AudioPreviewState(),
)

class VideoToAudioViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(VideoToAudioUiState())
    val uiState: StateFlow<VideoToAudioUiState> = _uiState.asStateFlow()

    private var inspectJob: Job? = null
    private var extractJob: Job? = null
    private var cancelFlag = AtomicBoolean(false)

    private var player: MediaPlayer? = null
    private var previewTickerJob: Job? = null

    fun selectVideo(uri: Uri) {
        if (_uiState.value.phase == VideoExtractionPhase.PROCESSING) return
        stopPreview()
        inspectJob?.cancel()
        _uiState.update {
            it.copy(
                phase = VideoExtractionPhase.INSPECTING,
                statusMessage = "Reading video metadata…",
                errorMessage = null,
                output = null,
                progressFraction = 0f,
            )
        }
        inspectJob = viewModelScope.launch {
            val result = VideoToAudioExtractor.inspectVideo(getApplication(), uri)
            result.onSuccess { info ->
                val bestFormat = VideoToAudioLogic.pickBestOutputFormat(
                    evaluations = info.evaluations,
                    preferred = _uiState.value.selectedFormat,
                )
                val errorMsg = if (info.audioTrack == null) {
                    VideoToAudioLogic.mapErrorToMessage(ExtractionError.NoAudioTrack)
                } else {
                    null
                }
                _uiState.update {
                    it.copy(
                        phase = if (errorMsg != null) VideoExtractionPhase.ERROR else VideoExtractionPhase.IDLE,
                        selectedVideo = info,
                        selectedFormat = bestFormat,
                        statusMessage = "",
                        errorMessage = errorMsg,
                        progressFraction = 0f,
                    )
                }
            }.onFailure { err ->
                val mapped = when (err) {
                    is VideoExtractionException -> err.error
                    else -> ExtractionError.InvalidOrCorrupted
                }
                _uiState.update {
                    it.copy(
                        phase = VideoExtractionPhase.ERROR,
                        selectedVideo = null,
                        statusMessage = "",
                        errorMessage = VideoToAudioLogic.mapErrorToMessage(mapped),
                        progressFraction = 0f,
                    )
                }
            }
        }
    }

    fun selectFormat(format: AudioOutputFormat) {
        val state = _uiState.value
        if (state.phase == VideoExtractionPhase.PROCESSING || state.phase == VideoExtractionPhase.INSPECTING) return
        val video = state.selectedVideo
        if (video != null) {
            val eval = video.evaluations.firstOrNull { it.format == format }
            if (eval != null && !eval.isAvailable) return
        }
        _uiState.update {
            it.copy(
                selectedFormat = format,
                errorMessage = if (it.phase == VideoExtractionPhase.ERROR && it.selectedVideo?.audioTrack != null) null else it.errorMessage,
                phase = if (it.phase == VideoExtractionPhase.ERROR && it.selectedVideo?.audioTrack != null) VideoExtractionPhase.IDLE else it.phase,
            )
        }
    }

    fun removeVideo() {
        if (_uiState.value.phase == VideoExtractionPhase.PROCESSING) return
        inspectJob?.cancel()
        stopPreview()
        _uiState.value = VideoToAudioUiState()
    }

    fun startExtraction() {
        val state = _uiState.value
        if (state.phase == VideoExtractionPhase.PROCESSING || state.phase == VideoExtractionPhase.INSPECTING) return
        val video = state.selectedVideo ?: run {
            _uiState.update {
                it.copy(
                    phase = VideoExtractionPhase.ERROR,
                    errorMessage = VideoToAudioLogic.mapErrorToMessage(ExtractionError.NoVideoSelected),
                )
            }
            return
        }
        if (video.audioTrack == null) {
            _uiState.update {
                it.copy(
                    phase = VideoExtractionPhase.ERROR,
                    errorMessage = VideoToAudioLogic.mapErrorToMessage(ExtractionError.NoAudioTrack),
                )
            }
            return
        }
        val eval = video.evaluations.firstOrNull { it.format == state.selectedFormat }
        if (eval == null || !eval.isAvailable) {
            _uiState.update {
                it.copy(
                    phase = VideoExtractionPhase.ERROR,
                    errorMessage = VideoToAudioLogic.mapErrorToMessage(
                        ExtractionError.UnsupportedFormat(
                            state.selectedFormat.label,
                            eval?.detail ?: "Incompatible with source audio track.",
                        ),
                    ),
                )
            }
            return
        }

        stopPreview()
        cancelFlag = AtomicBoolean(false)
        extractJob?.cancel()
        _uiState.update {
            it.copy(
                phase = VideoExtractionPhase.PROCESSING,
                progressFraction = 0f,
                statusMessage = "Preparing audio stream…",
                errorMessage = null,
                output = null,
            )
        }

        val format = state.selectedFormat
        extractJob = viewModelScope.launch {
            try {
                val output = VideoToAudioExtractor.extractAudio(
                    context = getApplication(),
                    video = video,
                    format = format,
                    cancelFlag = cancelFlag,
                    onProgress = { fraction, status ->
                        _uiState.update { cur ->
                            if (cur.phase != VideoExtractionPhase.PROCESSING) {
                                cur
                            } else {
                                cur.copy(
                                    progressFraction = maxOf(cur.progressFraction, fraction.coerceIn(0f, 1f)),
                                    statusMessage = status,
                                )
                            }
                        }
                    },
                )
                _uiState.update {
                    it.copy(
                        phase = VideoExtractionPhase.SUCCESS,
                        progressFraction = 1f,
                        statusMessage = if (output.mode == FormatAvailability.LOSSLESS_COPY) {
                            "Extracted losslessly without re-encoding"
                        } else {
                            "Re-encoded to ${output.format.label}"
                        },
                        output = output,
                        errorMessage = null,
                        preview = AudioPreviewState(durationMs = output.durationMs),
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        phase = VideoExtractionPhase.CANCELLED,
                        statusMessage = "Audio extraction cancelled.",
                        errorMessage = null,
                    )
                }
            } catch (e: VideoExtractionException) {
                if (e.error is ExtractionError.Cancelled) {
                    _uiState.update {
                        it.copy(
                            phase = VideoExtractionPhase.CANCELLED,
                            statusMessage = VideoToAudioLogic.mapErrorToMessage(ExtractionError.Cancelled),
                            errorMessage = null,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            phase = VideoExtractionPhase.ERROR,
                            statusMessage = "",
                            errorMessage = VideoToAudioLogic.mapErrorToMessage(e.error),
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        phase = VideoExtractionPhase.ERROR,
                        statusMessage = "",
                        errorMessage = VideoToAudioLogic.mapErrorToMessage(ExtractionError.Unexpected(e.message)),
                    )
                }
            }
        }
    }

    fun cancelExtraction() {
        if (_uiState.value.phase != VideoExtractionPhase.PROCESSING) return
        cancelFlag.set(true)
        extractJob?.cancel()
    }

    fun resetForAnotherVideo() {
        if (_uiState.value.phase == VideoExtractionPhase.PROCESSING) return
        stopPreview()
        _uiState.value = VideoToAudioUiState()
    }

    fun saveToMediaStore(onResult: (ok: Boolean, message: String) -> Unit) {
        val state = _uiState.value
        val output = state.output ?: return
        if (state.isSaving || output.savedUri != null) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val res = VideoToAudioExtractor.saveToMediaStore(getApplication(), output)
            res.onSuccess { (uri, label) ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        output = it.output?.copy(savedUri = uri, savedLocationLabel = label),
                    )
                }
                onResult(true, "Saved to $label")
            }.onFailure { err ->
                _uiState.update { it.copy(isSaving = false) }
                onResult(false, err.message ?: "Unable to save audio file")
            }
        }
    }

    fun saveToSafUri(destinationUri: Uri, onResult: (ok: Boolean, message: String) -> Unit) {
        val state = _uiState.value
        val output = state.output ?: return
        if (state.isSaving) return
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val res = VideoToAudioExtractor.copyOutputToUri(getApplication(), output, destinationUri)
            res.onSuccess {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        output = it.output?.copy(savedUri = destinationUri, savedLocationLabel = "Selected location"),
                    )
                }
                onResult(true, "Audio file saved")
            }.onFailure { err ->
                _uiState.update { it.copy(isSaving = false) }
                onResult(false, err.message ?: "Unable to save audio file")
            }
        }
    }

    fun togglePreview(onError: (String) -> Unit) {
        val output = _uiState.value.output ?: return
        val existing = player
        if (existing != null) {
            if (_uiState.value.preview.isPlaying) {
                runCatching { existing.pause() }
                previewTickerJob?.cancel()
                _uiState.update { it.copy(preview = it.preview.copy(isPlaying = false)) }
            } else {
                runCatching { existing.start() }
                    .onSuccess {
                        _uiState.update { it.copy(preview = it.preview.copy(isPlaying = true)) }
                        startPreviewTicker()
                    }
                    .onFailure {
                        stopPreview()
                        onError("Unable to resume audio preview.")
                    }
            }
            return
        }

        stopPreview()
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(output.file.absolutePath)
                prepare()
                setOnCompletionListener {
                    previewTickerJob?.cancel()
                    runCatching { seekTo(0) }
                    _uiState.update {
                        it.copy(
                            preview = it.preview.copy(isPlaying = false, positionMs = 0L),
                        )
                    }
                }
                start()
            }
            player = mp
            val dur = mp.duration.toLong().takeIf { it > 0L } ?: output.durationMs
            _uiState.update {
                it.copy(preview = AudioPreviewState(isPlaying = true, positionMs = 0L, durationMs = dur))
            }
            startPreviewTicker()
        }.onFailure {
            stopPreview()
            onError("Unable to preview this audio format on this device.")
        }
    }

    fun seekPreview(positionMs: Long) {
        val mp = player ?: return
        val dur = _uiState.value.preview.durationMs.coerceAtLeast(0L)
        val target = positionMs.coerceIn(0L, dur)
        runCatching { mp.seekTo(target.toInt()) }
        _uiState.update { it.copy(preview = it.preview.copy(positionMs = target)) }
    }

    private fun startPreviewTicker() {
        previewTickerJob?.cancel()
        previewTickerJob = viewModelScope.launch {
            while (true) {
                val mp = player ?: break
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                _uiState.update { it.copy(preview = it.preview.copy(positionMs = pos.coerceAtLeast(0L))) }
                delay(200L)
            }
        }
    }

    fun pausePreviewIfPlaying() {
        val mp = player ?: return
        if (_uiState.value.preview.isPlaying) {
            runCatching { mp.pause() }
            previewTickerJob?.cancel()
            _uiState.update { it.copy(preview = it.preview.copy(isPlaying = false)) }
        }
    }

    fun stopPreview() {
        previewTickerJob?.cancel()
        previewTickerJob = null
        val mp = player
        player = null
        if (mp != null) {
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
        _uiState.update {
            it.copy(preview = AudioPreviewState(isPlaying = false, positionMs = 0L, durationMs = it.output?.durationMs ?: 0L))
        }
    }

    override fun onCleared() {
        cancelFlag.set(true)
        inspectJob?.cancel()
        extractJob?.cancel()
        stopPreview()
        super.onCleared()
    }
}
