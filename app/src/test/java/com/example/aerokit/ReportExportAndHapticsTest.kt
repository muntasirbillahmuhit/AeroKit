package com.example.aerokit

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.data.AeroReportExporter
import com.example.aerokit.data.ExportFormat
import com.example.aerokit.data.SpeedTestRecord
import com.example.aerokit.data.StopwatchLap
import com.example.aerokit.data.ThemePreferencesRepository
import com.example.aerokit.device.HardwareSensorSpec
import com.example.aerokit.device.LiveSensorReading
import com.example.aerokit.device.SensorSampleRecord
import com.example.aerokit.device.SupportedSensorType
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.viewmodel.SensorViewModel
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReportExportAndHapticsTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        ThemePreferencesRepository.resetForTest(context)
    }

    @Test
    fun stopwatchExport_generatesChronologicalCsvAndValidJson() {
        // Passed newest-first (as stored by PrecisionTimerEngine)
        val laps = listOf(
            StopwatchLap(lapNumber = 2, lapDurationMs = 9_500L, totalElapsedMs = 21_500L),
            StopwatchLap(lapNumber = 1, lapDurationMs = 12_000L, totalElapsedMs = 12_000L)
        )

        val csv = AeroReportExporter.generateStopwatchExport(
            laps = laps,
            format = ExportFormat.CSV,
            totalElapsedMs = 25_000L,
            exportedAtMillis = 1_700_000_000_000L
        )
        assertEquals(3, csv.lineCount)
        val lines = csv.content.lines()
        assertEquals("Lap,Lap Duration,Total Elapsed,Lap Duration Ms,Total Elapsed Ms", lines[0])
        assertTrue(lines[1].startsWith("1,00:12.00,00:12.00,12000,12000"))
        assertTrue(lines[2].startsWith("2,00:09.50,00:21.50,9500,21500"))

        val jsonPayload = AeroReportExporter.generateStopwatchExport(
            laps = laps,
            format = ExportFormat.JSON,
            totalElapsedMs = 25_000L,
            exportedAtMillis = 1_700_000_000_000L
        )
        val root = JSONObject(jsonPayload.content)
        assertEquals("AeroKit Precision Stopwatch", root.getString("tool"))
        assertEquals(2, root.getInt("totalLaps"))
        assertEquals(25_000L, root.getLong("totalElapsedMs"))
        assertEquals(2, root.getInt("bestLapNumber"))
        assertEquals(1, root.getInt("slowestLapNumber"))
        val lapsArray = root.getJSONArray("laps")
        assertEquals(2, lapsArray.length())
        assertEquals(1, lapsArray.getJSONObject(0).getInt("lapNumber"))
        assertEquals(2, lapsArray.getJSONObject(1).getInt("lapNumber"))
    }

    @Test
    fun speedTestExport_escapesCsvSpecialCharsAndBuildsValidJson() {
        val records = listOf(
            SpeedTestRecord(
                id = "id-1",
                timestampMillis = 1_700_000_000_000L,
                downloadMbps = 123.45,
                uploadMbps = 45.67,
                pingMs = 12.3,
                jitterMs = 1.4,
                stabilityPercent = 98,
                serverName = "Frankfurt, \"Edge\" Node\n01",
                serverSponsor = "Aero;Net",
                networkType = "Wi-Fi"
            )
        )

        val csv = AeroReportExporter.generateSpeedTestExport(records, ExportFormat.CSV, 1_700_000_000_000L)
        assertEquals(2, csv.lineCount)
        val row = csv.content.lines()[1]
        assertTrue(row.contains("\"Frankfurt, \"\"Edge\"\" Node 01\""))
        assertTrue(row.contains("\"Aero;Net\""))
        assertTrue(row.contains(",123.45,45.67,12.3,1.4,98"))

        val jsonPayload = AeroReportExporter.generateSpeedTestExport(records, ExportFormat.JSON, 1_700_000_000_000L)
        val root = JSONObject(jsonPayload.content)
        assertEquals(1, root.getInt("recordsCount"))
        assertEquals(123.45, root.getJSONObject("summary").getDouble("maxDownloadMbps"), 0.01)
        val item = root.getJSONArray("history").getJSONObject(0)
        assertEquals("id-1", item.getString("id"))
        assertEquals(98, item.getInt("stabilityPercent"))
    }

    @Test
    fun sensorExport_supportsMultiAxisAndScalarSensors() {
        val accelSamples = listOf(
            SensorSampleRecord(
                index = 1,
                timestampMillis = 1_700_000_000_100L,
                elapsedMs = 100L,
                sensorType = SupportedSensorType.ACCELEROMETER,
                values = listOf(0.12f, -0.34f, 9.81f),
                magnitude = 9.816f,
                accuracy = 3
            )
        )
        val accelCsv = AeroReportExporter.generateSensorExport(
            sensorName = "LSM6DSO",
            sensorType = SupportedSensorType.ACCELEROMETER,
            samples = accelSamples,
            format = ExportFormat.CSV,
            exportedAtMillis = 1_700_000_000_200L
        )
        val accelLines = accelCsv.content.lines()
        assertEquals("Index,Elapsed Ms,Timestamp UTC,Sensor,Unit,X,Y,Z,Magnitude,Accuracy", accelLines[0])
        assertTrue(accelLines[1].contains("1,100,"))
        assertTrue(accelLines[1].contains(",LSM6DSO,m/s²,0.1200,-0.3400,9.8100,9.8160,3"))

        val lightSamples = listOf(
            SensorSampleRecord(
                index = 1,
                timestampMillis = 1_700_000_000_100L,
                elapsedMs = 50L,
                sensorType = SupportedSensorType.LIGHT,
                values = listOf(350.0f),
                magnitude = 350.0f,
                accuracy = 2
            )
        )
        val lightJson = AeroReportExporter.generateSensorExport(
            sensorName = "ALS Sensor",
            sensorType = SupportedSensorType.LIGHT,
            samples = lightSamples,
            format = ExportFormat.JSON,
            exportedAtMillis = 1_700_000_000_200L
        )
        val root = JSONObject(lightJson.content)
        assertEquals("LIGHT", root.getString("sensorType"))
        assertEquals(1, root.getInt("sampleCount"))
        val sampleObj = root.getJSONArray("samples").getJSONObject(0)
        assertEquals(350.0, sampleObj.getJSONObject("axes").getDouble("Illuminance"), 0.01)

        val fileName = AeroReportExporter.suggestedFileName("Sensor Telemetry!", ExportFormat.JSON, 1_700_000_000_000L)
        assertTrue(fileName.startsWith("aerokit_sensor_telemetry_"))
        assertTrue(fileName.endsWith(".json"))
    }

    @Test
    fun sensorViewModel_recordsBoundedSessionSamplesAndClears() {
        val vm = SensorViewModel()
        vm.selectSensor(context, SupportedSensorType.GYROSCOPE)

        // Mismatched sensor type is ignored
        vm.appendReadingForSession(
            LiveSensorReading(
                sensorType = SupportedSensorType.LIGHT,
                values = listOf(100f),
                magnitude = 100f,
                accuracy = 3,
                timestampNanos = 1L,
                history = listOf(100f)
            ),
            nowMillis = 1_000L
        )
        assertTrue(vm.uiState.value.recordedSamples.isEmpty())

        // Append over capacity to verify bounded buffer
        val totalToAdd = SensorViewModel.MAX_RECORDED_SAMPLES + 15
        for (i in 1..totalToAdd) {
            vm.appendReadingForSession(
                LiveSensorReading(
                    sensorType = SupportedSensorType.GYROSCOPE,
                    values = listOf(0.1f, 0.2f, 0.3f),
                    magnitude = 0.374f,
                    accuracy = 3,
                    timestampNanos = i * 1_000_000L,
                    history = listOf(0.374f)
                ),
                nowMillis = 1_000L + i * 20L
            )
        }

        val samples = vm.uiState.value.recordedSamples
        assertEquals(SensorViewModel.MAX_RECORDED_SAMPLES, samples.size)
        assertEquals(16, samples.first().index)
        assertEquals(totalToAdd, samples.last().index)

        vm.clearRecordedSamples()
        assertTrue(vm.uiState.value.recordedSamples.isEmpty())
    }

    @Test
    fun aeroHaptics_respectsThemePreferenceAndComputesSliderDetents() {
        // Default should be enabled
        assertTrue(AeroHaptics.isEnabled(context))

        ThemePreferencesRepository.setHapticFeedbackEnabled(context, false)
        assertFalse(AeroHaptics.isEnabled(context))

        ThemePreferencesRepository.setHapticFeedbackEnabled(context, true)
        assertTrue(AeroHaptics.isEnabled(context))

        // Stepped slider: steps = 4 => 5 buckets (0..5)
        assertEquals(0, AeroHaptics.computeSliderDetentIndex(0f, 0f..100f, steps = 4))
        assertEquals(3, AeroHaptics.computeSliderDetentIndex(50f, 0f..100f, steps = 4))
        assertEquals(5, AeroHaptics.computeSliderDetentIndex(100f, 0f..100f, steps = 4))

        // Continuous slider: default 20 buckets
        assertEquals(0, AeroHaptics.computeSliderDetentIndex(0f, 0f..1f, steps = 0))
        assertEquals(10, AeroHaptics.computeSliderDetentIndex(0.5f, 0f..1f, steps = 0))
        assertEquals(20, AeroHaptics.computeSliderDetentIndex(1.5f, 0f..1f, steps = 0))
    }
}
