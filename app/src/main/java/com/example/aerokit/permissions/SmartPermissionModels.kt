package com.example.aerokit.permissions

import androidx.compose.runtime.Immutable
import com.example.aerokit.data.AeroToolItem

/**
 * Persisted user decision state for a permission group.
 */
enum class PermissionDecision(val storageKey: String) {
    NOT_ASKED("not_asked"),
    ALLOWED("allowed"),
    NOT_NOW("not_now"),
    DENIED("denied"),
    PERMANENTLY_DENIED("permanently_denied");

    companion object {
        fun fromStorageKey(key: String?): PermissionDecision =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: NOT_ASKED
    }
}

enum class PermissionIconType {
    NOTIFICATIONS,
    CAMERA,
    MICROPHONE,
    WIFI_LOCATION
}

enum class AeroPermissionStatus {
    /** No runtime permission is required on the current Android OS version. */
    NOT_REQUIRED,

    /** All required permissions are currently granted by Android. */
    GRANTED,

    /** Missing permission(s) and the user has not been prompted yet. */
    NOT_REQUESTED,

    /** Missing permission(s), previously denied, and Android permits prompting again. */
    DENIED_RETRYABLE,

    /** Missing permission(s) and Android will no longer show a native dialog. */
    PERMANENTLY_DENIED
}

@Immutable
data class PersistedPermissionRecord(
    val key: String,
    val hasBeenPrompted: Boolean = false,
    val denialCount: Int = 0,
    val lastDecision: PermissionDecision = PermissionDecision.NOT_ASKED,
    val lastUpdatedMillis: Long = 0L
)

data class AeroPermissionRequirement(
    val id: String,
    val title: String,
    val toolDisplayName: String,
    val iconType: PermissionIconType,
    val reasonSummary: String,
    val privacyNote: String,
    val permissionLabels: List<String>,
    val isOptional: Boolean = false,
    val optionalFallbackLabel: String? = null,
    val minSdkForRuntime: Int = 23,
    val resolvePermissions: (sdkInt: Int) -> List<String>,
    val isSatisfiedBy: (grantedPermissions: Set<String>, sdkInt: Int) -> Boolean = { granted, sdkInt ->
        val needed = resolvePermissions(sdkInt)
        needed.isEmpty() || needed.all { it in granted }
    }
)

@Immutable
data class PermissionSnapshot(
    val requirement: AeroPermissionRequirement,
    val requiredPermissions: List<String>,
    val grantedPermissions: Set<String>,
    val missingPermissions: List<String>,
    val status: AeroPermissionStatus,
    val hasBeenPrompted: Boolean,
    val denialCount: Int,
    val lastDecision: PermissionDecision,
    val wasExternallyRevoked: Boolean = false
) {
    val isGrantedOrNotRequired: Boolean
        get() = status == AeroPermissionStatus.GRANTED || status == AeroPermissionStatus.NOT_REQUIRED

    val isPermanentlyDenied: Boolean
        get() = status == AeroPermissionStatus.PERMANENTLY_DENIED

    val statusBadgeLabel: String
        get() = when (status) {
            AeroPermissionStatus.NOT_REQUIRED -> "SYSTEM"
            AeroPermissionStatus.GRANTED -> "ALLOWED"
            AeroPermissionStatus.NOT_REQUESTED -> "NOT SET"
            AeroPermissionStatus.DENIED_RETRYABLE -> "DENIED"
            AeroPermissionStatus.PERMANENTLY_DENIED -> "SETTINGS"
        }
}

sealed interface PermissionDialogState {
    data object Hidden : PermissionDialogState

    data class NotificationIntro(
        val snapshot: PermissionSnapshot
    ) : PermissionDialogState

    data class NotificationDeniedNotice(
        val snapshot: PermissionSnapshot,
        val isPermanentlyDenied: Boolean
    ) : PermissionDialogState

    data class ToolRationale(
        val tool: AeroToolItem,
        val targetRoute: String,
        val snapshot: PermissionSnapshot
    ) : PermissionDialogState

    data class ToolDenied(
        val tool: AeroToolItem,
        val targetRoute: String,
        val snapshot: PermissionSnapshot,
        val isPermanentlyDenied: Boolean
    ) : PermissionDialogState
}
