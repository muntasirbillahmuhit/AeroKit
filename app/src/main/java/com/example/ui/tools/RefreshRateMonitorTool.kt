package com.example.ui.tools

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.Display
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToolRegistry
import com.example.data.logic.RefreshRateStatsTracker
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlin.math.abs

private data class DisplayModeSummary(
    val modeId: Int,
    val width: Int,
    val height: Int,
    val refreshRateHz: Float,
    val isActive: Boolean,
)

@Composable
fun RefreshRateMonitorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("refresh_rate_monitor")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val c = AeroTheme.colors

    val displayManager = remember(context) {
        context.getSystemService(DisplayManager::class.java)
    }

    val tracker = remember { RefreshRateStatsTracker() }
    var monitoring by remember { mutableStateOf(true) }
    var activeModeHz by remember { mutableFloatStateOf(0f) }
    var measuredFrameHz by remember { mutableStateOf<Float?>(null) }
    var minHz by remember { mutableStateOf<Float?>(null) }
    var maxHz by remember { mutableStateOf<Float?>(null) }
    var avgHz by remember { mutableStateOf<Float?>(null) }
    var sampleCount by remember { mutableIntStateOf(0) }
    var modeSwitches by remember { mutableIntStateOf(0) }
    var supportedModes by remember { mutableStateOf<List<DisplayModeSummary>>(emptyList()) }
    var isVariableRefreshDisplay by remember { mutableStateOf(false) }

    fun readDisplayState() {
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY) ?: return
        val currentMode = display.mode
        val modeHz = currentMode.refreshRate
        activeModeHz = modeHz
        if (tracker.recordReportedModeHz(modeHz)) {
            modeSwitches = tracker.modeSwitchCount
        }
        val modes = display.supportedModes.map { mode ->
            DisplayModeSummary(
                modeId = mode.modeId,
                width = mode.physicalWidth,
                height = mode.physicalHeight,
                refreshRateHz = mode.refreshRate,
                isActive = mode.modeId == currentMode.modeId,
            )
        }.sortedByDescending { it.refreshRateHz }
        supportedModes = modes
        val uniqueHz = modes.map { kotlin.math.round(it.refreshRateHz) }.distinct()
        isVariableRefreshDisplay = uniqueHz.size > 1
    }

    // Initial read & DisplayListener for dynamic mode changes
    DisposableEffect(displayManager, lifecycleOwner) {
        readDisplayState()
        val handler = Handler(Looper.getMainLooper())
        val displayListener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) {
                    readDisplayState()
                }
            }
        }
        displayManager?.registerDisplayListener(displayListener, handler)
        onDispose {
            displayManager?.unregisterDisplayListener(displayListener)
        }
    }

    // Pause Choreographer monitoring automatically when screen goes into background
    var isResumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isResumed = when (event) {
                Lifecycle.Event.ON_RESUME -> true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> false
                else -> isResumed
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Choreographer frame callback to measure actual frame delivery rate (separate from reported display mode Hz)
    DisposableEffect(monitoring, isResumed) {
        if (!monitoring || !isResumed) return@DisposableEffect onDispose {}
        val choreographer = Choreographer.getInstance()
        var lastFrameNs = 0L
        var uiTickCounter = 0

        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (lastFrameNs > 0L) {
                    val deltaNs = frameTimeNanos - lastFrameNs
                    val fps = RefreshRateStatsTracker.frameDeltaNsToHz(deltaNs)
                    if (fps != null) {
                        tracker.recordFrameRateSample(fps)
                        uiTickCounter++
                        if (uiTickCounter >= 8) {
                            uiTickCounter = 0
                            measuredFrameHz = tracker.lastHz
                            minHz = tracker.minHz
                            maxHz = tracker.maxHz
                            avgHz = tracker.averageHz
                            sampleCount = tracker.sampleCount
                        }
                    }
                }
                lastFrameNs = frameTimeNanos
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(callback)
        onDispose {
            choreographer.removeFrameCallback(callback)
        }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        ToolInfoBanner(
            text = "Reported Display Mode Hz comes from Android's active display mode. Measured Frame Delivery Rate (FPS) tracks actual Choreographer callbacks while this screen is active.",
            icon = Icons.Outlined.MonitorHeart,
        )

        // Hero Dual Readout Card
        AeroCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (isVariableRefreshDisplay) "MULTI-RATE / VRR DISPLAY" else "FIXED REFRESH DISPLAY",
                    color = if (isVariableRefreshDisplay) c.accent else c.muted,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.5.sp,
                    letterSpacing = 0.8.sp,
                )
                Text(
                    text = if (monitoring) "MONITORING" else "PAUSED",
                    color = if (monitoring) c.accent else c.muted,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.surface2)
                        .padding(14.dp),
                ) {
                    Text(
                        text = "REPORTED MODE",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.7.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = RefreshRateStatsTracker.formatHz(activeModeHz.takeIf { it > 0f }),
                        color = c.ink,
                        fontFamily = AeroDot,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.testTag("refresh_rate_reported_hz"),
                    )
                    Text(
                        text = "Display.mode.refreshRate",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 9.5.sp,
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.surface2)
                        .padding(14.dp),
                ) {
                    Text(
                        text = "MEASURED FPS",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.7.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = RefreshRateStatsTracker.formatHz(measuredFrameHz),
                        color = if (monitoring) c.accent else c.ink,
                        fontFamily = AeroDot,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.testTag("refresh_rate_measured_fps"),
                    )
                    Text(
                        text = "Choreographer frame rate",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 9.5.sp,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AeroButton(
                    text = if (monitoring) "Stop" else "Start",
                    icon = if (monitoring) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                    variant = if (monitoring) AeroButtonVariant.SECONDARY else AeroButtonVariant.ACCENT,
                    onClick = { monitoring = !monitoring },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("refresh_rate_toggle_button"),
                )
                AeroButton(
                    text = "Reset Stats",
                    icon = Icons.Outlined.Refresh,
                    variant = AeroButtonVariant.SECONDARY,
                    onClick = {
                        tracker.reset()
                        measuredFrameHz = null
                        minHz = null
                        maxHz = null
                        avgHz = null
                        sampleCount = 0
                        modeSwitches = 0
                        readDisplayState()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("refresh_rate_reset_button"),
                )
            }
        }

        // Session statistics
        AeroCard {
            AeroSectionHeader(
                title = "Session Frame Stats",
                count = "$sampleCount samples",
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ImageMetricTile("Min", RefreshRateStatsTracker.formatHz(minHz), modifier = Modifier.weight(1f))
                ImageMetricTile("Average", RefreshRateStatsTracker.formatHz(avgHz), modifier = Modifier.weight(1f))
                ImageMetricTile("Max", RefreshRateStatsTracker.formatHz(maxHz), modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            ImageMetricTile(
                label = "Reported Mode Switches",
                value = "$modeSwitches",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Supported display modes
        AeroCard {
            AeroSectionHeader(
                title = "Supported Display Modes",
                count = "${supportedModes.size}",
            )
            Spacer(Modifier.height(10.dp))
            if (supportedModes.isEmpty()) {
                Text(
                    text = "Display mode list is unavailable on this device.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 13.sp,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    supportedModes.forEach { mode ->
                        val active = mode.isActive || abs(mode.refreshRateHz - activeModeHz) < 0.25f && mode.isActive
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) c.accent.copy(alpha = 0.10f) else c.surface2)
                                .border(
                                    width = 1.dp,
                                    color = if (active) c.accent.copy(alpha = 0.45f) else c.divider,
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Column {
                                Text(
                                    text = "${mode.width} × ${mode.height}",
                                    color = c.ink,
                                    fontFamily = AeroMono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                )
                                Text(
                                    text = "Mode #${mode.modeId}" + if (active) " · Active" else "",
                                    color = if (active) c.accent else c.muted,
                                    fontFamily = AeroMono,
                                    fontSize = 10.sp,
                                )
                            }
                            Text(
                                text = RefreshRateStatsTracker.formatHz(mode.refreshRateHz),
                                color = if (active) c.accent else c.ink,
                                fontFamily = AeroMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                }
            }
        }
    }
}
