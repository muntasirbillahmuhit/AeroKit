package com.example.aerokit.permissions

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.aerokit.data.NetworkDiagnosticsRepository
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.util.findHostActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Centralized runtime permission manager for AeroKit.
 *
 * Uses official Android runtime permission APIs directly with zero custom pre-permission popups.
 * - Maps permission-dependent tools to their genuinely required, version-aware permissions.
 * - Checks hardware availability before prompting so unsupported devices fail gracefully.
 * - Tracks granted, denied-retryable, permanently denied, and externally revoked states.
 * - Guards against duplicate overlapping native system permission dialogs.
 */
object SmartPermissionManager {
    private const val PREFS_NAME = "aerokit_permission_prefs"
    private const val KEY_RECORDS_JSON = "permission_records_json"

    const val KEY_NOTIFICATIONS = "notifications"
    const val TOOL_ID_QR_SCANNER = "qr_scanner"
    const val TOOL_ID_SOUND_METER = "sound_meter"
    const val TOOL_ID_WIFI_ANALYZER = "wifi_analyzer"

    val notificationRequirement = AeroPermissionRequirement(
        id = KEY_NOTIFICATIONS,
        title = "Notifications",
        toolDisplayName = "Timer & Focus Alerts",
        iconType = PermissionIconType.NOTIFICATIONS,
        permissionLabels = listOf("POST_NOTIFICATIONS"),
        isOptional = true,
        minSdkForRuntime = Build.VERSION_CODES.TIRAMISU,
        resolvePermissions = { sdkInt ->
            if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
                listOf(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                emptyList()
            }
        }
    )

    val qrScannerRequirement = AeroPermissionRequirement(
        id = TOOL_ID_QR_SCANNER,
        title = "Camera",
        toolDisplayName = "QR Scanner",
        iconType = PermissionIconType.CAMERA,
        permissionLabels = listOf("CAMERA"),
        isOptional = true,
        resolvePermissions = { listOf(Manifest.permission.CAMERA) }
    )

    val soundMeterRequirement = AeroPermissionRequirement(
        id = TOOL_ID_SOUND_METER,
        title = "Microphone",
        toolDisplayName = "Sound Meter",
        iconType = PermissionIconType.MICROPHONE,
        permissionLabels = listOf("RECORD_AUDIO"),
        isOptional = false,
        resolvePermissions = { listOf(Manifest.permission.RECORD_AUDIO) }
    )

    val wifiAnalyzerRequirement = AeroPermissionRequirement(
        id = TOOL_ID_WIFI_ANALYZER,
        title = "Wi-Fi & Location",
        toolDisplayName = "Wi-Fi Analyzer",
        iconType = PermissionIconType.WIFI_LOCATION,
        permissionLabels = listOf("NEARBY WI-FI (13+)", "FINE LOCATION", "COARSE LOCATION"),
        isOptional = true,
        resolvePermissions = { sdkInt ->
            NetworkDiagnosticsRepository.requiredWifiPermissions(sdkInt).toList()
        },
        isSatisfiedBy = { granted, sdkInt ->
            if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.NEARBY_WIFI_DEVICES in granted &&
                    Manifest.permission.ACCESS_FINE_LOCATION in granted
            } else {
                Manifest.permission.ACCESS_FINE_LOCATION in granted
            }
        }
    )

    /**
     * Authoritative mapping from tool IDs to their genuinely required runtime permissions.
     * Tools not listed here (Flashlight via CameraManager.setTorchMode, Compass, Vibration Meter,
     * Device Info, Image/PDF pickers via Photo Picker/SAF, etc.) require zero runtime permissions.
     */
    private val toolRequirementsMap: Map<String, AeroPermissionRequirement> = mapOf(
        TOOL_ID_QR_SCANNER to qrScannerRequirement,
        TOOL_ID_SOUND_METER to soundMeterRequirement,
        TOOL_ID_WIFI_ANALYZER to wifiAnalyzerRequirement
    )

    private val lock = Any()
    @Volatile
    private var loaded = false
    @Volatile
    private var inFlightRequestKey: String? = null

    private val _recordsFlow = MutableStateFlow<Map<String, PersistedPermissionRecord>>(emptyMap())
    val recordsFlow: StateFlow<Map<String, PersistedPermissionRecord>> = _recordsFlow.asStateFlow()

    /** Increments whenever persisted state or an external permission refresh happens. */
    private val _refreshVersionFlow = MutableStateFlow(0L)
    val refreshVersionFlow: StateFlow<Long> = _refreshVersionFlow.asStateFlow()

    val managedRequirements: List<AeroPermissionRequirement> = listOf(
        notificationRequirement,
        qrScannerRequirement,
        soundMeterRequirement,
        wifiAnalyzerRequirement
    )

    fun requirementForTool(toolId: String): AeroPermissionRequirement? =
        toolRequirementsMap[toolId.lowercase()]

    fun requirementForRoute(route: String): Pair<com.example.aerokit.data.AeroToolItem, AeroPermissionRequirement>? {
        val tool = ToolRegistry.tools.firstOrNull { it.route == route } ?: return null
        val req = requirementForTool(tool.id) ?: return null
        return tool to req
    }

    /**
     * Checks whether the device has the underlying hardware required for a permission-gated tool.
     * Prevents unnecessary system prompts on devices without a camera, microphone, or Wi-Fi radio.
     */
    fun isHardwareAvailable(
        context: Context,
        requirement: AeroPermissionRequirement
    ): Boolean {
        val pm = context.packageManager ?: return false
        return when (requirement.id) {
            TOOL_ID_QR_SCANNER -> pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
            TOOL_ID_SOUND_METER -> pm.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)
            TOOL_ID_WIFI_ANALYZER -> pm.hasSystemFeature(PackageManager.FEATURE_WIFI)
            else -> true
        }
    }

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val records = parseRecords(prefs.getString(KEY_RECORDS_JSON, null))
            _recordsFlow.value = records
            loaded = true
        }
    }

    fun getRecord(context: Context, key: String): PersistedPermissionRecord {
        ensureLoaded(context)
        return _recordsFlow.value[key] ?: PersistedPermissionRecord(key = key)
    }

    fun isPermissionGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /**
     * Returns true ONLY when AeroKit should automatically launch the native Android permission
     * dialog directly as the user opens/uses a feature for the first time:
     * - Hardware is available on this device.
     * - Permission is required on this Android SDK version and not yet granted.
     * - User has never been prompted for it before (respects prior denials without nagging).
     * - No other permission dialog is currently in flight.
     */
    fun shouldAutoRequestOnFirstUse(
        context: Context,
        requirement: AeroPermissionRequirement,
        activity: Activity? = context.findActivity(),
        sdkInt: Int = Build.VERSION.SDK_INT,
        hardwareAvailableOverride: Boolean? = null,
        rationaleProvider: ((String) -> Boolean)? = null
    ): Boolean {
        val hwAvailable = hardwareAvailableOverride ?: isHardwareAvailable(context, requirement)
        if (!hwAvailable) return false
        if (isRequestInFlight()) return false
        val snapshot = evaluateSnapshot(
            context = context,
            requirement = requirement,
            activity = activity,
            sdkInt = sdkInt,
            rationaleProvider = rationaleProvider
        )
        return snapshot.status == AeroPermissionStatus.NOT_REQUESTED
    }

    fun evaluateSnapshot(
        context: Context,
        requirement: AeroPermissionRequirement,
        activity: Activity? = context.findActivity(),
        sdkInt: Int = Build.VERSION.SDK_INT,
        rationaleProvider: ((String) -> Boolean)? = null
    ): PermissionSnapshot {
        ensureLoaded(context)
        val record = getRecord(context, requirement.id)
        val required = requirement.resolvePermissions(sdkInt)

        if (required.isEmpty()) {
            return PermissionSnapshot(
                requirement = requirement,
                requiredPermissions = emptyList(),
                grantedPermissions = emptySet(),
                missingPermissions = emptyList(),
                status = AeroPermissionStatus.NOT_REQUIRED,
                hasBeenPrompted = record.hasBeenPrompted,
                denialCount = record.denialCount,
                lastDecision = record.lastDecision,
                wasExternallyRevoked = false
            )
        }

        val granted = required.filter { isPermissionGranted(context, it) }.toSet()
        val missing = required.filterNot { it in granted }
        val isSatisfied = requirement.isSatisfiedBy(granted, sdkInt)

        if (isSatisfied) {
            return PermissionSnapshot(
                requirement = requirement,
                requiredPermissions = required,
                grantedPermissions = granted,
                missingPermissions = emptyList(),
                status = AeroPermissionStatus.GRANTED,
                hasBeenPrompted = record.hasBeenPrompted,
                denialCount = record.denialCount,
                lastDecision = PermissionDecision.ALLOWED,
                wasExternallyRevoked = false
            )
        }

        val wasExternallyRevoked = record.lastDecision == PermissionDecision.ALLOWED
        val checkRationale: (String) -> Boolean = rationaleProvider ?: { perm ->
            if (activity != null) {
                runCatching {
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
                }.getOrDefault(false)
            } else {
                false
            }
        }

        val status = resolveMissingStatus(
            missingPermissions = missing,
            record = record,
            wasExternallyRevoked = wasExternallyRevoked,
            hasRationaleSource = rationaleProvider != null || activity != null,
            shouldShowRationale = checkRationale
        )

        return PermissionSnapshot(
            requirement = requirement,
            requiredPermissions = required,
            grantedPermissions = granted,
            missingPermissions = missing,
            status = status,
            hasBeenPrompted = record.hasBeenPrompted,
            denialCount = record.denialCount,
            lastDecision = if (wasExternallyRevoked) PermissionDecision.DENIED else record.lastDecision,
            wasExternallyRevoked = wasExternallyRevoked
        )
    }

    internal fun resolveMissingStatus(
        missingPermissions: List<String>,
        record: PersistedPermissionRecord,
        wasExternallyRevoked: Boolean,
        hasRationaleSource: Boolean,
        shouldShowRationale: (String) -> Boolean
    ): AeroPermissionStatus {
        if (missingPermissions.isEmpty()) return AeroPermissionStatus.GRANTED
        if (!record.hasBeenPrompted) return AeroPermissionStatus.NOT_REQUESTED

        val anyRationale = hasRationaleSource && missingPermissions.any { shouldShowRationale(it) }
        return when {
            anyRationale -> AeroPermissionStatus.DENIED_RETRYABLE
            wasExternallyRevoked -> AeroPermissionStatus.DENIED_RETRYABLE
            hasRationaleSource && record.denialCount >= 1 -> AeroPermissionStatus.PERMANENTLY_DENIED
            record.lastDecision == PermissionDecision.PERMANENTLY_DENIED -> AeroPermissionStatus.PERMANENTLY_DENIED
            else -> AeroPermissionStatus.DENIED_RETRYABLE
        }
    }

    /**
     * Prevents duplicate native permission dialogs from stacking on rapid taps.
     */
    fun tryBeginRequest(key: String): Boolean {
        synchronized(lock) {
            if (inFlightRequestKey != null) return false
            inFlightRequestKey = key
            return true
        }
    }

    fun endRequest(key: String? = null) {
        synchronized(lock) {
            if (key == null || inFlightRequestKey == key) {
                inFlightRequestKey = null
            }
        }
    }

    fun isRequestInFlight(): Boolean = synchronized(lock) { inFlightRequestKey != null }

    /**
     * Persists the outcome of a native Android permission request and returns an updated snapshot.
     */
    fun recordPermissionResult(
        context: Context,
        requirement: AeroPermissionRequirement,
        results: Map<String, Boolean>,
        activity: Activity? = context.findActivity(),
        sdkInt: Int = Build.VERSION.SDK_INT,
        rationaleProvider: ((String) -> Boolean)? = null
    ): PermissionSnapshot {
        ensureLoaded(context)
        endRequest(requirement.id)

        val required = requirement.resolvePermissions(sdkInt)
        val granted = buildSet {
            required.forEach { perm ->
                val resultGranted = results[perm]
                if (resultGranted == true || (resultGranted == null && isPermissionGranted(context, perm))) {
                    add(perm)
                }
            }
        }
        val missing = required.filterNot { it in granted }
        val satisfied = requirement.isSatisfiedBy(granted, sdkInt)

        val checkRationale: (String) -> Boolean = rationaleProvider ?: { perm ->
            if (activity != null) {
                runCatching {
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
                }.getOrDefault(false)
            } else {
                false
            }
        }

        val hasRationaleSource = rationaleProvider != null || activity != null
        val anyRationale = hasRationaleSource && missing.any { checkRationale(it) }

        val updatedRecord = synchronized(lock) {
            val current = _recordsFlow.value.toMutableMap()
            val prev = current[requirement.id] ?: PersistedPermissionRecord(requirement.id)
            val newDecision = when {
                satisfied -> PermissionDecision.ALLOWED
                anyRationale -> PermissionDecision.DENIED
                hasRationaleSource -> PermissionDecision.PERMANENTLY_DENIED
                prev.denialCount >= 1 -> PermissionDecision.PERMANENTLY_DENIED
                else -> PermissionDecision.DENIED
            }
            val next = prev.copy(
                hasBeenPrompted = true,
                denialCount = if (satisfied) 0 else prev.denialCount + 1,
                lastDecision = newDecision,
                lastUpdatedMillis = System.currentTimeMillis()
            )
            current[requirement.id] = next
            _recordsFlow.value = current
            persistLocked(context, records = current)
            _refreshVersionFlow.value = _refreshVersionFlow.value + 1L
            next
        }

        val status = when {
            required.isEmpty() -> AeroPermissionStatus.NOT_REQUIRED
            satisfied -> AeroPermissionStatus.GRANTED
            updatedRecord.lastDecision == PermissionDecision.PERMANENTLY_DENIED -> AeroPermissionStatus.PERMANENTLY_DENIED
            else -> AeroPermissionStatus.DENIED_RETRYABLE
        }

        return PermissionSnapshot(
            requirement = requirement,
            requiredPermissions = required,
            grantedPermissions = granted,
            missingPermissions = missing,
            status = status,
            hasBeenPrompted = updatedRecord.hasBeenPrompted,
            denialCount = updatedRecord.denialCount,
            lastDecision = updatedRecord.lastDecision,
            wasExternallyRevoked = false
        )
    }

    /**
     * Synchronizes persisted records when returning from Android Settings or on app resume.
     */
    fun refreshSnapshots(
        context: Context,
        activity: Activity? = context.findActivity(),
        sdkInt: Int = Build.VERSION.SDK_INT
    ): List<PermissionSnapshot> {
        ensureLoaded(context)
        val snapshots = managedRequirements.map { req ->
            evaluateSnapshot(context, req, activity, sdkInt)
        }
        synchronized(lock) {
            var changed = false
            val current = _recordsFlow.value.toMutableMap()
            snapshots.forEach { snap ->
                val prev = current[snap.requirement.id] ?: PersistedPermissionRecord(snap.requirement.id)
                if (snap.status == AeroPermissionStatus.GRANTED && prev.lastDecision != PermissionDecision.ALLOWED) {
                    current[snap.requirement.id] = prev.copy(
                        hasBeenPrompted = true,
                        denialCount = 0,
                        lastDecision = PermissionDecision.ALLOWED,
                        lastUpdatedMillis = System.currentTimeMillis()
                    )
                    changed = true
                }
            }
            if (changed) {
                _recordsFlow.value = current
                persistLocked(context, current)
            }
            _refreshVersionFlow.value = _refreshVersionFlow.value + 1L
        }
        return snapshots
    }

    fun getAllPermissionSnapshots(
        context: Context,
        activity: Activity? = context.findActivity(),
        sdkInt: Int = Build.VERSION.SDK_INT
    ): List<PermissionSnapshot> = managedRequirements.map {
        evaluateSnapshot(context, it, activity, sdkInt)
    }

    fun createAppSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun openAppSettings(context: Context): Boolean = runCatching {
        context.startActivity(createAppSettingsIntent(context))
        true
    }.getOrDefault(false)

    private fun persistLocked(
        context: Context,
        records: Map<String, PersistedPermissionRecord>
    ) {
        val root = JSONObject()
        records.forEach { (key, record) ->
            root.put(
                key,
                JSONObject().apply {
                    put("hasBeenPrompted", record.hasBeenPrompted)
                    put("denialCount", record.denialCount)
                    put("lastDecision", record.lastDecision.storageKey)
                    put("lastUpdatedMillis", record.lastUpdatedMillis)
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RECORDS_JSON, root.toString())
            .apply()
    }

    private fun parseRecords(raw: String?): Map<String, PersistedPermissionRecord> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val obj = root.optJSONObject(key) ?: continue
                    put(
                        key,
                        PersistedPermissionRecord(
                            key = key,
                            hasBeenPrompted = obj.optBoolean("hasBeenPrompted", false),
                            denialCount = obj.optInt("denialCount", 0).coerceAtLeast(0),
                            lastDecision = PermissionDecision.fromStorageKey(obj.optString("lastDecision")),
                            lastUpdatedMillis = obj.optLong("lastUpdatedMillis", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    internal fun resetForTest(context: Context? = null) {
        synchronized(lock) {
            loaded = false
            inFlightRequestKey = null
            _recordsFlow.value = emptyMap()
            _refreshVersionFlow.value = 0L
            context?.applicationContext
                ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                ?.edit()
                ?.clear()
                ?.commit()
        }
    }
}

fun Context.findActivity(): Activity? = findHostActivity()
