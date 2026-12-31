package com.example.data.logic

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class TimeZoneCity(
    val flag: String,
    val country: String,
    val city: String,
    val zoneId: String,
) {
    val label: String get() = "$country ($city)"
}

data class TimeZoneConversionResult(
    val formattedDate: String,
    val formattedTime: String,
    val targetOffsetLabel: String,
    val sourceOffsetLabel: String,
    val diffLabel: String,
    val dayShiftLabel: String?,
)

/**
 * Pure API-24-compatible, offline IANA time zone converter using java.util.TimeZone & Calendar.
 * Respects daylight saving time rules for the exact selected date and time.
 */
object TimeZoneLogic {

    val CITIES: List<TimeZoneCity> = listOf(
        TimeZoneCity("🇧🇩", "Bangladesh", "Dhaka", "Asia/Dhaka"),
        TimeZoneCity("🇮🇳", "India", "Kolkata", "Asia/Kolkata"),
        TimeZoneCity("🇵🇰", "Pakistan", "Karachi", "Asia/Karachi"),
        TimeZoneCity("🇳🇵", "Nepal", "Kathmandu", "Asia/Kathmandu"),
        TimeZoneCity("🇱🇰", "Sri Lanka", "Colombo", "Asia/Colombo"),
        TimeZoneCity("🇦🇪", "UAE", "Dubai", "Asia/Dubai"),
        TimeZoneCity("🇸🇦", "Saudi Arabia", "Riyadh", "Asia/Riyadh"),
        TimeZoneCity("🇶🇦", "Qatar", "Doha", "Asia/Qatar"),
        TimeZoneCity("🇹🇷", "Turkey", "Istanbul", "Europe/Istanbul"),
        TimeZoneCity("🇸🇬", "Singapore", "Singapore", "Asia/Singapore"),
        TimeZoneCity("🇲🇾", "Malaysia", "Kuala Lumpur", "Asia/Kuala_Lumpur"),
        TimeZoneCity("🇹🇭", "Thailand", "Bangkok", "Asia/Bangkok"),
        TimeZoneCity("🇮🇩", "Indonesia", "Jakarta", "Asia/Jakarta"),
        TimeZoneCity("🇵🇭", "Philippines", "Manila", "Asia/Manila"),
        TimeZoneCity("🇨🇳", "China", "Shanghai", "Asia/Shanghai"),
        TimeZoneCity("🇭🇰", "Hong Kong", "Hong Kong", "Asia/Hong_Kong"),
        TimeZoneCity("🇹🇼", "Taiwan", "Taipei", "Asia/Taipei"),
        TimeZoneCity("🇯🇵", "Japan", "Tokyo", "Asia/Tokyo"),
        TimeZoneCity("🇰🇷", "South Korea", "Seoul", "Asia/Seoul"),
        TimeZoneCity("🇦🇺", "Australia", "Sydney", "Australia/Sydney"),
        TimeZoneCity("🇦🇺", "Australia", "Melbourne", "Australia/Melbourne"),
        TimeZoneCity("🇦🇺", "Australia", "Perth", "Australia/Perth"),
        TimeZoneCity("🇳🇿", "New Zealand", "Auckland", "Pacific/Auckland"),
        TimeZoneCity("🇬🇧", "United Kingdom", "London", "Europe/London"),
        TimeZoneCity("🇮🇪", "Ireland", "Dublin", "Europe/Dublin"),
        TimeZoneCity("🇵🇹", "Portugal", "Lisbon", "Europe/Lisbon"),
        TimeZoneCity("🇫🇷", "France", "Paris", "Europe/Paris"),
        TimeZoneCity("🇩🇪", "Germany", "Berlin", "Europe/Berlin"),
        TimeZoneCity("🇳🇱", "Netherlands", "Amsterdam", "Europe/Amsterdam"),
        TimeZoneCity("🇪🇸", "Spain", "Madrid", "Europe/Madrid"),
        TimeZoneCity("🇮🇹", "Italy", "Rome", "Europe/Rome"),
        TimeZoneCity("🇨🇭", "Switzerland", "Zurich", "Europe/Zurich"),
        TimeZoneCity("🇸🇪", "Sweden", "Stockholm", "Europe/Stockholm"),
        TimeZoneCity("🇵🇱", "Poland", "Warsaw", "Europe/Warsaw"),
        TimeZoneCity("🇬🇷", "Greece", "Athens", "Europe/Athens"),
        TimeZoneCity("🇷🇺", "Russia", "Moscow", "Europe/Moscow"),
        TimeZoneCity("🇪🇬", "Egypt", "Cairo", "Africa/Cairo"),
        TimeZoneCity("🇿🇦", "South Africa", "Johannesburg", "Africa/Johannesburg"),
        TimeZoneCity("🇳🇬", "Nigeria", "Lagos", "Africa/Lagos"),
        TimeZoneCity("🇰🇪", "Kenya", "Nairobi", "Africa/Nairobi"),
        TimeZoneCity("🇺🇸", "United States", "New York", "America/New_York"),
        TimeZoneCity("🇺🇸", "United States", "Chicago", "America/Chicago"),
        TimeZoneCity("🇺🇸", "United States", "Denver", "America/Denver"),
        TimeZoneCity("🇺🇸", "United States", "Los Angeles", "America/Los_Angeles"),
        TimeZoneCity("🇺🇸", "United States", "Honolulu", "Pacific/Honolulu"),
        TimeZoneCity("🇨🇦", "Canada", "Toronto", "America/Toronto"),
        TimeZoneCity("🇨🇦", "Canada", "Vancouver", "America/Vancouver"),
        TimeZoneCity("🇲🇽", "Mexico", "Mexico City", "America/Mexico_City"),
        TimeZoneCity("🇧🇷", "Brazil", "Sao Paulo", "America/Sao_Paulo"),
        TimeZoneCity("🇦🇷", "Argentina", "Buenos Aires", "America/Argentina/Buenos_Aires"),
        TimeZoneCity("🇨🇱", "Chile", "Santiago", "America/Santiago"),
        TimeZoneCity("🇨🇴", "Colombia", "Bogota", "America/Bogota"),
        TimeZoneCity("🌐", "UTC", "Coordinated Universal Time", "UTC"),
    )

    val DEFAULT_FROM: TimeZoneCity = CITIES.first { it.zoneId == "Asia/Dhaka" }
    val DEFAULT_TO: TimeZoneCity = CITIES.first { it.zoneId == "Europe/London" }

    fun filterCities(query: String): List<TimeZoneCity> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return CITIES
        return CITIES.filter {
            it.country.lowercase().contains(q) ||
                it.city.lowercase().contains(q) ||
                it.zoneId.lowercase().contains(q)
        }
    }

    fun formatUtcOffset(offsetMs: Int): String {
        val sign = if (offsetMs >= 0) "+" else "-"
        val absMinutes = kotlin.math.abs(offsetMs) / 60_000
        val hours = absMinutes / 60
        val mins = absMinutes % 60
        return if (mins == 0) {
            "UTC$sign$hours"
        } else {
            String.format(Locale.US, "UTC%s%d:%02d", sign, hours, mins)
        }
    }

    private fun formatDiffLabel(diffMs: Int): String {
        if (diffMs == 0) return "Same time"
        val sign = if (diffMs > 0) "+" else "-"
        val absMinutes = kotlin.math.abs(diffMs) / 60_000
        val hours = absMinutes / 60
        val mins = absMinutes % 60
        return if (mins == 0) {
            "$sign${hours}h"
        } else {
            "$sign${hours}h ${mins}m"
        }
    }

    fun convert(
        year: Int,
        monthZeroBased: Int,
        dayOfMonth: Int,
        hourOfDay: Int,
        minute: Int,
        fromZoneId: String,
        toZoneId: String,
        locale: Locale = Locale.getDefault(),
    ): TimeZoneConversionResult {
        val fromTz = TimeZone.getTimeZone(fromZoneId)
        val toTz = TimeZone.getTimeZone(toZoneId)

        val srcCal = Calendar.getInstance(fromTz).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val instantMs = srcCal.timeInMillis

        val dstCal = Calendar.getInstance(toTz).apply {
            timeInMillis = instantMs
        }

        val dateFmt = SimpleDateFormat("EEE, MMM d, yyyy", locale).apply { timeZone = toTz }
        val timeFmt = SimpleDateFormat("hh:mm a", locale).apply { timeZone = toTz }

        val srcOffset = fromTz.getOffset(instantMs)
        val dstOffset = toTz.getOffset(instantMs)

        val srcDayOrdinal = srcCal.get(Calendar.YEAR) * 1000 + srcCal.get(Calendar.DAY_OF_YEAR)
        val dstDayOrdinal = dstCal.get(Calendar.YEAR) * 1000 + dstCal.get(Calendar.DAY_OF_YEAR)
        val dayShiftLabel = when {
            dstDayOrdinal > srcDayOrdinal -> "Next day"
            dstDayOrdinal < srcDayOrdinal -> "Previous day"
            else -> null
        }

        return TimeZoneConversionResult(
            formattedDate = dateFmt.format(dstCal.time),
            formattedTime = timeFmt.format(dstCal.time),
            targetOffsetLabel = formatUtcOffset(dstOffset),
            sourceOffsetLabel = formatUtcOffset(srcOffset),
            diffLabel = formatDiffLabel(dstOffset - srcOffset),
            dayShiftLabel = dayShiftLabel,
        )
    }
}
