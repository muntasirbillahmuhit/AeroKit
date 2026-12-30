package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppView
import com.example.data.logic.ProductivityLogic
import com.example.state.AeroViewModel
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroTheme

@Composable
fun ActiveTimerBar(vm: AeroViewModel, modifier: Modifier = Modifier) {
    val c = AeroTheme.colors
    val view by vm.view.collectAsStateWithLifecycle()
    val sw by vm.stopwatch.collectAsStateWithLifecycle()
    val cd by vm.countdown.collectAsStateWithLifecycle()
    val pm by vm.pomodoro.collectAsStateWithLifecycle()
    val currentToolId = (view as? AppView.Tool)?.toolId

    val showSw = currentToolId != "stopwatch" && (sw.isRunning || sw.elapsedMs > 0L)
    val showCd = currentToolId != "countdown_timer" && (cd.isRunning || cd.finished || cd.remainingMs < cd.configuredMs)
    val showPm = currentToolId != "pomodoro_timer" && pm.hasStarted

    if (!showSw && !showCd && !showPm) return

    Column(modifier = modifier.fillMaxWidth().background(c.surface)) {
        HorizontalDivider(thickness = 1.dp, color = c.divider)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            if (showSw) {
                TimerChip(
                    label = "Stopwatch",
                    time = ProductivityLogic.formatStopwatchTime(sw.elapsedMs),
                    isRunning = sw.isRunning,
                    icon = Icons.Outlined.Timer,
                    onOpen = { vm.openTool("stopwatch") },
                    onToggle = { if (sw.isRunning) vm.swPause() else vm.swStart() },
                )
            }
            if (showCd) {
                TimerChip(
                    label = if (cd.finished) "Done" else cd.tag,
                    time = ProductivityLogic.formatCountdownTime(cd.remainingMs),
                    isRunning = cd.isRunning,
                    icon = Icons.Outlined.HourglassEmpty,
                    onOpen = { vm.openTool("countdown_timer") },
                    onToggle = {
                        when {
                            cd.finished -> vm.cdDismissFinished()
                            cd.isRunning -> vm.cdPause()
                            else -> vm.cdStart()
                        }
                    },
                )
            }
            if (showPm) {
                TimerChip(
                    label = pm.phase.label,
                    time = ProductivityLogic.formatPomodoroTime(pm.remainingSec),
                    isRunning = pm.isRunning,
                    icon = Icons.Outlined.AutoAwesome,
                    onOpen = { vm.openTool("pomodoro_timer") },
                    onToggle = { vm.pmToggle() },
                )
            }
        }
    }
}

@Composable
private fun TimerChip(
    label: String,
    time: String,
    isRunning: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
) {
    val c = AeroTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(shape)
            .background(if (isRunning) c.accent.copy(alpha = 0.1f) else c.surface2)
            .border(1.dp, if (isRunning) c.accent.copy(alpha = 0.45f) else c.divider, shape)
            .clickable(onClick = onOpen)
            .padding(start = 10.dp, end = 2.dp),
    ) {
        Icon(icon, contentDescription = null, tint = if (isRunning) c.accent else c.muted, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(label.uppercase(), color = c.muted, fontFamily = AeroMono, fontSize = 10.sp)
        Spacer(Modifier.width(8.dp))
        Text(time, color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        IconButton(onClick = onToggle) {
            Icon(
                imageVector = if (isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                contentDescription = if (isRunning) "Pause $label" else "Resume $label",
                tint = if (isRunning) c.accent else c.ink,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
