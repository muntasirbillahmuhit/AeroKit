package com.example.aerokit.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Serializable
data class SpeedTestRecord(
    val id: String = UUID.randomUUID().toString(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Double,
    val jitterMs: Double,
    val stabilityPercent: Int? = null,
    val serverName: String = "LibreSpeed Server",
    val serverSponsor: String = "",
    val networkType: String = "Network"
)

data class SpeedTestHistorySummary(
    val totalTests: Int,
    val avgDownloadMbps: Double,
    val maxDownloadMbps: Double,
    val avgUploadMbps: Double,
    val avgPingMs: Double,
    val avgJitterMs: Double
)

object SpeedTestHistoryRepository {
    private const val PREFS_NAME = "aerokit_speedtest_history_prefs"
    private const val KEY_RECORDS = "speedtest_history_records_json"
    private const val MAX_RECORDS = 100

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _recordsFlow = MutableStateFlow<List<SpeedTestRecord>>(emptyList())
    val recordsFlow: StateFlow<List<SpeedTestRecord>> = _recordsFlow.asStateFlow()

    @Volatile
    private var loaded = false

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun ensureLoaded(context: Context): List<SpeedTestRecord> {
        if (loaded) return _recordsFlow.value
        return ensureLoadedLocked(context)
    }

    @Synchronized
    private fun ensureLoadedLocked(context: Context): List<SpeedTestRecord> {
        if (!loaded) {
            val raw = prefs(context).getString(KEY_RECORDS, null)
            val parsed = if (raw.isNullOrBlank()) {
                emptyList()
            } else {
                try {
                    json.decodeFromString<List<SpeedTestRecord>>(raw)
                        .filter { isValidRecord(it) }
                        .sortedByDescending { it.timestampMillis }
                } catch (_: Exception) {
                    emptyList()
                }
            }
            _recordsFlow.value = parsed
            loaded = true
        }
        return _recordsFlow.value
    }

    @Synchronized
    fun getRecords(context: Context): List<SpeedTestRecord> {
        return ensureLoaded(context)
    }

    @Synchronized
    fun saveRecord(context: Context, record: SpeedTestRecord): Boolean {
        if (!isValidRecord(record)) return false
        val current = ensureLoaded(context)
        if (current.any { it.id == record.id }) return false

        val updated = (listOf(record) + current)
            .sortedByDescending { it.timestampMillis }
            .take(MAX_RECORDS)

        persist(context, updated)
        return true
    }

    @Synchronized
    fun deleteRecord(context: Context, recordId: String) {
        val current = ensureLoaded(context)
        val updated = current.filterNot { it.id == recordId }
        persist(context, updated)
    }

    @Synchronized
    fun clearHistory(context: Context) {
        persist(context, emptyList())
    }

    private fun persist(context: Context, records: List<SpeedTestRecord>) {
        val serialized = json.encodeToString(records)
        prefs(context).edit().putString(KEY_RECORDS, serialized).apply()
        _recordsFlow.value = records
        loaded = true
    }

    fun isValidRecord(record: SpeedTestRecord): Boolean {
        return record.id.isNotBlank() &&
            record.timestampMillis > 0L &&
            record.downloadMbps.isFinite() && record.downloadMbps >= 0.0 &&
            record.uploadMbps.isFinite() && record.uploadMbps >= 0.0 &&
            record.pingMs.isFinite() && record.pingMs >= 0.0 &&
            record.jitterMs.isFinite() && record.jitterMs >= 0.0
    }

    fun computeSummary(records: List<SpeedTestRecord>): SpeedTestHistorySummary {
        if (records.isEmpty()) {
            return SpeedTestHistorySummary(
                totalTests = 0,
                avgDownloadMbps = 0.0,
                maxDownloadMbps = 0.0,
                avgUploadMbps = 0.0,
                avgPingMs = 0.0,
                avgJitterMs = 0.0
            )
        }
        return SpeedTestHistorySummary(
            totalTests = records.size,
            avgDownloadMbps = records.map { it.downloadMbps }.average(),
            maxDownloadMbps = records.maxOf { it.downloadMbps },
            avgUploadMbps = records.map { it.uploadMbps }.average(),
            avgPingMs = records.map { it.pingMs }.average(),
            avgJitterMs = records.map { it.jitterMs }.average()
        )
    }

    fun formatTimestamp(timestampMillis: Long): String {
        val fmt = SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault())
        return fmt.format(Date(timestampMillis))
    }

    fun formatShareText(record: SpeedTestRecord): String {
        val serverLine = if (record.serverSponsor.isNotBlank()) {
            "${record.serverName} (${record.serverSponsor})"
        } else {
            record.serverName
        }
        return buildString {
            appendLine("AeroKit Internet Speed Test (LibreSpeed)")
            appendLine("Download: ${formatSpeed(record.downloadMbps)} Mbps")
            appendLine("Upload: ${formatSpeed(record.uploadMbps)} Mbps")
            appendLine("Ping: ${formatLatency(record.pingMs)} ms | Jitter: ${formatLatency(record.jitterMs)} ms")
            record.stabilityPercent?.let { appendLine("Stability: $it%") }
            appendLine("Connection: ${record.networkType}")
            appendLine("Server: $serverLine")
            append("Time: ${formatTimestamp(record.timestampMillis)}")
        }
    }

    fun formatSpeed(mbps: Double): String {
        return if (mbps < 10.0) {
            String.format(Locale.US, "%.2f", mbps)
        } else {
            String.format(Locale.US, "%.1f", mbps)
        }
    }

    fun formatLatency(ms: Double): String = String.format(Locale.US, "%.1f", ms)

    /**
     * Used in unit tests to reset in-memory state cleanly between test cases.
     */
    @Synchronized
    internal fun resetCacheForTest() {
        loaded = false
        _recordsFlow.value = emptyList()
    }
}
