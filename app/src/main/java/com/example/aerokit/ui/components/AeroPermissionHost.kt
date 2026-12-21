package com.example.aerokit.ui.components

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.permissions.AeroPermissionRequirement
import com.example.aerokit.permissions.PermissionDecision
import com.example.aerokit.permissions.PermissionDialogState
import com.example.aerokit.permissions.SmartPermissionManager
import com.example.aerokit.permissions.findActivity

/**
 * Centralized navigation & permission action controller exposed via [LocalPermissionNavigator].
 */
@Stable
class AeroPermissionNavigator(
    val openRoute: (String) -> Unit,
    val requestRequirement: (AeroPermissionRequirement, onGranted: (() -> Unit)?) -> Unit,
    val requestNotifications: () -> Unit,
    val openAppSettings: () -> Unit
)

val LocalPermissionNavigator = compositionLocalOf<AeroPermissionNavigator?> { null }

/**
 * Hosts the centralized Smart Permission flow around the app's NavHost.
 *
 * Responsibilities:
 * - Presents the first-launch notification introduction once (Android 13+ only).
 * - Intercepts permission-dependent tool navigation to show tool-specific rationale
 *   before launching the official Android runtime permission prompt.
 * - Automatically navigates to the intended tool when permission is granted (either
 *   via the native prompt or after returning from Android App Settings).
 * - Survives configuration changes via [rememberSaveable] and guards against duplicate requests.
 */
@Composable
fun AeroPermissionHost(
    onNavigateDirect: (String) -> Unit,
    content: @Composable (AeroPermissionNavigator) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = remember(context) { context.findActivity() }

    var dialogState by remember { mutableStateOf<PermissionDialogState>(PermissionDialogState.Hidden) }

    // Survive configuration changes while a native permission dialog or Settings screen is open.
    var activeRequestId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingToolId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRoute by rememberSaveable { mutableStateOf<String?>(null) }
    var awaitingSettingsReturn by rememberSaveable { mutableStateOf(false) }

    val customOnGrantedRef = remember { mutableStateOf<(() -> Unit)?>(null) }

    fun clearPending() {
        activeRequestId = null
        pendingToolId = null
        pendingRoute = null
        awaitingSettingsReturn = false
        customOnGrantedRef.value = null
    }

    fun handleResult(results: Map<String, Boolean>) {
        val reqId = activeRequestId ?: return
        val requirement = if (reqId == SmartPermissionManager.KEY_NOTIFICATIONS) {
            SmartPermissionManager.notificationRequirement
        } else {
            SmartPermissionManager.requirementForTool(reqId)
        } ?: run {
            SmartPermissionManager.endRequest(reqId)
            clearPending()
            return
        }

        val updatedSnapshot = SmartPermissionManager.recordPermissionResult(
            context = context,
            requirement = requirement,
            results = results,
            activity = activity
        )

        val routeToOpen = pendingRoute
        val toolIdToOpen = pendingToolId
        val customCallback = customOnGrantedRef.value

        if (updatedSnapshot.isGrantedOrNotRequired) {
            dialogState = PermissionDialogState.Hidden
            clearPending()
            if (routeToOpen != null) {
                onNavigateDirect(routeToOpen)
            } else {
                customCallback?.invoke()
            }
        } else if (reqId == SmartPermissionManager.KEY_NOTIFICATIONS) {
            clearPending()
            dialogState = PermissionDialogState.NotificationDeniedNotice(
                snapshot = updatedSnapshot,
                isPermanentlyDenied = updatedSnapshot.isPermanentlyDenied
            )
        } else {
            val tool = toolIdToOpen?.let { ToolRegistry.toolById(it) }
            if (tool != null && routeToOpen != null) {
                // Keep the user inside AeroKit with a clear explanation and recovery options.
                activeRequestId = null
                awaitingSettingsReturn = false
                dialogState = PermissionDialogState.ToolDenied(
                    tool = tool,
                    targetRoute = routeToOpen,
                    snapshot = updatedSnapshot,
                    isPermanentlyDenied = updatedSnapshot.isPermanentlyDenied
                )
            } else {
                clearPending()
                dialogState = PermissionDialogState.Hidden
            }
        }
    }

    val singlePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val reqId = activeRequestId
        val permName = if (reqId == SmartPermissionManager.KEY_NOTIFICATIONS) {
            SmartPermissionManager.notificationRequirement.resolvePermissions(Build.VERSION.SDK_INT).firstOrNull()
        } else {
            reqId?.let { SmartPermissionManager.requirementForTool(it)?.resolvePermissions?.invoke(Build.VERSION.SDK_INT)?.firstOrNull() }
        }
        val map = if (permName != null) mapOf(permName to granted) else emptyMap()
        handleResult(map)
    }

    val multiPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { resultMap ->
        handleResult(resultMap)
    }

    fun launchNativeRequest(requirement: AeroPermissionRequirement) {
        val permissions = requirement.resolvePermissions(Build.VERSION.SDK_INT)
        if (permissions.isEmpty()) {
            val routeToOpen = pendingRoute
            val callback = customOnGrantedRef.value
            dialogState = PermissionDialogState.Hidden
            clearPending()
            if (routeToOpen != null) {
                onNavigateDirect(routeToOpen)
            } else {
                callback?.invoke()
            }
            return
        }
        if (!SmartPermissionManager.tryBeginRequest(requirement.id)) return
        activeRequestId = requirement.id
        runCatching {
            if (permissions.size == 1) {
                singlePermissionLauncher.launch(permissions.first())
            } else {
                multiPermissionLauncher.launch(permissions.toTypedArray())
            }
        }.onFailure {
            SmartPermissionManager.endRequest(requirement.id)
            activeRequestId = null
        }
    }

    // Check first-launch notification permission once on Android 13+ (API 33+).
    LaunchedEffect(context) {
        SmartPermissionManager.ensureLoaded(context)
        if (dialogState is PermissionDialogState.Hidden &&
            SmartPermissionManager.shouldShowNotificationIntro(context)
        ) {
            val snapshot = SmartPermissionManager.evaluateSnapshot(
                context = context,
                requirement = SmartPermissionManager.notificationRequirement,
                activity = activity
            )
            dialogState = PermissionDialogState.NotificationIntro(snapshot)
        }
    }

    // Detect permission grants or revocations when returning from Android App Settings.
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                SmartPermissionManager.refreshSnapshots(context, activity)
                if (awaitingSettingsReturn) {
                    val toolId = pendingToolId
                    val route = pendingRoute
                    val currentDialog = dialogState
                    if (currentDialog is PermissionDialogState.ToolDenied && toolId != null && route != null) {
                        val updated = SmartPermissionManager.evaluateSnapshot(
                            context = context,
                            requirement = currentDialog.snapshot.requirement,
                            activity = activity
                        )
                        if (updated.isGrantedOrNotRequired) {
                            dialogState = PermissionDialogState.Hidden
                            clearPending()
                            onNavigateDirect(route)
                        } else {
                            awaitingSettingsReturn = false
                            dialogState = currentDialog.copy(
                                snapshot = updated,
                                isPermanentlyDenied = updated.isPermanentlyDenied
                            )
                        }
                    } else if (currentDialog is PermissionDialogState.NotificationDeniedNotice) {
                        val updated = SmartPermissionManager.evaluateSnapshot(
                            context = context,
                            requirement = SmartPermissionManager.notificationRequirement,
                            activity = activity
                        )
                        awaitingSettingsReturn = false
                        dialogState = if (updated.isGrantedOrNotRequired) {
                            clearPending()
                            PermissionDialogState.Hidden
                        } else {
                            currentDialog.copy(
                                snapshot = updated,
                                isPermanentlyDenied = updated.isPermanentlyDenied
                            )
                        }
                    } else {
                        awaitingSettingsReturn = false
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (activity?.isChangingConfigurations != true && activeRequestId != null) {
                SmartPermissionManager.endRequest(activeRequestId)
            }
        }
    }

    val navigator = remember(context, activity) {
        AeroPermissionNavigator(
            openRoute = { route ->
                val match = SmartPermissionManager.requirementForRoute(route)
                if (match == null) {
                    onNavigateDirect(route)
                    return@AeroPermissionNavigator
                }
                val (tool, requirement) = match
                val snapshot = SmartPermissionManager.evaluateSnapshot(
                    context = context,
                    requirement = requirement,
                    activity = activity
                )
                if (snapshot.isGrantedOrNotRequired) {
                    onNavigateDirect(route)
                } else if (!SmartPermissionManager.isRequestInFlight()) {
                    pendingToolId = tool.id
                    pendingRoute = route
                    customOnGrantedRef.value = null
                    dialogState = if (snapshot.isPermanentlyDenied && !snapshot.wasExternallyRevoked) {
                        PermissionDialogState.ToolDenied(
                            tool = tool,
                            targetRoute = route,
                            snapshot = snapshot,
                            isPermanentlyDenied = true
                        )
                    } else {
                        PermissionDialogState.ToolRationale(
                            tool = tool,
                            targetRoute = route,
                            snapshot = snapshot
                        )
                    }
                }
            },
            requestRequirement = { requirement, onGranted ->
                val snapshot = SmartPermissionManager.evaluateSnapshot(
                    context = context,
                    requirement = requirement,
                    activity = activity
                )
                if (snapshot.isGrantedOrNotRequired) {
                    onGranted?.invoke()
                } else if (!SmartPermissionManager.isRequestInFlight()) {
                    pendingToolId = null
                    pendingRoute = null
                    customOnGrantedRef.value = onGranted
                    if (snapshot.isPermanentlyDenied && !snapshot.wasExternallyRevoked) {
                        val tool = ToolRegistry.toolById(requirement.id)
                        if (tool != null) {
                            dialogState = PermissionDialogState.ToolDenied(
                                tool = tool,
                                targetRoute = tool.route,
                                snapshot = snapshot,
                                isPermanentlyDenied = true
                            )
                        } else {
                            awaitingSettingsReturn = true
                            SmartPermissionManager.openAppSettings(context)
                        }
                    } else {
                        launchNativeRequest(requirement)
                    }
                }
            },
            requestNotifications = {
                val snapshot = SmartPermissionManager.evaluateSnapshot(
                    context = context,
                    requirement = SmartPermissionManager.notificationRequirement,
                    activity = activity
                )
                when {
                    snapshot.isGrantedOrNotRequired -> Unit
                    snapshot.isPermanentlyDenied -> {
                        awaitingSettingsReturn = true
                        dialogState = PermissionDialogState.NotificationDeniedNotice(
                            snapshot = snapshot,
                            isPermanentlyDenied = true
                        )
                    }
                    !SmartPermissionManager.isRequestInFlight() -> {
                        pendingToolId = null
                        pendingRoute = null
                        customOnGrantedRef.value = null
                        launchNativeRequest(SmartPermissionManager.notificationRequirement)
                    }
                }
            },
            openAppSettings = {
                awaitingSettingsReturn = true
                SmartPermissionManager.openAppSettings(context)
            }
        )
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalPermissionNavigator provides navigator) {
        content(navigator)
        AeroPermissionDialogHost(
            state = dialogState,
            onAllowNotifications = {
                SmartPermissionManager.markNotificationIntroHandled(
                    context = context,
                    decision = PermissionDecision.DENIED
                )
                dialogState = PermissionDialogState.Hidden
                launchNativeRequest(SmartPermissionManager.notificationRequirement)
            },
            onDismissNotificationIntro = {
                SmartPermissionManager.markNotificationIntroHandled(
                    context = context,
                    decision = PermissionDecision.NOT_NOW
                )
                clearPending()
                dialogState = PermissionDialogState.Hidden
            },
            onAllowToolPermission = { rationale ->
                pendingToolId = rationale.tool.id
                pendingRoute = rationale.targetRoute
                dialogState = PermissionDialogState.Hidden
                launchNativeRequest(rationale.snapshot.requirement)
            },
            onRetryToolPermission = { denied ->
                pendingToolId = denied.tool.id
                pendingRoute = denied.targetRoute
                dialogState = PermissionDialogState.Hidden
                launchNativeRequest(denied.snapshot.requirement)
            },
            onOpenSettingsFromTool = { denied ->
                pendingToolId = denied.tool.id
                pendingRoute = denied.targetRoute
                awaitingSettingsReturn = true
                SmartPermissionManager.openAppSettings(context)
            },
            onOpenOptionalToolFallback = { denied ->
                val route = denied.targetRoute
                dialogState = PermissionDialogState.Hidden
                clearPending()
                onNavigateDirect(route)
            },
            onOpenSettingsFromNotifications = {
                awaitingSettingsReturn = true
                SmartPermissionManager.openAppSettings(context)
            },
            onDismiss = {
                clearPending()
                dialogState = PermissionDialogState.Hidden
            }
        )
    }
}
