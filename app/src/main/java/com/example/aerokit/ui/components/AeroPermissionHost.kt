package com.example.aerokit.ui.components

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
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
import com.example.aerokit.permissions.AeroPermissionRequirement
import com.example.aerokit.permissions.SmartPermissionManager
import com.example.aerokit.permissions.findActivity

/**
 * Centralized navigation & native Android permission controller exposed via [LocalPermissionNavigator].
 * Never displays custom permission popups or pre-permission onboarding screens.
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
 * Hosts AeroKit's centralized, popup-free native Android permission launcher around the NavHost.
 *
 * Behavior:
 * - Never requests any permissions at app launch.
 * - On first-time access to a permission-dependent tool with available hardware, launches the
 *   official Android native permission dialog directly — no intermediate rationale popup.
 * - Always opens the destination tool after the native dialog resolves (granted or denied), so
 *   optional fallbacks and settings links remain accessible without locking users out.
 * - Respects prior denials: never auto-prompts again on subsequent visits.
 * - Opens Android App Settings only when the user explicitly requests a permanently denied permission.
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

    // Survive configuration changes while a native Android permission dialog is visible.
    var activeRequestId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRoute by rememberSaveable { mutableStateOf<String?>(null) }
    val customOnGrantedRef = remember { mutableStateOf<(() -> Unit)?>(null) }

    fun clearPending() {
        activeRequestId = null
        pendingRoute = null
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
            val routeToOpen = pendingRoute
            clearPending()
            if (routeToOpen != null) onNavigateDirect(routeToOpen)
            return
        }

        val updatedSnapshot = SmartPermissionManager.recordPermissionResult(
            context = context,
            requirement = requirement,
            results = results,
            activity = activity
        )

        val routeToOpen = pendingRoute
        val customCallback = customOnGrantedRef.value
        clearPending()

        // Always continue into the intended tool after the native dialog finishes;
        // each tool gracefully handles denied states and shows its own fallback UI.
        if (routeToOpen != null) {
            onNavigateDirect(routeToOpen)
        } else if (updatedSnapshot.isGrantedOrNotRequired) {
            customCallback?.invoke()
        }
    }

    val singlePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val reqId = activeRequestId
        val permName = if (reqId == SmartPermissionManager.KEY_NOTIFICATIONS) {
            SmartPermissionManager.notificationRequirement.resolvePermissions(Build.VERSION.SDK_INT).firstOrNull()
        } else {
            reqId?.let {
                SmartPermissionManager.requirementForTool(it)
                    ?.resolvePermissions
                    ?.invoke(Build.VERSION.SDK_INT)
                    ?.firstOrNull()
            }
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
        if (permissions.isEmpty() || !SmartPermissionManager.isHardwareAvailable(context, requirement)) {
            val routeToOpen = pendingRoute
            val callback = customOnGrantedRef.value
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
            val routeToOpen = pendingRoute
            clearPending()
            if (routeToOpen != null) {
                onNavigateDirect(routeToOpen)
            }
        }
    }

    // Refresh permission snapshots on resume to pick up changes made in Android Settings.
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                SmartPermissionManager.refreshSnapshots(context, activity)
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
                val (_, requirement) = match
                val shouldPromptNow = SmartPermissionManager.shouldAutoRequestOnFirstUse(
                    context = context,
                    requirement = requirement,
                    activity = activity
                )
                if (shouldPromptNow) {
                    pendingRoute = route
                    customOnGrantedRef.value = null
                    launchNativeRequest(requirement)
                } else {
                    // Already granted, hardware unavailable, not required, or previously denied — open directly.
                    onNavigateDirect(route)
                }
            },
            requestRequirement = { requirement, onGranted ->
                val snapshot = SmartPermissionManager.evaluateSnapshot(
                    context = context,
                    requirement = requirement,
                    activity = activity
                )
                when {
                    snapshot.isGrantedOrNotRequired -> onGranted?.invoke()
                    !SmartPermissionManager.isHardwareAvailable(context, requirement) -> Unit
                    snapshot.isPermanentlyDenied && !snapshot.wasExternallyRevoked -> {
                        SmartPermissionManager.openAppSettings(context)
                    }
                    !SmartPermissionManager.isRequestInFlight() -> {
                        pendingRoute = null
                        customOnGrantedRef.value = onGranted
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
                    snapshot.isPermanentlyDenied && !snapshot.wasExternallyRevoked -> {
                        SmartPermissionManager.openAppSettings(context)
                    }
                    !SmartPermissionManager.isRequestInFlight() -> {
                        pendingRoute = null
                        customOnGrantedRef.value = null
                        launchNativeRequest(SmartPermissionManager.notificationRequirement)
                    }
                }
            },
            openAppSettings = {
                SmartPermissionManager.openAppSettings(context)
            }
        )
    }

    CompositionLocalProvider(LocalPermissionNavigator provides navigator) {
        content(navigator)
    }
}
