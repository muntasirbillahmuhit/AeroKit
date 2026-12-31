package com.example.ui.tools

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.ToastTone
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
internal fun SttTabContent(vm: AeroViewModel) {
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
    var isStarting by remember { mutableStateOf(false) }
    var isUserStopping by remember { mutableStateOf(false) }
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
        if (isStarting || isListening) return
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
        isStarting = true
        isUserStopping = false
        statusIsError = false
        statusMessage = "Starting microphone…"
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
                isStarting = false
                launchIntentFallback()
                return@post
            }

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isStarting = false
                    isListening = true
                    statusIsError = false
                    statusMessage = "Listening…"
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    isStarting = false
                    isListening = false
                    statusMessage = "Processing speech…"
                }
                override fun onError(error: Int) {
                    val userStopped = isUserStopping
                    android.util.Log.w("AeroSTT", "SpeechRecognizer error code=$error userStopped=$userStopped")
                    isStarting = false
                    isListening = false
                    isUserStopping = false
                    partialText = ""
                    releaseRecognizer()
                    if (userStopped && (error == SpeechRecognizer.ERROR_CLIENT || error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) {
                        statusIsError = false
                        statusMessage = "Tap the microphone to start speaking"
                    } else {
                        statusIsError = true
                        statusMessage = speechErrorMessage(error)
                    }
                }
                override fun onResults(results: Bundle?) {
                    isStarting = false
                    isListening = false
                    isUserStopping = false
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
            runCatching {
                recognizer.startListening(buildSpeechIntent())
            }.onFailure { err ->
                android.util.Log.w("AeroSTT", "startListening failed, launching fallback intent", err)
                isStarting = false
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
        if (isStarting) return
        if (isListening) {
            isUserStopping = true
            isListening = false
            statusIsError = false
            statusMessage = "Tap the microphone to start speaking"
            mainHandler.post {
                runCatching { recognizerRef?.stopListening() }
            }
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

