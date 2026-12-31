package com.example.ui.tools

import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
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

internal data class LocaleOption(
    val locale: Locale,
    val label: String,
    val tag: String,
)

internal fun buildPriorityTtsLocales(available: Set<Locale>): List<LocaleOption> {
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

internal fun buildSttLocales(): List<LocaleOption> {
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

internal fun speechErrorMessage(code: Int): String = when (code) {
    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check your microphone."
    SpeechRecognizer.ERROR_CLIENT -> "Speech recognition was cancelled. Try again."
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
    SpeechRecognizer.ERROR_NETWORK -> "Network error. Check your connection and try again."
    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout while recognizing speech."
    SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Please try speaking again."
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a moment and retry."
    SpeechRecognizer.ERROR_SERVER -> "Speech recognition server error."
    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap the mic to try again."
    SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> "Too many requests. Wait a moment and retry."
    SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> "Speech service disconnected. Please try again."
    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> "Selected language is not supported on this device."
    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Selected language pack is not installed or unavailable."
    SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT -> "Unable to check language support on this device."
    SpeechRecognizer.ERROR_CANNOT_LISTEN_TO_DOWNLOAD_EVENTS -> "Cannot download speech language data right now."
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
internal fun DropdownSelectorRow(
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
internal fun SliderWithLabel(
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

