package com.example.data

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

@Serializable
data class ThemePreferences(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val dynamicColor: Boolean = false,
    val hapticFeedback: Boolean = true,
    val reducedMotion: Boolean = false,
)

@Serializable
data class RecentToolEntry(
    val toolId: String,
    val timestampMillis: Long,
)

@Serializable
data class NoteChecklistItem(
    val id: String,
    val text: String,
    val isChecked: Boolean = false,
)

@Serializable
data class NoteItem(
    val id: String,
    val title: String,
    val content: String,
    val updatedAt: Long,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val colorHex: String? = null,
    val isChecklist: Boolean = false,
    val checklistItems: List<NoteChecklistItem> = emptyList(),
)

@Serializable
data class TodoItem(
    val id: String,
    val text: String,
    val isDone: Boolean = false,
)

@Serializable
data class SpeedTestRecord(
    val id: String,
    val timestampMillis: Long,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Double,
    val jitterMs: Double,
    val serverName: String = "Cloudflare Edge",
)

@Serializable
data class CacheCleanHistoryItem(
    val id: String,
    val timestampMillis: Long,
    val mode: String,
    val itemsCleared: Int,
    val freedBytes: Long,
    val summary: String,
)

@Serializable
data class CalcHistoryEntry(
    val expr: String,
    val result: String,
)

@Serializable
data class AeroBackupBundle(
    val app: String = "AeroKit",
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = 0L,
    val favoriteToolIds: List<String> = emptyList(),
    val recentTools: List<RecentToolEntry> = emptyList(),
    val speedTestRecords: List<SpeedTestRecord> = emptyList(),
    val notes: List<NoteItem> = emptyList(),
    val todos: List<TodoItem> = emptyList(),
    val themePreferences: ThemePreferences? = null,
)

data class ToolHandoffPayload(
    val targetToolId: String,
    val text: String,
    val titleHint: String? = null,
    val base64DecodeHint: Boolean = false,
)

data class StopwatchLap(
    val lapNumber: Int,
    val lapDurationMs: Long,
    val totalElapsedMs: Long,
)

@Serializable
data class CityCoord(
    val name: String,
    val lat: Double,
    val lon: Double,
    val region: String? = null,
    val country: String? = null,
    val timezoneId: String? = null,
)

@Serializable
data class WeatherPrefs(
    val unit: String = "metric",
    val favorites: List<CityCoord> = emptyList(),
    val lastCity: CityCoord? = null,
)

@Serializable
data class HourlyForecastItem(
    val timeLabel: String,
    val tempC: Double,
    val weatherCode: Int,
    val precipProb: Int? = null,
)

@Serializable
data class DailyForecastItem(
    val dateIso: String,
    val dayLabel: String,
    val weatherCode: Int,
    val highC: Double,
    val lowC: Double,
    val precipProb: Int? = null,
)

@Serializable
data class WeatherReport(
    val city: String,
    val tempC: Double,
    val humidity: Int,
    val windKmh: Double,
    val condition: String,
    val fetchedAtMillis: Long,
    val feelsLikeC: Double? = null,
    val weatherCode: Int = 0,
    val isDay: Boolean = true,
    val timezoneId: String = "UTC",
    val todayHighC: Double? = null,
    val todayLowC: Double? = null,
    val sunrise: String? = null,
    val sunset: String? = null,
    val hourly: List<HourlyForecastItem> = emptyList(),
    val daily: List<DailyForecastItem> = emptyList(),
)

data class IpLookupDetails(
    val ip: String,
    val ipVersion: String,
    val city: String? = null,
    val region: String? = null,
    val country: String? = null,
    val countryCode: String? = null,
    val continent: String? = null,
    val postal: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isp: String? = null,
    val organization: String? = null,
    val asn: String? = null,
    val domain: String? = null,
    val hostname: String? = null,
    val timezoneId: String? = null,
    val timezoneOffset: String? = null,
    val currencyCode: String? = null,
    val providerName: String,
    val fetchedAtMillis: Long,
)

data class DnsRecord(
    val name: String,
    val type: Int,
    val typeName: String,
    val ttl: Int,
    val data: String,
)

data class DnsLookupSnapshot(
    val domain: String,
    val recordType: String,
    val records: List<DnsRecord>,
    val latencyMs: Long,
    val provider: String,
    val timestampMillis: Long,
)

data class PingSample(
    val seq: Int,
    val ms: Double?,
    val ok: Boolean,
)

data class PingResult(
    val host: String,
    val avgMs: Double?,
    val minMs: Double?,
    val maxMs: Double?,
    val jitterMs: Double?,
    val packetLossPct: Double,
    val samples: List<PingSample>,
    val timestampMillis: Long,
)

data class NetworkSessionSnapshot(
    val ipDetails: IpLookupDetails? = null,
    val lastPing: PingResult? = null,
    val lastDns: DnsLookupSnapshot? = null,
    val lastSpeed: SpeedTestRecord? = null,
)

enum class AppTab { HOME, EXPLORE, FAVORITES, HISTORY, SETTINGS }

enum class SettingsSection(val title: String, val subtitle: String) {
    APPEARANCE("Appearance", "Theme & tactile preferences"),
    GENERAL("General", "Backup, restore & quick resets"),
    TOOLS("Tools", "Catalog & active timers"),
    STORAGE("Storage", "Local data breakdown"),
    ABOUT("About", "AeroKit Android Edition"),
}

sealed interface AppView {
    data class Tab(val tab: AppTab) : AppView
    data class Category(val categoryId: String) : AppView
    data class SettingsSub(val section: SettingsSection) : AppView
    data class Tool(val toolId: String, val initialTab: String? = null) : AppView
}

fun AppView.stateKey(): String = when (this) {
    is AppView.Tab -> "tab_${tab.name}"
    is AppView.Category -> "cat_$categoryId"
    is AppView.SettingsSub -> "settings_${section.name}"
    is AppView.Tool -> "tool_${toolId}_${initialTab.orEmpty()}"
}

enum class NavDirection { PUSH, POP, TAB }

enum class ToastTone { DEFAULT, OK, ERROR }

data class ToastMessage(val message: String, val tone: ToastTone = ToastTone.DEFAULT, val id: Long = System.nanoTime())

@Serializable
data class StepTrackerState(
    val dateIso: String = "",
    val steps: Int = 0,
    val dailyGoal: Int = 10_000,
    val isTracking: Boolean = false,
    val baselineCounter: Float? = null,
)

