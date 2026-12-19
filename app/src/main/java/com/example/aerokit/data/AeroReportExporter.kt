package com.example.aerokit.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.example.aerokit.device.SensorSampleRecord
import com.example.aerokit.device.SupportedSensorType
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    CSV("csv", "text/csv", "CSV"),
    JSON("json", "application/json", "JSON")
}

data class ExportPayload(
    val title: String,
    val filePrefix: String,
    val format: ExportFormat,
    val content: String,
    val lineCount: Int
)

object AeroReportExporter {

    private fun formatIsoTimestamp(millis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(millis))
    }

    private fun formatFileTimestamp(millis: Long): String {
        val fmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        return fmt.format(Date(millis))
    }

    internal fun escapeCsv(raw: String): String {
        val sanitized = raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        return if (sanitized.contains(',') || sanitized.contains('"') || sanitized.contains(';')) {
            "\"${sanitized.replace("\"", "\"\"")}\""
        } else {
            sanitized
        }
    }

    fun suggestedFileName(prefix: String, format: ExportFormat, nowMillis: Long = System.currentTimeMillis()): String {
        val cleanPrefix = prefix.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_]+"), "_")
            .trim('_')
            .ifEmpty { "report" }
        return "aerokit_${cleanPrefix}_${formatFileTimestamp(nowMillis)}.${format.extension}"
    }

    // --- STOPWATCH EXPORT ---
    fun generateStopwatchExport(
        laps: List<StopwatchLap>,
        format: ExportFormat,
        totalElapsedMs: Long? = null,
        exportedAtMillis: Long = System.currentTimeMillis()
    ): ExportPayload {
        val chronological = laps.sortedBy { it.lapNumber }
        val stats = computeLapStatistics(chronological)
        val dateStr = formatIsoTimestamp(exportedAtMillis)
        val resolvedTotalMs = totalElapsedMs ?: chronological.lastOrNull()?.totalElapsedMs ?: 0L

        return when (format) {
            ExportFormat.CSV -> {
                val sb = StringBuilder()
                sb.append("Lap,Lap Duration,Total Elapsed,Lap Duration Ms,Total Elapsed Ms\n")
                chronological.forEach { lap ->
                    sb.append(
                        "${lap.lapNumber}," +
                            "${escapeCsv(formatStopwatchTime(lap.lapDurationMs))}," +
                            "${escapeCsv(formatStopwatchTime(lap.totalElapsedMs))}," +
                            "${lap.lapDurationMs}," +
                            "${lap.totalElapsedMs}\n"
                    )
                }
                val content = sb.toString().trimEnd('\n')
                ExportPayload(
                    title = "Stopwatch Laps",
                    filePrefix = "stopwatch_laps",
                    format = format,
                    content = content,
                    lineCount = chronological.size + 1
                )
            }
            ExportFormat.JSON -> {
                val root = JSONObject().apply {
                    put("tool", "AeroKit Precision Stopwatch")
                    put("exportedAt", dateStr)
                    put("totalLaps", chronological.size)
                    put("totalElapsedMs", resolvedTotalMs)
                    put("totalElapsedFormatted", formatStopwatchTime(resolvedTotalMs))
                    if (stats != null) {
                        put("bestLapNumber", stats.fastestLapNumber)
                        put("bestLapMs", stats.fastestMs)
                        put("slowestLapNumber", stats.slowestLapNumber)
                        put("slowestLapMs", stats.slowestMs)
                        put("averageLapMs", stats.averageMs)
                    }
                    val lapsArray = JSONArray()
                    chronological.forEach { lap ->
                        lapsArray.put(
                            JSONObject().apply {
                                put("lapNumber", lap.lapNumber)
                                put("lapDurationFormatted", formatStopwatchTime(lap.lapDurationMs))
                                put("totalElapsedFormatted", formatStopwatchTime(lap.totalElapsedMs))
                                put("lapDurationMs", lap.lapDurationMs)
                                put("totalElapsedMs", lap.totalElapsedMs)
                            }
                        )
                    }
                    put("laps", lapsArray)
                }
                val pretty = root.toString(2)
                ExportPayload(
                    title = "Stopwatch Laps",
                    filePrefix = "stopwatch_laps",
                    format = format,
                    content = pretty,
                    lineCount = pretty.lines().size
                )
            }
        }
    }

    // --- SPEED TEST EXPORT ---
    fun generateSpeedTestExport(
        records: List<SpeedTestRecord>,
        format: ExportFormat,
        exportedAtMillis: Long = System.currentTimeMillis()
    ): ExportPayload {
        val dateStr = formatIsoTimestamp(exportedAtMillis)
        val summary = SpeedTestHistoryRepository.computeSummary(records)

        return when (format) {
            ExportFormat.CSV -> {
                val sb = StringBuilder()
                sb.append("ID,Timestamp UTC,Network,Server,Sponsor,Download Mbps,Upload Mbps,Ping ms,Jitter ms,Stability %\n")
                records.forEach { rec ->
                    val recDate = formatIsoTimestamp(rec.timestampMillis)
                    val dl = if (rec.downloadMbps.isFinite()) String.format(Locale.US, "%.2f", rec.downloadMbps) else "0.00"
                    val ul = if (rec.uploadMbps.isFinite()) String.format(Locale.US, "%.2f", rec.uploadMbps) else "0.00"
                    val ping = if (rec.pingMs.isFinite()) String.format(Locale.US, "%.1f", rec.pingMs) else "0.0"
                    val jitter = if (rec.jitterMs.isFinite()) String.format(Locale.US, "%.1f", rec.jitterMs) else "0.0"
                    val stab = rec.stabilityPercent?.toString() ?: ""
                    sb.append(
                        "${escapeCsv(rec.id)}," +
                            "${escapeCsv(recDate)}," +
                            "${escapeCsv(rec.networkType)}," +
                            "${escapeCsv(rec.serverName)}," +
                            "${escapeCsv(rec.serverSponsor)}," +
                            "$dl,$ul,$ping,$jitter,$stab\n"
                    )
                }
                val content = sb.toString().trimEnd('\n')
                ExportPayload(
                    title = "Speed Test History",
                    filePrefix = "speedtest_history",
                    format = format,
                    content = content,
                    lineCount = records.size + 1
                )
            }
            ExportFormat.JSON -> {
                val root = JSONObject().apply {
                    put("tool", "AeroKit Speed Test Telemetry")
                    put("exportedAt", dateStr)
                    put("recordsCount", records.size)
                    put(
                        "summary",
                        JSONObject().apply {
                            put("totalTests", summary.totalTests)
                            put("avgDownloadMbps", summary.avgDownloadMbps)
                            put("maxDownloadMbps", summary.maxDownloadMbps)
                            put("avgUploadMbps", summary.avgUploadMbps)
                            put("avgPingMs", summary.avgPingMs)
                            put("avgJitterMs", summary.avgJitterMs)
                        }
                    )
                    val array = JSONArray()
                    records.forEach { rec ->
                        array.put(
                            JSONObject().apply {
                                put("id", rec.id)
                                put("timestampUtc", formatIsoTimestamp(rec.timestampMillis))
                                put("timestampMillis", rec.timestampMillis)
                                put("networkType", rec.networkType)
                                put("serverName", rec.serverName)
                                put("serverSponsor", rec.serverSponsor)
                                put("downloadMbps", if (rec.downloadMbps.isFinite()) rec.downloadMbps else 0.0)
                                put("uploadMbps", if (rec.uploadMbps.isFinite()) rec.uploadMbps else 0.0)
                                put("pingMs", if (rec.pingMs.isFinite()) rec.pingMs else 0.0)
                                put("jitterMs", if (rec.jitterMs.isFinite()) rec.jitterMs else 0.0)
                                if (rec.stabilityPercent != null) put("stabilityPercent", rec.stabilityPercent)
                            }
                        )
                    }
                    put("history", array)
                }
                val pretty = root.toString(2)
                ExportPayload(
                    title = "Speed Test History",
                    filePrefix = "speedtest_history",
                    format = format,
                    content = pretty,
                    lineCount = pretty.lines().size
                )
            }
        }
    }

    // --- SENSOR TELEMETRY EXPORT ---
    fun generateSensorExport(
        sensorName: String,
        sensorType: SupportedSensorType,
        samples: List<SensorSampleRecord>,
        format: ExportFormat,
        exportedAtMillis: Long = System.currentTimeMillis()
    ): ExportPayload {
        val dateStr = formatIsoTimestamp(exportedAtMillis)
        val axisHeaders = sensorType.axisLabels
        val slug = sensorType.name.lowercase(Locale.US)

        return when (format) {
            ExportFormat.CSV -> {
                val sb = StringBuilder()
                val headerCols = buildList {
                    add("Index")
                    add("Elapsed Ms")
                    add("Timestamp UTC")
                    add("Sensor")
                    add("Unit")
                    axisHeaders.forEach { add(escapeCsv(it)) }
                    add("Magnitude")
                    add("Accuracy")
                }
                sb.append(headerCols.joinToString(",")).append('\n')

                samples.forEach { r ->
                    val rowCols = buildList {
                        add(r.index.toString())
                        add(r.elapsedMs.toString())
                        add(escapeCsv(formatIsoTimestamp(r.timestampMillis)))
                        add(escapeCsv(sensorName))
                        add(escapeCsv(sensorType.unit))
                        for (i in axisHeaders.indices) {
                            val v = r.values.getOrNull(i) ?: 0f
                            add(String.format(Locale.US, "%.4f", v))
                        }
                        add(String.format(Locale.US, "%.4f", r.magnitude))
                        add(r.accuracy.toString())
                    }
                    sb.append(rowCols.joinToString(",")).append('\n')
                }
                val content = sb.toString().trimEnd('\n')
                ExportPayload(
                    title = "${sensorType.displayName} Telemetry",
                    filePrefix = "sensor_${slug}",
                    format = format,
                    content = content,
                    lineCount = samples.size + 1
                )
            }
            ExportFormat.JSON -> {
                val root = JSONObject().apply {
                    put("tool", "AeroKit Hardware Sensor Tester")
                    put("sensorName", sensorName)
                    put("sensorType", sensorType.name)
                    put("unit", sensorType.unit)
                    put("axisLabels", JSONArray(axisHeaders))
                    put("exportedAt", dateStr)
                    put("sampleCount", samples.size)
                    val array = JSONArray()
                    samples.forEach { r ->
                        array.put(
                            JSONObject().apply {
                                put("index", r.index)
                                put("elapsedMs", r.elapsedMs)
                                put("timestampMillis", r.timestampMillis)
                                put("timestampUtc", formatIsoTimestamp(r.timestampMillis))
                                val valuesObj = JSONObject()
                                axisHeaders.forEachIndexed { idx, axis ->
                                    valuesObj.put(axis, (r.values.getOrNull(idx) ?: 0f).toDouble())
                                }
                                put("axes", valuesObj)
                                put("magnitude", r.magnitude.toDouble())
                                put("accuracy", r.accuracy)
                            }
                        )
                    }
                    put("samples", array)
                }
                val pretty = root.toString(2)
                ExportPayload(
                    title = "${sensorType.displayName} Telemetry",
                    filePrefix = "sensor_${slug}",
                    format = format,
                    content = pretty,
                    lineCount = pretty.lines().size
                )
            }
        }
    }

    fun writePayloadToUri(context: Context, uri: Uri, payload: ExportPayload): Result<Unit> {
        return runCatching {
            val stream = context.contentResolver.openOutputStream(uri)
                ?: error("Unable to open output stream")
            stream.use { out ->
                out.write(payload.content.toByteArray(StandardCharsets.UTF_8))
                out.flush()
            }
        }
    }

    fun shareReport(context: Context, payload: ExportPayload): Boolean {
        return try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "AeroKit ${payload.title} (${payload.format.label})")
                putExtra(Intent.EXTRA_TEXT, payload.content)
            }
            val chooser = Intent.createChooser(sendIntent, "Share ${payload.title} [${payload.format.label}]")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Log.w("AeroReportExporter", "Unable to launch share sheet for ${payload.format.label} export", e)
            false
        }
    }
}
