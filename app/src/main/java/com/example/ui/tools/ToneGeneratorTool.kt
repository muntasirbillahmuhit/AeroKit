package com.example.ui.tools

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.logic.ToneGeneratorLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.ln
import kotlin.math.sin

private class SineToneEngine {
    private val running = AtomicBoolean(false)
    private val targetFreqHz = AtomicReference(ToneGeneratorLogic.DEFAULT_FREQUENCY_HZ.toDouble())
    private var worker: Thread? = null

    fun setFrequency(hz: Float) {
        targetFreqHz.set(ToneGeneratorLogic.clampFrequency(hz).toDouble())
    }

    fun start(initialHz: Float): Boolean {
        setFrequency(initialHz)
        if (!running.compareAndSet(false, true)) return true
        val sampleRate = 44_100
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) {
            running.set(false)
            return false
        }
        val bufferSize = maxOf(minBuf, 2048 * 2)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferSize)
                .build()
        } catch (_: Exception) {
            running.set(false)
            return false
        }

        val chunkSamples = 1024
        val pcm = ShortArray(chunkSamples)
        worker = Thread({
            var phase = 0.0
            var smoothedAmp = 0.0
            try {
                track.play()
                while (running.get()) {
                    val freq = targetFreqHz.get()
                    val phaseInc = (2.0 * PI * freq) / sampleRate
                    for (i in 0 until chunkSamples) {
                        smoothedAmp += (0.55 - smoothedAmp) * 0.008
                        val sample = sin(phase) * smoothedAmp
                        pcm[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        phase += phaseInc
                        if (phase >= 2.0 * PI) phase -= 2.0 * PI
                    }
                    track.write(pcm, 0, chunkSamples)
                }
            } catch (_: Exception) {
            } finally {
                runCatching { track.pause() }
                runCatching { track.flush() }
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }, "AeroToneEngine").apply {
            isDaemon = true
            start()
        }
        return true
    }

    fun stop() {
        running.set(false)
        worker = null
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ToneGeneratorTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val reducedMotion = AeroTheme.reducedMotion
    val tool = remember { ToolRegistry.toolById("tone_generator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var frequencyHz by remember { mutableFloatStateOf(ToneGeneratorLogic.DEFAULT_FREQUENCY_HZ) }
    var isPlaying by remember { mutableStateOf(false) }
    var wavePhase by remember { mutableFloatStateOf(0f) }

    val engine = remember { SineToneEngine() }

    LaunchedEffect(frequencyHz) {
        engine.setFrequency(frequencyHz)
    }

    LaunchedEffect(isPlaying, reducedMotion) {
        if (isPlaying && !reducedMotion) {
            while (true) {
                wavePhase = (wavePhase + 0.16f) % (2f * PI.toFloat())
                delay(16L)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            engine.stop()
        }
    }

    val sliderPos = ToneGeneratorLogic.frequencyToSlider(frequencyHz)
    val bandLabel = remember(frequencyHz) { ToneGeneratorLogic.frequencyBandLabel(frequencyHz) }
    val formattedHz = remember(frequencyHz) { ToneGeneratorLogic.formatFrequency(frequencyHz) }

    StandardToolScreen {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
            bottomSpacing = 2.dp,
        )

        AeroCard(contentPadding = PaddingValues(14.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.bg)
                    .border(1.dp, c.divider, RoundedCornerShape(12.dp)),
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 12.dp)) {
                    val midY = size.height / 2f
                    // Subtle center axis line
                    drawLine(
                        color = c.divider,
                        start = Offset(0f, midY),
                        end = Offset(size.width, midY),
                        strokeWidth = 1.dp.toPx(),
                    )
                    // Dynamic sine wave scaled logarithmically for clarity across 1 Hz - 22 kHz
                    val cycles = (1.5f + ln(frequencyHz.coerceAtLeast(1f)) * 1.15f).coerceIn(1.5f, 14f)
                    val amp = if (isPlaying) size.height * 0.38f else size.height * 0.24f
                    val path = Path()
                    val steps = 160
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps.toFloat()
                        val x = t * size.width
                        val y = midY - sin((t * cycles * 2f * PI.toFloat()) - wavePhase) * amp
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = if (isPlaying) c.accent else c.ink.copy(alpha = 0.65f),
                        style = Stroke(width = if (isPlaying) 3.dp.toPx() else 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
        }

        AeroCard(
            modifier = Modifier
                .border(
                    width = 1.5.dp,
                    color = if (isPlaying) c.accent.copy(alpha = 0.6f) else c.ink.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(16.dp),
                ),
            contentPadding = PaddingValues(vertical = 22.dp, horizontal = 16.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "FREQUENCY",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = formattedHz,
                    color = if (isPlaying) c.accent else c.ink,
                    fontFamily = AeroDot,
                    fontWeight = FontWeight.Bold,
                    fontSize = 42.sp,
                    modifier = Modifier.testTag("tone_frequency_readout"),
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.surface2)
                        .border(1.dp, c.divider, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = bandLabel,
                        color = c.ink,
                        fontFamily = AeroMono,
                        fontSize = 11.sp,
                    )
                }
            }
        }

        AeroCard {
            Slider(
                value = sliderPos,
                onValueChange = { fraction ->
                    frequencyHz = ToneGeneratorLogic.sliderToFrequency(fraction)
                },
                colors = SliderDefaults.colors(
                    thumbColor = c.accent,
                    activeTrackColor = c.accent,
                    inactiveTrackColor = c.divider,
                ),
                thumb = {
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(c.accent)
                            .border(1.dp, c.bg, RoundedCornerShape(3.dp)),
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tone_frequency_slider"),
            )
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("1 Hz", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
                Text("22 kHz", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
            }
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                StepToneButton(
                    label = "-",
                    onClick = { frequencyHz = ToneGeneratorLogic.clampFrequency(frequencyHz - ToneGeneratorLogic.coarseStepFor(frequencyHz)) },
                    modifier = Modifier.testTag("tone_step_down_coarse"),
                )
                StepToneButton(
                    label = "-1",
                    onClick = { frequencyHz = ToneGeneratorLogic.clampFrequency(frequencyHz - 1f) },
                    modifier = Modifier.testTag("tone_step_down_1"),
                )
                val playInteraction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .pressScale(playInteraction, pressedScale = 0.92f)
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) c.accent else c.ink)
                        .clickable(
                            interactionSource = playInteraction,
                            indication = ripple(),
                            onClick = {
                                if (isPlaying) {
                                    engine.stop()
                                    isPlaying = false
                                    vm.haptic(10L)
                                } else {
                                    val ok = engine.start(frequencyHz)
                                    if (ok) {
                                        isPlaying = true
                                        vm.haptic(14L)
                                    } else {
                                        vm.showToast("Unable to initialize audio output", ToastTone.ERROR)
                                    }
                                }
                            },
                        )
                        .testTag("tone_play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = if (isPlaying) "Pause tone" else "Play tone",
                        tint = if (isPlaying) c.onAccent else c.bg,
                        modifier = Modifier.size(30.dp),
                    )
                }
                StepToneButton(
                    label = "+1",
                    onClick = { frequencyHz = ToneGeneratorLogic.clampFrequency(frequencyHz + 1f) },
                    modifier = Modifier.testTag("tone_step_up_1"),
                )
                StepToneButton(
                    label = "+",
                    onClick = { frequencyHz = ToneGeneratorLogic.clampFrequency(frequencyHz + ToneGeneratorLogic.coarseStepFor(frequencyHz)) },
                    modifier = Modifier.testTag("tone_step_up_coarse"),
                )
            }
        }

        AeroCard {
            AeroSectionHeader("Presets")
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ToneGeneratorLogic.PRESETS.forEach { preset ->
                    val selected = kotlin.math.abs(frequencyHz - preset.frequencyHz) < 1f
                    AeroChip(
                        label = preset.label,
                        selected = selected,
                        onClick = {
                            frequencyHz = preset.frequencyHz
                            vm.haptic(8L)
                        },
                        modifier = Modifier.testTag("tone_preset_${preset.frequencyHz.toInt()}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun StepToneButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.92f)
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface2)
            .border(1.dp, c.divider, RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = onClick,
            ),
    ) {
        Text(
            text = label,
            color = c.ink,
            fontFamily = AeroMono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
        )
    }
}
