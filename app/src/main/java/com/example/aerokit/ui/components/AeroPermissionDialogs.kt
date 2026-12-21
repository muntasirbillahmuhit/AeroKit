package com.example.aerokit.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.aerokit.R
import com.example.aerokit.permissions.PermissionDialogState
import com.example.aerokit.permissions.PermissionIconType
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroReducedMotion

@Composable
fun permissionIconFor(type: PermissionIconType): ImageVector = when (type) {
    PermissionIconType.NOTIFICATIONS -> AeroVectors.Bell
    PermissionIconType.CAMERA -> AeroVectors.Camera
    PermissionIconType.MICROPHONE -> AeroVectors.Mic
    PermissionIconType.WIFI_LOCATION -> AeroVectors.WifiAnalyzer
}

@Composable
fun AeroPermissionDialogHost(
    state: PermissionDialogState,
    onAllowNotifications: () -> Unit,
    onDismissNotificationIntro: () -> Unit,
    onAllowToolPermission: (PermissionDialogState.ToolRationale) -> Unit,
    onRetryToolPermission: (PermissionDialogState.ToolDenied) -> Unit,
    onOpenSettingsFromTool: (PermissionDialogState.ToolDenied) -> Unit,
    onOpenOptionalToolFallback: (PermissionDialogState.ToolDenied) -> Unit,
    onOpenSettingsFromNotifications: () -> Unit,
    onDismiss: () -> Unit
) {
    when (state) {
        PermissionDialogState.Hidden -> Unit

        is PermissionDialogState.NotificationIntro -> {
            AeroNotificationIntroDialog(
                title = state.snapshot.requirement.title,
                description = state.snapshot.requirement.reasonSummary,
                privacyNote = state.snapshot.requirement.privacyNote,
                onAllow = onAllowNotifications,
                onNotNow = onDismissNotificationIntro
            )
        }

        is PermissionDialogState.NotificationDeniedNotice -> {
            AeroNotificationDeniedDialog(
                isPermanentlyDenied = state.isPermanentlyDenied,
                onOpenSettings = onOpenSettingsFromNotifications,
                onRetry = onAllowNotifications,
                onClose = onDismiss
            )
        }

        is PermissionDialogState.ToolRationale -> {
            AeroToolPermissionRationaleDialog(
                state = state,
                onAllow = { onAllowToolPermission(state) },
                onCancel = onDismiss
            )
        }

        is PermissionDialogState.ToolDenied -> {
            AeroToolPermissionDeniedDialog(
                state = state,
                onRetry = { onRetryToolPermission(state) },
                onOpenSettings = { onOpenSettingsFromTool(state) },
                onContinueOptional = { onOpenOptionalToolFallback(state) },
                onCancel = onDismiss
            )
        }
    }
}

@Composable
private fun AeroPermissionModalFrame(
    eyebrow: String,
    icon: ImageVector,
    iconContentDescription: String,
    highlightAccent: Boolean,
    onDismissRequest: () -> Unit,
    dismissOnClickOutside: Boolean = true,
    testTag: String,
    content: @Composable () -> Unit
) {
    val palette = AeroThemeTokens.palette
    val reducedMotion = LocalAeroReducedMotion.current
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visible = true
    }

    val scale by animateFloatAsState(
        targetValue = if (visible || reducedMotion) 1f else 0.94f,
        animationSpec = if (reducedMotion) snap() else tween(180, easing = FastOutSlowInEasing),
        label = "permission_modal_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible || reducedMotion) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(160, easing = FastOutSlowInEasing),
        label = "permission_modal_alpha"
    )

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = dismissOnClickOutside
        )
    ) {
        AeroCard(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                }
                .testTag(testTag),
            cornerRadius = 24.dp,
            backgroundColor = palette.surface,
            borderColor = if (highlightAccent) palette.accent.copy(alpha = 0.4f) else palette.divider,
            contentPadding = PaddingValues(22.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (highlightAccent) palette.accent.copy(alpha = 0.12f)
                                else palette.surfaceSecondary
                            )
                            .border(
                                width = 1.dp,
                                color = if (highlightAccent) palette.accent.copy(alpha = 0.35f)
                                else palette.divider,
                                shape = RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = iconContentDescription,
                            tint = if (highlightAccent) palette.accent else palette.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceSecondary)
                            .border(1.dp, palette.divider, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (highlightAccent) palette.accent else palette.textSecondary)
                        )
                        Text(
                            text = eyebrow,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.9.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                content()
            }
        }
    }
}

@Composable
private fun AeroNotificationIntroDialog(
    title: String,
    description: String,
    privacyNote: String,
    onAllow: () -> Unit,
    onNotNow: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    AeroPermissionModalFrame(
        eyebrow = stringResource(R.string.permission_eyebrow_notifications),
        icon = AeroVectors.Bell,
        iconContentDescription = "Notifications permission",
        highlightAccent = true,
        onDismissRequest = onNotNow,
        dismissOnClickOutside = false,
        testTag = "notification_intro_dialog"
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(12.dp))
        AeroPermissionPrivacyRow(text = privacyNote)
        Spacer(modifier = Modifier.height(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AeroPrimaryButton(
                onClick = onAllow,
                useAccent = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("notification_intro_allow_button")
            ) {
                Text(stringResource(R.string.permission_action_allow_notifications))
            }
            AeroSecondaryButton(
                onClick = onNotNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("notification_intro_not_now_button")
            ) {
                Text(stringResource(R.string.permission_action_not_now))
            }
        }
    }
}

@Composable
private fun AeroNotificationDeniedDialog(
    isPermanentlyDenied: Boolean,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    AeroPermissionModalFrame(
        eyebrow = if (isPermanentlyDenied) "SETTINGS REQUIRED" else "NOTIFICATIONS OFF",
        icon = AeroVectors.Bell,
        iconContentDescription = "Notifications disabled",
        highlightAccent = false,
        onDismissRequest = onClose,
        testTag = "notification_denied_dialog"
    ) {
        Text(
            text = stringResource(R.string.permission_notifications_off_title),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isPermanentlyDenied) {
                stringResource(R.string.permission_notifications_permanently_denied_body)
            } else {
                stringResource(R.string.permission_notifications_denied_body)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AeroPrimaryButton(
                onClick = if (isPermanentlyDenied) onOpenSettings else onRetry,
                useAccent = isPermanentlyDenied,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(
                        if (isPermanentlyDenied) "notification_denied_settings_button"
                        else "notification_denied_retry_button"
                    )
            ) {
                Text(
                    if (isPermanentlyDenied) stringResource(R.string.permission_action_open_settings)
                    else stringResource(R.string.permission_action_allow_notifications)
                )
            }
            AeroSecondaryButton(
                onClick = onClose,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("notification_denied_close_button")
            ) {
                Text(stringResource(R.string.permission_action_continue_app))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AeroToolPermissionRationaleDialog(
    state: PermissionDialogState.ToolRationale,
    onAllow: () -> Unit,
    onCancel: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    val req = state.snapshot.requirement
    AeroPermissionModalFrame(
        eyebrow = if (state.snapshot.wasExternallyRevoked) "PERMISSION REVOKED" else "FIRST-TIME ACCESS",
        icon = permissionIconFor(req.iconType),
        iconContentDescription = "${req.toolDisplayName} permission icon",
        highlightAccent = true,
        onDismissRequest = onCancel,
        testTag = "tool_permission_rationale_dialog"
    ) {
        Text(
            text = if (state.snapshot.wasExternallyRevoked) {
                "${req.title} Turned Off"
            } else {
                "Allow ${req.title}"
            },
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = state.tool.name.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AeroMonoFontFamily,
                letterSpacing = 1.sp
            ),
            color = palette.accent
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (state.snapshot.wasExternallyRevoked) {
                "${req.reasonSummary} This permission was previously removed in Android Settings."
            } else {
                req.reasonSummary
            },
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            req.permissionLabels.forEach { label ->
                AeroBadgePill(label = label, highlighted = false)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        AeroPermissionPrivacyRow(text = req.privacyNote)
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AeroSecondaryButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .testTag("tool_permission_cancel_button")
            ) {
                Text(stringResource(R.string.permission_action_cancel))
            }
            AeroPrimaryButton(
                onClick = onAllow,
                useAccent = true,
                modifier = Modifier
                    .weight(1.35f)
                    .testTag("tool_permission_allow_button")
            ) {
                Text(stringResource(R.string.permission_action_allow_permission))
            }
        }
    }
}

@Composable
private fun AeroToolPermissionDeniedDialog(
    state: PermissionDialogState.ToolDenied,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onContinueOptional: () -> Unit,
    onCancel: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    val req = state.snapshot.requirement
    AeroPermissionModalFrame(
        eyebrow = if (state.isPermanentlyDenied) "SETTINGS REQUIRED" else "PERMISSION DENIED",
        icon = permissionIconFor(req.iconType),
        iconContentDescription = "${req.toolDisplayName} permission denied",
        highlightAccent = state.isPermanentlyDenied,
        onDismissRequest = onCancel,
        testTag = "tool_permission_denied_dialog"
    ) {
        Text(
            text = if (state.isPermanentlyDenied) {
                "Enable ${req.title} in Settings"
            } else {
                "${req.title} Needed"
            },
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (state.isPermanentlyDenied) {
                "Android no longer shows the permission prompt for ${state.tool.name}. Open AeroKit App Settings, go to Permissions, and enable ${req.title} to continue."
            } else {
                "${state.tool.name} needs ${req.title.lowercase()} to work properly. ${req.privacyNote}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AeroSecondaryButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tool_permission_denied_cancel_button")
                ) {
                    Text(stringResource(R.string.permission_action_cancel))
                }
                AeroPrimaryButton(
                    onClick = if (state.isPermanentlyDenied) onOpenSettings else onRetry,
                    useAccent = true,
                    modifier = Modifier
                        .weight(1.35f)
                        .testTag(
                            if (state.isPermanentlyDenied) "tool_permission_open_settings_button"
                            else "tool_permission_retry_button"
                        )
                ) {
                    Text(
                        if (state.isPermanentlyDenied) stringResource(R.string.permission_action_open_settings)
                        else stringResource(R.string.permission_action_allow_permission)
                    )
                }
            }
            if (req.isOptional && !req.optionalFallbackLabel.isNullOrBlank()) {
                TextButton(
                    onClick = onContinueOptional,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("tool_permission_fallback_button")
                ) {
                    Text(
                        text = req.optionalFallbackLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun AeroPermissionPrivacyRow(text: String) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceSecondary)
            .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = AeroVectors.Shield,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
            color = palette.textSecondary
        )
    }
}
