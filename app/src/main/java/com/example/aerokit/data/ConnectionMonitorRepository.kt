package com.example.aerokit.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lifecycle-aware Connection Monitor repository.
 * Observes ConnectivityManager default network callbacks ONLY while active UI observers
 * are attached (e.g. ON_START..ON_STOP), respecting Android background limits without
 * creating unnecessary background services or polling loops.
 */
object ConnectionMonitorRepository {

    private const val PREFS_NAME = "aerokit_connection_monitor_prefs"
    private const val KEY_EVENTS = "connection_events_json"
    private const val MAX_EVENTS = 100

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _eventsFlow = MutableStateFlow<List<ConnectionEvent>>(emptyList())
    val eventsFlow: StateFlow<List<ConnectionEvent>> = _eventsFlow.asStateFlow()

    private val _isMonitoringFlow = MutableStateFlow(false)
    val isMonitoringFlow: StateFlow<Boolean> = _isMonitoringFlow.asStateFlow()

    private val _currentSnapshotFlow = MutableStateFlow<NetworkDashboardSnapshot?>(null)
    val currentSnapshotFlow: StateFlow<NetworkDashboardSnapshot?> = _currentSnapshotFlow.asStateFlow()

    @Volatile
    private var loaded = false

    private var activeClients = 0
    private var registeredCallback: ConnectivityManager.NetworkCallback? = null
    private var registeredCm: ConnectivityManager? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun ensureLoaded(context: Context): List<ConnectionEvent> {
        if (loaded) return _eventsFlow.value
        return ensureLoadedLocked(context)
    }

    @Synchronized
    private fun ensureLoadedLocked(context: Context): List<ConnectionEvent> {
        if (!loaded) {
            val raw = prefs(context).getString(KEY_EVENTS, null)
            val parsed = if (raw.isNullOrBlank()) {
                emptyList()
            } else {
                try {
                    json.decodeFromString<List<ConnectionEvent>>(raw)
                        .sortedByDescending { it.timestampMillis }
                } catch (_: Exception) {
                    emptyList()
                }
            }
            _eventsFlow.value = parsed
            loaded = true
        }
        return _eventsFlow.value
    }

    @Synchronized
    fun acquireObserver(context: Context) {
        val appContext = context.applicationContext
        ensureLoaded(appContext)
        activeClients += 1
        if (activeClients == 1) {
            startCallback(appContext)
        }
    }

    @Synchronized
    fun releaseObserver() {
        activeClients = (activeClients - 1).coerceAtLeast(0)
        if (activeClients == 0) {
            stopCallback()
        }
    }

    private fun startCallback(appContext: Context) {
        val initialSnapshot = NetworkDiagnosticsRepository.readDashboardSnapshot(appContext)
        _currentSnapshotFlow.value = initialSnapshot
        recordSnapshotTransitionIfChanged(appContext, initialSnapshot)

        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            _isMonitoringFlow.value = false
            return
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val snap = NetworkDiagnosticsRepository.readDashboardSnapshot(appContext)
                _currentSnapshotFlow.value = snap
                recordSnapshotTransitionIfChanged(appContext, snap)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val snap = NetworkDiagnosticsRepository.readDashboardSnapshot(appContext)
                _currentSnapshotFlow.value = snap
                recordSnapshotTransitionIfChanged(appContext, snap)
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                val snap = NetworkDiagnosticsRepository.readDashboardSnapshot(appContext)
                _currentSnapshotFlow.value = snap
                recordSnapshotTransitionIfChanged(appContext, snap)
            }

            override fun onLost(network: Network) {
                val snap = NetworkDiagnosticsRepository.readDashboardSnapshot(appContext)
                _currentSnapshotFlow.value = snap
                recordSnapshotTransitionIfChanged(appContext, snap)
            }
        }

        val ok = runCatching {
            cm.registerDefaultNetworkCallback(callback)
        }.isSuccess

        if (ok) {
            registeredCallback = callback
            registeredCm = cm
            _isMonitoringFlow.value = true
        } else {
            _isMonitoringFlow.value = false
        }
    }

    private fun stopCallback() {
        val cb = registeredCallback
        val cm = registeredCm
        registeredCallback = null
        registeredCm = null
        _isMonitoringFlow.value = false
        if (cb != null && cm != null) {
            runCatching { cm.unregisterNetworkCallback(cb) }
        }
    }

    @Synchronized
    fun recordSnapshotTransitionIfChanged(
        context: Context,
        snapshot: NetworkDashboardSnapshot
    ): Boolean {
        val current = ensureLoaded(context)
        val latest = current.firstOrNull()

        val statusTitle = when {
            !snapshot.isConnected -> "Offline"
            latest != null && latest.isOnline && latest.transportLabel != snapshot.transportLabel ->
                "Switched to ${snapshot.transportLabel}"
            snapshot.isInternetValidated -> "Connected (${snapshot.transportLabel})"
            else -> "Unvalidated (${snapshot.transportLabel})"
        }

        val detail = buildString {
            append(if (snapshot.isInternetValidated) "Validated" else if (snapshot.isConnected) "Limited / Captive" else "No active network")
            if (snapshot.isConnected) {
                append(if (snapshot.isMetered) " · Metered" else " · Unmetered")
                snapshot.activeInterfaceName?.takeIf { it.isNotBlank() }?.let {
                    append(" · $it")
                }
            }
        }

        if (latest != null &&
            latest.isOnline == snapshot.isConnected &&
            latest.transportLabel == snapshot.transportLabel &&
            latest.isValidated == snapshot.isInternetValidated &&
            latest.isMetered == snapshot.isMetered
        ) {
            return false
        }

        val event = ConnectionEvent(
            timestampMillis = snapshot.updatedAtMillis,
            transportLabel = snapshot.transportLabel,
            statusTitle = statusTitle,
            detail = detail,
            isOnline = snapshot.isConnected,
            isValidated = snapshot.isInternetValidated,
            isMetered = snapshot.isMetered
        )
        val updated = (listOf(event) + current).take(MAX_EVENTS)
        persist(context, updated)
        return true
    }

    @Synchronized
    fun clearHistory(context: Context) {
        persist(context, emptyList())
    }

    private fun persist(context: Context, events: List<ConnectionEvent>) {
        val encoded = json.encodeToString(events)
        prefs(context).edit().putString(KEY_EVENTS, encoded).apply()
        _eventsFlow.value = events
        loaded = true
    }

    fun formatTimestamp(timestampMillis: Long): String {
        val fmt = SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault())
        return fmt.format(Date(timestampMillis))
    }

    @Synchronized
    internal fun resetForTest() {
        stopCallback()
        activeClients = 0
        loaded = false
        _eventsFlow.value = emptyList()
        _currentSnapshotFlow.value = null
    }
}
