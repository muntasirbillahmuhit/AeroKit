package com.example.data

import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Formatting helpers for real device coordinates and location summaries.
 */
object LocationFormatter {

    fun formatLatitude(latitude: Double): String {
        val hemi = if (latitude >= 0.0) "N" else "S"
        return String.format(Locale.US, "%.6f° %s", abs(latitude), hemi)
    }

    fun formatLongitude(longitude: Double): String {
        val hemi = if (longitude >= 0.0) "E" else "W"
        return String.format(Locale.US, "%.6f° %s", abs(longitude), hemi)
    }

    fun formatAccuracy(accuracyMeters: Float?): String {
        return if (accuracyMeters != null && accuracyMeters.isFinite() && accuracyMeters >= 0f) {
            String.format(Locale.US, "±%.1f m", accuracyMeters)
        } else {
            "Unavailable"
        }
    }

    fun formatAltitude(altitudeMeters: Double?): String {
        return if (altitudeMeters != null && altitudeMeters.isFinite()) {
            String.format(Locale.US, "%.1f m", altitudeMeters)
        } else {
            "Unavailable"
        }
    }

    fun formatProvider(rawProvider: String?): String {
        return when (rawProvider?.lowercase(Locale.US)) {
            "gps" -> "GPS"
            "network" -> "Network"
            "fused" -> "Fused"
            "passive" -> "Passive"
            null, "" -> "Unknown"
            else -> rawProvider.replaceFirstChar { it.uppercase(Locale.US) }
        }
    }

    fun formatTimestamp(timeMs: Long): String {
        if (timeMs <= 0L) return "Unknown"
        val fmt = SimpleDateFormat("HH:mm:ss · MMM d, yyyy", Locale.getDefault())
        return fmt.format(Date(timeMs))
    }

    fun buildGeoUri(latitude: Double, longitude: Double, label: String = "Current Location"): String {
        val latStr = String.format(Locale.US, "%.6f", latitude)
        val lonStr = String.format(Locale.US, "%.6f", longitude)
        val encodedLabel = Uri.encode(label)
        return "geo:0,0?q=$latStr,$lonStr($encodedLabel)"
    }

    fun buildShareText(
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float?,
        provider: String?,
        altitudeMeters: Double?,
        timestampMs: Long,
    ): String {
        return buildString {
            appendLine("Location (AeroKit)")
            appendLine("Latitude: ${formatLatitude(latitude)}")
            appendLine("Longitude: ${formatLongitude(longitude)}")
            appendLine(String.format(Locale.US, "Decimal: %.6f, %.6f", latitude, longitude))
            appendLine("Accuracy: ${formatAccuracy(accuracyMeters)}")
            appendLine("Provider: ${formatProvider(provider)}")
            if (altitudeMeters != null && altitudeMeters.isFinite()) {
                appendLine("Altitude: ${formatAltitude(altitudeMeters)}")
            }
            if (timestampMs > 0L) {
                append("Last Update: ${formatTimestamp(timestampMs)}")
            }
        }.trim()
    }
}
