package com.example.aerokit.features.cache.service

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class AutomationResult {
    CLEAR_CACHE_CLICKED,
    UNSUPPORTED_INTERFACE,
    TIMEOUT,
    CANCELLED,
    SERVICE_UNAVAILABLE
}

/**
 * Narrowly scoped AccessibilityService that assists users in locating and pressing
 * ONLY the "Clear cache" control inside supported Android App Info / Storage settings.
 *
 * Safety Guarantees:
 * - Strictly refuses to click any node matching Clear Data / Clear Storage / Uninstall / Force Stop / Reset.
 * - Inactive unless a cleaning session explicitly arms a target package.
 * - Stops immediately when cancelled or when a screen does not expose recognized labels.
 */
class CacheCleanerAccessibilityService : AccessibilityService() {

    private var lastStorageClickAtMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
        _isConnectedFlow.value = true
        Log.i(TAG, "CacheCleanerAccessibilityService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val target = armedTargetPackage ?: return
        val root = rootInActiveWindow ?: return
        val activePkg = root.packageName?.toString().orEmpty()
        if (activePkg !in SUPPORTED_SETTINGS_PACKAGES) return

        try {
            val now = System.currentTimeMillis()
            // Step 1: Look for safe "Clear cache" control FIRST
            val clearCacheNode = findSafeClearCacheNode(root)
            if (clearCacheNode != null) {
                if (!clearCacheNode.isEnabled) {
                    // Already 0 B / disabled on Android Settings
                    completeCurrentTarget(target, AutomationResult.CLEAR_CACHE_CLICKED)
                    return
                }
                val clicked = performSafeClick(clearCacheNode)
                if (clicked) {
                    Log.i(TAG, "Clicked Clear Cache control for $target")
                    completeCurrentTarget(target, AutomationResult.CLEAR_CACHE_CLICKED)
                }
                return
            }

            // Step 2: If on App Info page, try tapping "Storage & cache" / "Storage" (rate-limited)
            if (now - lastStorageClickAtMs > 1200L) {
                val storageNode = findStorageEntryNode(root)
                if (storageNode != null) {
                    if (performSafeClick(storageNode)) {
                        lastStorageClickAtMs = now
                        Log.i(TAG, "Opened Storage section for $target")
                    }
                }
            }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Settings window detached during cache assist for $target", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Accessibility query denied during cache assist for $target", e)
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "CacheCleanerAccessibilityService interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (activeInstance === this) {
            activeInstance = null
        }
        _isConnectedFlow.value = false
        clearArm()
    }

    private fun performSafeClick(node: AccessibilityNodeInfo): Boolean {
        val label = extractNodeLabel(node)
        if (isBlockedDestructiveLabel(label)) {
            Log.w(TAG, "SAFETY BLOCK: Refused to click destructive control \"$label\"")
            return false
        }
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 4) {
            val currentLabel = extractNodeLabel(current)
            if (isBlockedDestructiveLabel(currentLabel)) {
                Log.w(TAG, "SAFETY BLOCK: Ancestor node matched destructive label \"$currentLabel\"")
                return false
            }
            if (current.isClickable && current.isEnabled) {
                return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            current = current.parent
            depth++
        }
        return false
    }

    private fun findSafeClearCacheNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val matches = mutableListOf<AccessibilityNodeInfo>()
        for (keyword in CLEAR_CACHE_LABELS) {
            val found = root.findAccessibilityNodeInfosByText(keyword)
            if (!found.isNullOrEmpty()) {
                matches.addAll(found)
            }
        }
        return matches.firstOrNull { node ->
            val label = extractNodeLabel(node)
            isSafeClearCacheLabel(label)
        }
    }

    private fun findStorageEntryNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        for (keyword in STORAGE_ENTRY_LABELS) {
            val found = root.findAccessibilityNodeInfosByText(keyword) ?: continue
            val match = found.firstOrNull { node ->
                val label = extractNodeLabel(node)
                !isBlockedDestructiveLabel(label) && STORAGE_ENTRY_LABELS.any { label.contains(it) }
            }
            if (match != null) return match
        }
        return null
    }

    private fun extractNodeLabel(node: AccessibilityNodeInfo): String {
        val text = node.text?.toString().orEmpty()
        val desc = node.contentDescription?.toString().orEmpty()
        return "$text $desc".trim().lowercase(Locale.ROOT)
    }

    companion object {
        private const val TAG = "CacheCleanerA11y"

        val SUPPORTED_SETTINGS_PACKAGES = setOf(
            "com.android.settings",
            "com.samsung.android.settings",
            "com.miui.securitycenter",
            "com.coloros.safecenter",
            "com.oplus.safecenter",
            "com.vivo.permissionmanager"
        )

        private val CLEAR_CACHE_LABELS = listOf(
            "clear cache",
            "delete cache",
            "empty cache"
        )

        private val STORAGE_ENTRY_LABELS = listOf(
            "storage & cache",
            "storage and cache",
            "storage usage",
            "storage"
        )

        internal val BLOCKED_DESTRUCTIVE_KEYWORDS = listOf(
            "clear data",
            "clear storage",
            "delete data",
            "manage space",
            "manage storage",
            "reset",
            "uninstall",
            "force stop",
            "wipe",
            "erase",
            "delete all",
            "format"
        )

        private val _isConnectedFlow = MutableStateFlow(false)
        val isConnectedFlow: StateFlow<Boolean> = _isConnectedFlow.asStateFlow()

        @Volatile
        private var activeInstance: CacheCleanerAccessibilityService? = null

        @Volatile
        private var armedTargetPackage: String? = null

        @Volatile
        private var onResultCallback: ((String, AutomationResult) -> Unit)? = null

        fun isServiceActive(): Boolean = activeInstance != null

        fun armTarget(packageName: String, onResult: (String, AutomationResult) -> Unit) {
            armedTargetPackage = packageName
            onResultCallback = onResult
            activeInstance?.lastStorageClickAtMs = 0L
        }

        fun clearArm() {
            armedTargetPackage = null
            onResultCallback = null
        }

        fun requestNavigateBack(): Boolean {
            return activeInstance?.performGlobalAction(GLOBAL_ACTION_BACK) ?: false
        }

        private fun completeCurrentTarget(packageName: String, result: AutomationResult) {
            val cb = onResultCallback
            armedTargetPackage = null
            onResultCallback = null
            cb?.invoke(packageName, result)
        }

        /**
         * Pure safety helper (unit-testable): returns true if a label could trigger
         * data loss or destructive app changes.
         */
        fun isBlockedDestructiveLabel(rawLabel: String): Boolean {
            val normalized = rawLabel.trim().lowercase(Locale.ROOT)
            if (normalized.isEmpty()) return false
            if (BLOCKED_DESTRUCTIVE_KEYWORDS.any { normalized.contains(it) }) return true
            val hasDestructiveVerb = normalized.contains("clear") ||
                normalized.contains("delete") ||
                normalized.contains("erase") ||
                normalized.contains("wipe")
            val targetsUserData = normalized.contains("data") || normalized.contains("storage")
            return hasDestructiveVerb && targetsUserData
        }

        /**
         * Pure safety helper (unit-testable): returns true ONLY for explicit Clear Cache controls
         * that contain zero destructive keywords.
         */
        fun isSafeClearCacheLabel(rawLabel: String): Boolean {
            val normalized = rawLabel.trim().lowercase(Locale.ROOT)
            if (normalized.isEmpty()) return false
            if (isBlockedDestructiveLabel(normalized)) return false
            return CLEAR_CACHE_LABELS.any { normalized.contains(it) }
        }
    }
}
