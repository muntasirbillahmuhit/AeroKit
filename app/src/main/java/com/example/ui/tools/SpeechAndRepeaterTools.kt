package com.example.ui.tools

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.logic.TextToolsLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

private data class LocaleOption(
    val locale: Locale,
    val label: String,
    val tag: String,
)

private fun buildPriorityTtsLocales(available: Set<Locale>): List<LocaleOption> {
    val priority = listOf(
        Locale.forLanguageTag("bn-BD"),
        Locale.forLanguageTag("bn-IN"),
        Locale.US,
        Locale.UK,
        Locale.forLanguageTag("hi-IN"),
    )
    val merged = linkedMapOf<String, LocaleOption>()
    priority.forEach { loc ->
        val tag = loc.toLanguageTag()
        merged[tag] = LocaleOption(loc, loc.getDisplayName(Locale.ENGLISH).ifBlank { tag }, tag)
    }
    available
        .sortedBy { it.getDisplayName(Locale.ENGLISH) }
        .forEach { loc ->
            val tag = loc.toLanguageTag()
            if (tag !in merged && tag.isNotBlank()) {
                merged[tag] = LocaleOption(loc, loc.getDisplayName(Locale.ENGLISH).ifBlank { tag }, tag)
            }
        }
    return merged.values.toList()
}

private fun buildSttLocales(): List<LocaleOption> {
    val defaults = listOf(
        Locale.forLanguageTag("bn-BD") to "Bengali (Bangladesh)",
        Locale.forLanguageTag("bn-IN") to "Bengali (India)",
        Locale.US to "English (US)",
        Locale.UK to "English (UK)",
        Locale.forLanguageTag("hi-IN") to "Hindi (India)",
    )
    val sys = Locale.getDefault()
    val merged = linkedMapOf<String, LocaleOption>()
    defaults.forEach { (loc, label) ->
        val tag = loc.toLanguageTag()
        merged[tag] = LocaleOption(loc, label, tag)
    }
    val sysTag = sys.toLanguageTag()
    if (sysTag !in merged && sysTag.isNotBlank()) {
        merged[sysTag] = LocaleOption(sys, "${sys.getDisplayName(Locale.ENGLISH)} (Device)", sysTag)
    }
    return merged.values.toList()
}

private fun speechErrorMessage(code: Int): String = when (code) {
    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check your microphone."
    SpeechRecognizer.ERROR_CLIENT -> "Speech recognition request was cancelled."
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
    SpeechRecognizer.ERROR_NETWORK -> "Network error. Speech service may require connectivity."
    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout while recognizing speech."
    SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Please try speaking again."
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a moment and retry."
    SpeechRecognizer.ERROR_SERVER -> "Speech recognition server error."
    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap the mic to try again."
    else -> "Speech recognition failed (code $code)."
}

@Composable
fun TextToSpeechTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("text_to_speech")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    var activeTab by remember { mutableIntStateOf(0) } // 0 = TTS, 1 = STT

    StandardToolScreen(maxContentWidth = 600.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
            bottomSpacing = 0.dp,
        )

        SegmentedOptionBar(
            options = listOf("Text to Speech", "Speech to Text"),
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            tagPrefix = "speech_tab",
        )

        if (activeTab == 0) {
            TtsTabContent(vm)
        } else {
            SttTabContent(vm)
        }
    }
}

@Composable
private fun TtsTabContent(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var text by remember { mutableStateOf("") }
    var ttsReady by remember { mutableStateOf(false) }
    var ttsFailed by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var pitch by remember { mutableFloatStateOf(1.0f) }

    var availableLocales by remember { mutableStateOf(buildPriorityTtsLocales(emptySet())) }
    var selectedLocale by remember { mutableStateOf(Locale.US) }
    var languageStatus by remember { mutableStateOf("Initializing voice engine…") }
    var languageSupported by remember { mutableStateOf(true) }

    var availableVoices by remember { mutableStateOf<List<Voice>>(emptyList()) }
    var selectedVoice by remember { mutableStateOf<Voice?>(null) }

    var pendingExportFile by remember { mutableStateOf<File?>(null) }
    var ttsRef by remember { mutableStateOf<TextToSpeech?>(null) }
    val currentPendingExport by rememberUpdatedState(pendingExportFile)

    val saveWavLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/wav"),
    ) { uri ->
        val src = pendingExportFile
        pendingExportFile = null
        if (uri == null || src == null || !src.exists()) {
            src?.delete()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    ctx.contentResolver.openOutputStream(uri)?.use { out ->
                        src.inputStream().use { inp -> inp.copyTo(out) }
                    } ?: error("Unable to open output stream")
                }
                vm.showToast("Audio saved as WAV", ToastTone.OK)
            }.onFailure {
                vm.showToast("Failed to save audio file", ToastTone.ERROR)
            }.also {
                src.delete()
            }
        }
    }

    fun applyLocaleSelection(tts: TextToSpeech, loc: Locale) {
        val code = tts.setLanguage(loc)
        val ok = code != TextToSpeech.LANG_MISSING_DATA && code != TextToSpeech.LANG_NOT_SUPPORTED
        languageSupported = ok
        languageStatus = when (code) {
            TextToSpeech.LANG_MISSING_DATA -> "Voice data missing for ${loc.getDisplayName(Locale.ENGLISH)}. Install it in system TTS settings."
            TextToSpeech.LANG_NOT_SUPPORTED -> "${loc.getDisplayName(Locale.ENGLISH)} is not supported by this TTS engine."
            else -> "Ready · ${loc.getDisplayName(Locale.ENGLISH)}"
        }
        val voices = runCatching {
            tts.voices.orEmpty()
                .filter { it.locale.language.equals(loc.language, ignoreCase = true) }
                .sortedBy { it.name }
        }.getOrDefault(emptyList())
        availableVoices = voices
        selectedVoice = voices.firstOrNull { it.locale.country.equals(loc.country, ignoreCase = true) } ?: voices.firstOrNull()
        selectedVoice?.let { runCatching { tts.voice = it } }
    }

    DisposableEffect(Unit) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(ctx) { status ->
            val engine = instance ?: return@TextToSpeech
            if (status == TextToSpeech.SUCCESS) {
                val installed = runCatching { engine.availableLanguages.orEmpty() }.getOrDefault(emptySet())
                availableLocales = buildPriorityTtsLocales(installed)
                val initial = if (engine.isLanguageAvailable(Locale.getDefault()) >= TextToSpeech.LANG_AVAILABLE) {
                    Locale.getDefault()
                } else {
                    Locale.US
                }
                selectedLocale = initial
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        if (utteranceId?.startsWith("speak_") == true) {
                            scope.launch(Dispatchers.Main) { isSpeaking = true }
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        scope.launch(Dispatchers.Main) {
                            if (utteranceId?.startsWith("speak_") == true) {
                                isSpeaking = false
                            } else if (utteranceId?.startsWith("export_") == true) {
                                isExporting = false
                                val readyFile = currentPendingExport
                                if (readyFile != null && readyFile.exists() && readyFile.length() > 0L) {
                                    saveWavLauncher.launch("aerokit_speech.wav")
                                } else {
                                    readyFile?.delete()
                                    pendingExportFile = null
                                    vm.showToast("Could not synthesize audio file", ToastTone.ERROR)
                                }
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        scope.launch(Dispatchers.Main) {
                            if (utteranceId?.startsWith("speak_") == true) isSpeaking = false
                            if (utteranceId?.startsWith("export_") == true) {
                                isExporting = false
                                currentPendingExport?.delete()
                                pendingExportFile = null
                                vm.showToast("Audio export failed", ToastTone.ERROR)
                            }
                        }
                    }
                })
                applyLocaleSelection(engine, initial)
                ttsReady = true
            } else {
                ttsFailed = true
                languageSupported = false
                languageStatus = "Text-to-Speech engine unavailable on this device."
            }
        }
        ttsRef = instance
        onDispose {
            pendingExportFile?.delete()
            pendingExportFile = null
            runCatching { instance?.stop() }
            runCatching { instance?.shutdown() }
            ttsRef = null
        }
    }

    fun speakNow() {
        val engine = ttsRef ?: return
        val content = text.trim()
        if (content.isEmpty()) {
            vm.showToast("Enter text to speak", ToastTone.ERROR)
            return
        }
        if (!languageSupported) {
            vm.showToast("Selected language voice is unavailable", ToastTone.ERROR)
            return
        }
        engine.setSpeechRate(speed)
        engine.setPitch(pitch)
        selectedVoice?.let { runCatching { engine.voice = it } }
        val res = engine.speak(content, TextToSpeech.QUEUE_FLUSH, null, "speak_${UUID.randomUUID()}")
        if (res == TextToSpeech.ERROR) {
            isSpeaking = false
            vm.showToast("Unable to start playback", ToastTone.ERROR)
        }
    }

    fun exportAudio() {
        val engine = ttsRef ?: return
        val content = text.trim()
        if (content.isEmpty()) {
            vm.showToast("Enter text before saving audio", ToastTone.ERROR)
            return
        }
        if (!languageSupported) {
            vm.showToast("Selected language voice is unavailable", ToastTone.ERROR)
            return
        }
        val outFile = File(ctx.cacheDir, "tts_${System.currentTimeMillis()}.wav")
        pendingExportFile?.delete()
        pendingExportFile = outFile
        isExporting = true
        engine.setSpeechRate(speed)
        engine.setPitch(pitch)
        selectedVoice?.let { runCatching { engine.voice = it } }
        val res = engine.synthesizeToFile(content, null, outFile, "export_${UUID.randomUUID()}")
        if (res == TextToSpeech.ERROR) {
            isExporting = false
            outFile.delete()
            pendingExportFile = null
            vm.showToast("Audio export is not supported by this TTS engine", ToastTone.ERROR)
        }
    }

    AeroCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "ENTER TEXT",
                color = c.ink,
                fontFamily = AeroMono,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                letterSpacing = 0.8.sp,
            )
            Text(
                text = "${text.length} chars",
                color = c.muted,
                fontFamily = AeroMono,
                fontSize = 11.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        Spacer(Modifier.height(10.dp))
        AeroTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = "Type text to convert to speech...",
            singleLine = false,
            minLines = 5,
            modifier = Modifier.testTag("tts_text_input"),
        )
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = when {
                    isExporting -> "Synthesizing audio file…"
                    isSpeaking -> "Speaking…"
                    else -> languageStatus
                },
                color = if (!languageSupported || ttsFailed) c.warn else c.muted,
                fontFamily = AeroSans,
                fontSize = 11.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (text.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                AeroButton(
                    text = "Clear",
                    icon = Icons.Outlined.Close,
                    variant = AeroButtonVariant.GHOST,
                    compact = true,
                    onClick = {
                        text = ""
                        ttsRef?.stop()
                        isSpeaking = false
                    },
                    modifier = Modifier.testTag("tts_clear_button"),
                )
            }
        }
    }

    AeroCard(contentPadding = PaddingValues(16.dp)) {
        AeroSectionHeader("Language & Voice")
        Spacer(Modifier.height(10.dp))
        DropdownSelectorRow(
            label = "Language",
            selectedText = selectedLocale.getDisplayName(Locale.ENGLISH).ifBlank { selectedLocale.toLanguageTag() },
            options = availableLocales.map { it.label to it.tag },
            enabled = ttsReady && !ttsFailed,
            onSelect = { idx ->
                val chosen = availableLocales[idx].locale
                selectedLocale = chosen
                ttsRef?.let { applyLocaleSelection(it, chosen) }
            },
            tag = "tts_language_dropdown",
        )
        if (availableVoices.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            DropdownSelectorRow(
                label = "Voice",
                selectedText = selectedVoice?.name ?: "Default",
                options = availableVoices.map { v ->
                    val netTag = if (v.isNetworkConnectionRequired) "Online" else "Local"
                    v.name to netTag
                },
                enabled = ttsReady && !ttsFailed,
                onSelect = { idx ->
                    val v = availableVoices[idx]
                    selectedVoice = v
                    ttsRef?.let { runCatching { it.voice = v } }
                },
                tag = "tts_voice_dropdown",
            )
        }
        Spacer(Modifier.height(14.dp))
        SliderWithLabel("Speech Speed", speed, 0.5f..2.0f, "${String.format(Locale.US, "%.2f", speed)}×") { speed = it }
        Spacer(Modifier.height(6.dp))
        SliderWithLabel("Pitch", pitch, 0.5f..2.0f, "${String.format(Locale.US, "%.2f", pitch)}×") { pitch = it }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        AeroButton(
            text = if (isSpeaking) "Stop" else "Speak",
            icon = if (isSpeaking) Icons.Outlined.Stop else Icons.AutoMirrored.Outlined.VolumeUp,
            variant = if (isSpeaking) AeroButtonVariant.PRIMARY else AeroButtonVariant.ACCENT,
            enabled = ttsReady && !ttsFailed && !isExporting,
            onClick = {
                if (isSpeaking) {
                    ttsRef?.stop()
                    isSpeaking = false
                } else {
                    speakNow()
                }
            },
            modifier = Modifier
                .weight(1f)
                .testTag("tts_speak_button"),
        )
        AeroButton(
            text = if (isExporting) "Saving…" else "Save",
            icon = Icons.Outlined.Download,
            variant = AeroButtonVariant.SECONDARY,
            enabled = ttsReady && !ttsFailed && !isExporting && text.isNotBlank(),
            onClick = { exportAudio() },
            modifier = Modifier
                .weight(1f)
                .testTag("tts_save_button"),
        )
    }
}

@Composable
private fun SttTabContent(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val reducedMotion = AeroTheme.reducedMotion
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }

    val sttLocales = remember { buildSttLocales() }
    var selectedLocale by remember { mutableStateOf(sttLocales.firstOrNull { it.tag == "en-US" }?.locale ?: Locale.US) }
    val recognitionAvailable = remember {
        SpeechRecognizer.isRecognitionAvailable(ctx) ||
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(ctx.packageManager) != null
    }
    val hasInlineRecognizer = remember { SpeechRecognizer.isRecognitionAvailable(ctx) }

    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var isListening by remember { mutableStateOf(false) }
    var committedText by remember { mutableStateOf("") }
    var partialText by remember { mutableStateOf("") }
    var statusMessage by remember {
        mutableStateOf(
            if (recognitionAvailable) "Tap the microphone to start speaking"
            else "Speech recognition is not available on this device.",
        )
    }
    var statusIsError by remember { mutableStateOf(!recognitionAvailable) }

    var recognizerRef by remember { mutableStateOf<SpeechRecognizer?>(null) }

    fun releaseRecognizer() {
        val current = recognizerRef
        recognizerRef = null
        if (current != null) {
            mainHandler.post {
                runCatching { current.cancel() }
                runCatching { current.destroy() }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            releaseRecognizer()
        }
    }

    val intentFallbackLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { activityResult ->
        isListening = false
        partialText = ""
        if (activityResult.resultCode == android.app.Activity.RESULT_OK) {
            val matches = activityResult.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val text = matches?.firstOrNull()?.trim().orEmpty()
            if (text.isNotEmpty()) {
                committedText = if (committedText.isBlank()) text else "$committedText $text"
                statusIsError = false
                statusMessage = "Tap the microphone to start speaking"
            } else {
                statusIsError = false
                statusMessage = "No speech captured. Tap the microphone to retry."
            }
        } else {
            statusIsError = false
            statusMessage = "Tap the microphone to start speaking"
        }
    }

    fun buildSpeechIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, selectedLocale.toLanguageTag())
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, selectedLocale.toLanguageTag())
        putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak now")
    }

    fun launchIntentFallback() {
        val intent = buildSpeechIntent()
        if (intent.resolveActivity(ctx.packageManager) != null) {
            runCatching {
                isListening = true
                statusIsError = false
                statusMessage = "Listening…"
                intentFallbackLauncher.launch(intent)
            }.onFailure { err ->
                android.util.Log.w("AeroSTT", "Fallback speech intent failed", err)
                isListening = false
                statusIsError = true
                statusMessage = "Unable to start speech recognition on this device."
            }
        } else {
            isListening = false
            statusIsError = true
            statusMessage = "Speech recognition is not available on this device."
        }
    }

    fun startRecognition() {
        if (!recognitionAvailable) {
            statusIsError = true
            statusMessage = "Speech recognition is not available on this device."
            vm.showToast("Speech recognition unavailable", ToastTone.ERROR)
            return
        }
        if (!hasInlineRecognizer) {
            launchIntentFallback()
            return
        }
        // Always recreate the recognizer on the main thread so prior error states never wedge it.
        mainHandler.post {
            val old = recognizerRef
            recognizerRef = null
            if (old != null) {
                runCatching { old.cancel() }
                runCatching { old.destroy() }
            }
            val recognizer = runCatching {
                SpeechRecognizer.createSpeechRecognizer(ctx.applicationContext)
            }.getOrElse { err ->
                android.util.Log.w("AeroSTT", "createSpeechRecognizer failed, using fallback", err)
                launchIntentFallback()
                return@post
            }

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    statusIsError = false
                    statusMessage = "Listening…"
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    isListening = false
                    statusMessage = "Processing speech…"
                }
                override fun onError(error: Int) {
                    android.util.Log.w("AeroSTT", "SpeechRecognizer error code=$error")
                    isListening = false
                    partialText = ""
                    releaseRecognizer()
                    if (error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_AUDIO ||
                        error == SpeechRecognizer.ERROR_SERVER
                    ) {
                        statusIsError = true
                        statusMessage = speechErrorMessage(error)
                    } else if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                        statusIsError = true
                        statusMessage = "Speech service busy. Please try again."
                    } else {
                        statusIsError = true
                        statusMessage = speechErrorMessage(error)
                    }
                }
                override fun onResults(results: Bundle?) {
                    isListening = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        committedText = if (committedText.isBlank()) text else "$committedText $text"
                        statusIsError = false
                        statusMessage = "Tap the microphone to start speaking"
                    } else {
                        statusIsError = false
                        statusMessage = "No speech captured. Tap the microphone to retry."
                    }
                    partialText = ""
                    releaseRecognizer()
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    partialText = matches?.firstOrNull()?.trim().orEmpty()
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            recognizerRef = recognizer
            partialText = ""
            statusIsError = false
            statusMessage = "Listening…"
            runCatching {
                recognizer.startListening(buildSpeechIntent())
            }.onFailure { err ->
                android.util.Log.w("AeroSTT", "startListening failed, launching fallback intent", err)
                releaseRecognizer()
                launchIntentFallback()
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasAudioPerm = granted
        if (granted) {
            startRecognition()
        } else {
            statusIsError = true
            statusMessage = "Microphone permission denied."
            vm.showToast("Microphone permission denied", ToastTone.ERROR)
        }
    }

    fun toggleListening() {
        if (isListening) {
            mainHandler.post {
                runCatching { recognizerRef?.stopListening() }
            }
            isListening = false
            statusMessage = "Processing speech…"
        } else if (hasAudioPerm) {
            startRecognition()
        } else {
            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val displayedText = buildString {
        append(committedText)
        if (partialText.isNotEmpty()) {
            if (isNotEmpty()) append(' ')
            append(partialText)
        }
    }

    val pulseScale = if (isListening && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "mic_pulse")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "mic_scale",
        ).value
    } else 1f
    val micBg by animateColorAsState(
        targetValue = if (isListening) c.accent else c.surface2,
        animationSpec = if (reducedMotion) tween(0) else tween(200),
        label = "mic_bg",
    )
    val micTint by animateColorAsState(
        targetValue = if (isListening) c.onAccent else c.ink,
        animationSpec = if (reducedMotion) tween(0) else tween(200),
        label = "mic_tint",
    )

    // (a) Mic + prompt text, (b) Start Listening button directly below that text
    AeroCard(contentPadding = PaddingValues(18.dp)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val micInteraction = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(84.dp)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
                    .clip(CircleShape)
                    .background(micBg)
                    .clickable(
                        interactionSource = micInteraction,
                        indication = ripple(),
                        enabled = recognitionAvailable,
                        onClick = { toggleListening() },
                    )
                    .testTag("stt_mic_button"),
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                    contentDescription = if (isListening) "Stop listening" else "Start listening",
                    tint = micTint,
                    modifier = Modifier.size(34.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = statusMessage,
                color = if (statusIsError) c.warn else c.muted,
                fontFamily = AeroSans,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(14.dp))
            AeroButton(
                text = if (isListening) "Stop Listening" else "Start Listening",
                icon = if (isListening) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                variant = if (isListening) AeroButtonVariant.PRIMARY else AeroButtonVariant.ACCENT,
                enabled = recognitionAvailable,
                onClick = { toggleListening() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stt_toggle_button"),
            )
        }
    }

    // (c) Separate output box
    AeroCard(contentPadding = PaddingValues(16.dp)) {
        AeroSectionHeader("Recognized Text")
        Spacer(Modifier.height(10.dp))
        AeroTextField(
            value = displayedText,
            onValueChange = {
                if (!isListening) {
                    committedText = it
                    partialText = ""
                }
            },
            placeholder = "",
            singleLine = false,
            minLines = 5,
            modifier = Modifier.testTag("stt_output_field"),
        )
        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AeroButton(
                text = "Copy Text",
                icon = Icons.Outlined.ContentCopy,
                variant = AeroButtonVariant.SECONDARY,
                enabled = displayedText.isNotBlank(),
                onClick = { vm.copyText(displayedText, "Recognized text copied") },
                modifier = Modifier.weight(1f).testTag("stt_copy_button"),
            )
            AeroButton(
                text = "Clear Text",
                icon = Icons.Outlined.DeleteOutline,
                variant = AeroButtonVariant.GHOST,
                enabled = displayedText.isNotEmpty(),
                onClick = {
                    committedText = ""
                    partialText = ""
                    statusIsError = false
                    statusMessage = if (recognitionAvailable) "Tap the microphone to start speaking" else statusMessage
                },
                modifier = Modifier.weight(1f).testTag("stt_clear_button"),
            )
        }
    }

    // (d) Recognition Language selector below the output box
    AeroCard(contentPadding = PaddingValues(16.dp)) {
        AeroSectionHeader("Recognition Language")
        Spacer(Modifier.height(10.dp))
        DropdownSelectorRow(
            label = "Language",
            selectedText = sttLocales.firstOrNull { it.locale.toLanguageTag() == selectedLocale.toLanguageTag() }?.label
                ?: selectedLocale.getDisplayName(Locale.ENGLISH),
            options = sttLocales.map { it.label to it.tag },
            enabled = recognitionAvailable && !isListening,
            onSelect = { idx -> selectedLocale = sttLocales[idx].locale },
            tag = "stt_language_dropdown",
        )
    }
}

@Composable
private fun DropdownSelectorRow(
    label: String,
    selectedText: String,
    options: List<Pair<String, String>>,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
    tag: String,
) {
    val c = AeroTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.surface2)
                .border(1.dp, c.divider, RoundedCornerShape(12.dp))
                .clickable(enabled = enabled) { expanded = true }
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag(tag),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label.uppercase(),
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.6.sp,
                )
                Text(
                    text = selectedText,
                    color = if (enabled) c.ink else c.muted,
                    fontFamily = AeroSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = "Choose $label",
                tint = c.muted,
                modifier = Modifier.size(20.dp),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(c.surface),
        ) {
            options.forEachIndexed { idx, (name, sub) ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(name, color = c.ink, fontFamily = AeroSans, fontSize = 13.5.sp)
                            Text(sub, color = c.muted, fontFamily = AeroMono, fontSize = 10.sp)
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(idx)
                    },
                )
            }
        }
    }
}

@Composable
private fun SliderWithLabel(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onChange: (Float) -> Unit,
) {
    val c = AeroTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = label.uppercase(),
                color = c.muted,
                fontFamily = AeroMono,
                fontSize = 10.5.sp,
                letterSpacing = 0.6.sp,
            )
            Text(
                text = valueLabel,
                color = c.ink,
                fontFamily = AeroMono,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = c.accent,
                activeTrackColor = c.accent,
                inactiveTrackColor = c.surface2,
            ),
        )
    }
}

@Composable
fun TextRepeaterTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("text_repeater")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var input by remember { mutableStateOf("") }
    var countText by remember { mutableStateOf("10") }
    var repeatCount by remember { mutableIntStateOf(10) }
    var separateNewLine by remember { mutableStateOf(true) }

    val result = remember(input, repeatCount, separateNewLine) {
        TextToolsLogic.repeatText(input, repeatCount, separateNewLine)
    }

    StandardToolScreen(maxContentWidth = 600.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
            bottomSpacing = 0.dp,
        )

        // Input Card
        AeroCard(contentPadding = PaddingValues(16.dp)) {
            AeroSectionHeader("Enter Text")
            Spacer(Modifier.height(10.dp))
            AeroTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = "Type text to repeat",
                singleLine = false,
                minLines = 3,
                modifier = Modifier.testTag("repeater_text_input"),
            )
        }

        // Repeat Count Card
        AeroCard(contentPadding = PaddingValues(16.dp)) {
            AeroSectionHeader("Repeat Count", count = "${repeatCount}×", highlightCount = true)
            Spacer(Modifier.height(10.dp))
            AeroTextField(
                value = countText,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit).take(4)
                    countText = digits
                    digits.toIntOrNull()?.let { parsed ->
                        repeatCount = parsed.coerceIn(
                            TextToolsLogic.MIN_REPEAT_COUNT,
                            TextToolsLogic.MAX_REPEAT_COUNT,
                        )
                    }
                },
                label = "Count (${TextToolsLogic.MIN_REPEAT_COUNT}–${TextToolsLogic.MAX_REPEAT_COUNT})",
                mono = true,
                modifier = Modifier.testTag("repeater_count_input"),
            )
            Spacer(Modifier.height(8.dp))
            Slider(
                value = repeatCount.toFloat(),
                onValueChange = { v ->
                    val rounded = v.roundToInt().coerceIn(
                        TextToolsLogic.MIN_REPEAT_COUNT,
                        TextToolsLogic.MAX_REPEAT_COUNT,
                    )
                    repeatCount = rounded
                    countText = rounded.toString()
                },
                valueRange = TextToolsLogic.MIN_REPEAT_COUNT.toFloat()..TextToolsLogic.MAX_REPEAT_COUNT.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = c.accent,
                    activeTrackColor = c.accent,
                    inactiveTrackColor = c.surface2,
                ),
                modifier = Modifier.testTag("repeater_count_slider"),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                listOf(5, 10, 25, 50, 100).forEach { preset ->
                    AeroChip(
                        label = "${preset}×",
                        selected = repeatCount == preset,
                        onClick = {
                            repeatCount = preset
                            countText = preset.toString()
                        },
                    )
                }
            }
        }

        // Separation Settings Card
        AeroCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
            ToggleSwitchRow(
                label = "Separate with New Line",
                checked = separateNewLine,
                onCheckedChange = { separateNewLine = it },
                description = if (separateNewLine) "Each copy starts on a new line" else "All in same line",
                modifier = Modifier.testTag("repeater_newline_toggle"),
            )
        }

        // Action Buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AeroButton(
                text = "Copy",
                icon = Icons.Outlined.ContentCopy,
                variant = AeroButtonVariant.ACCENT,
                enabled = result.text.isNotEmpty(),
                onClick = { vm.copyText(result.text, "Repeated text copied") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("repeater_copy_button"),
            )
            AeroButton(
                text = "Clear",
                icon = Icons.Outlined.DeleteOutline,
                variant = AeroButtonVariant.SECONDARY,
                enabled = input.isNotEmpty() || repeatCount != 10,
                onClick = {
                    input = ""
                    repeatCount = 10
                    countText = "10"
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("repeater_clear_button"),
            )
        }

        // Output Preview Card
        AeroCard(contentPadding = PaddingValues(16.dp)) {
            AeroSectionHeader(
                title = "Output Preview",
                count = if (input.isEmpty()) "0×" else "${result.actualCount}×",
            )
            if (result.wasTruncated) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Output capped at ${TextToolsLogic.MAX_REPEAT_OUTPUT_CHARS} characters (${result.actualCount} of ${result.requestedCount} copies) to protect device memory.",
                    color = c.warn,
                    fontFamily = AeroSans,
                    fontSize = 11.5.sp,
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 110.dp, max = 320.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surface2)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
            ) {
                if (result.text.isEmpty()) {
                    Text(
                        text = "Enter text above to see the repeated output here.",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 13.sp,
                    )
                } else {
                    val previewCap = 6_000
                    val previewText = if (result.text.length > previewCap) {
                        result.text.take(previewCap) + "\n… (preview shortened — Copy gets full output)"
                    } else {
                        result.text
                    }
                    Text(
                        text = previewText,
                        color = c.ink,
                        fontFamily = AeroMono,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
            if (result.text.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(thickness = 1.dp, color = c.divider)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Total repetitions: ${result.actualCount} · ${result.text.length} chars",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontSize = 11.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }
    }
}
