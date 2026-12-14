package com.example.aerokit

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.device.AnalyzedFileItem
import com.example.aerokit.device.AnalyzedFileType
import com.example.aerokit.device.BatteryChargingState
import com.example.aerokit.device.BatteryHealthStatus
import com.example.aerokit.device.BatteryPowerSource
import com.example.aerokit.device.BatteryRepository
import com.example.aerokit.device.DeviceInfoRepository
import com.example.aerokit.device.FileSortDirection
import com.example.aerokit.device.FileSortField
import com.example.aerokit.device.SensorRepository
import com.example.aerokit.device.StorageRepository
import com.example.aerokit.device.SupportedSensorType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DeviceSystemToolsTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun deviceInfoRepository_collectsSectionsAndSummary() {
        val snapshot = DeviceInfoRepository.collectDeviceInfo(context)

        assertTrue(snapshot.deviceModelTitle.isNotBlank())
        assertTrue(snapshot.androidVersionBadge.contains("Android"))
        assertTrue(snapshot.androidVersionBadge.contains("API"))
        assertEquals(4, snapshot.allSections().size)
        assertTrue(snapshot.deviceSection.any { it.id == "manufacturer" })
        assertTrue(snapshot.systemSection.any { it.id == "api_level" })
        assertTrue(snapshot.hardwareSection.any { it.id == "cpu_cores" })
        assertTrue(snapshot.displaySection.any { it.id == "physical_density" })

        val summary = snapshot.toShareableSummary()
        assertTrue(summary.contains("AeroKit Device Information"))
        assertTrue(summary.contains("[Device]"))
        assertTrue(summary.contains("[Android System]"))
        assertTrue(summary.contains("[Hardware]"))
        assertTrue(summary.contains("[Display]"))
    }

    @Test
    fun batteryRepository_parsesChargingStatesPowerSourcesAndUnavailableMetrics() {
        val chargingAcIntent = Intent(Intent.ACTION_BATTERY_CHANGED).apply {
            putExtra(BatteryManager.EXTRA_LEVEL, 76)
            putExtra(BatteryManager.EXTRA_SCALE, 100)
            putExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_CHARGING)
            putExtra(BatteryManager.EXTRA_PLUGGED, BatteryManager.BATTERY_PLUGGED_AC)
            putExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
            putExtra(BatteryManager.EXTRA_TEMPERATURE, 315)
            putExtra(BatteryManager.EXTRA_VOLTAGE, 4210)
            putExtra(BatteryManager.EXTRA_TECHNOLOGY, "Li-ion")
            putExtra(BatteryManager.EXTRA_PRESENT, true)
        }

        val chargingSnapshot = BatteryRepository.parseBatteryIntent(chargingAcIntent, null, timestampMillis = 1000L)
        assertEquals(76, chargingSnapshot.levelPercent)
        assertEquals(BatteryChargingState.CHARGING, chargingSnapshot.chargingState)
        assertEquals(BatteryPowerSource.AC, chargingSnapshot.powerSource)
        assertEquals(BatteryHealthStatus.GOOD, chargingSnapshot.healthStatus)
        assertEquals(31.5f, chargingSnapshot.temperatureCelsius!!, 0.01f)
        assertEquals(4210, chargingSnapshot.voltageMv)
        assertEquals("Li-ion", chargingSnapshot.technology)
        assertTrue(chargingSnapshot.isPresent)

        val wirelessFullIntent = Intent(Intent.ACTION_BATTERY_CHANGED).apply {
            putExtra(BatteryManager.EXTRA_LEVEL, 100)
            putExtra(BatteryManager.EXTRA_SCALE, 100)
            putExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_FULL)
            putExtra(BatteryManager.EXTRA_PLUGGED, BatteryManager.BATTERY_PLUGGED_WIRELESS)
            putExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_OVERHEAT)
        }
        val wirelessSnapshot = BatteryRepository.parseBatteryIntent(wirelessFullIntent, null)
        assertEquals(100, wirelessSnapshot.levelPercent)
        assertEquals(BatteryChargingState.FULL, wirelessSnapshot.chargingState)
        assertEquals(BatteryPowerSource.WIRELESS, wirelessSnapshot.powerSource)
        assertEquals(BatteryHealthStatus.OVERHEAT, wirelessSnapshot.healthStatus)
        assertNull(wirelessSnapshot.temperatureCelsius)
        assertNull(wirelessSnapshot.voltageMv)
        assertNull(wirelessSnapshot.technology)

        val usbNotChargingIntent = Intent(Intent.ACTION_BATTERY_CHANGED).apply {
            putExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_NOT_CHARGING)
            putExtra(BatteryManager.EXTRA_PLUGGED, BatteryManager.BATTERY_PLUGGED_USB)
        }
        val usbSnapshot = BatteryRepository.parseBatteryIntent(usbNotChargingIntent, null)
        assertEquals(BatteryChargingState.NOT_CHARGING, usbSnapshot.chargingState)
        assertEquals(BatteryPowerSource.USB, usbSnapshot.powerSource)
        assertEquals(BatteryHealthStatus.UNKNOWN, usbSnapshot.healthStatus)

        val dischargingIntent = Intent(Intent.ACTION_BATTERY_CHANGED).apply {
            putExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_DISCHARGING)
            putExtra(BatteryManager.EXTRA_PLUGGED, 0)
        }
        val dischargingSnapshot = BatteryRepository.parseBatteryIntent(dischargingIntent, null)
        assertEquals(BatteryChargingState.DISCHARGING, dischargingSnapshot.chargingState)
        assertEquals(BatteryPowerSource.NOT_CONNECTED, dischargingSnapshot.powerSource)

        val emptySnapshot = BatteryRepository.parseBatteryIntent(null, null)
        assertNull(emptySnapshot.levelPercent)
        assertEquals(BatteryChargingState.UNKNOWN, emptySnapshot.chargingState)
        assertEquals(BatteryPowerSource.NOT_CONNECTED, emptySnapshot.powerSource)
        assertEquals(BatteryHealthStatus.UNKNOWN, emptySnapshot.healthStatus)
    }

    @Test
    fun storageRepository_readsVolumeSortsFiltersAndClearsCache() {
        val overview = StorageRepository.readInternalVolumeOverview()
        if (overview != null) {
            assertTrue(overview.totalBytes > 0L)
            assertTrue(overview.availableBytes >= 0L)
            assertTrue(overview.usedBytes >= 0L)
            assertTrue(overview.usedBytes + overview.availableBytes <= overview.totalBytes)
            assertTrue(overview.usagePercent in 0..100)
        }

        assertEquals("512 B", StorageRepository.formatBytes(512L))
        assertEquals("2.0 KB", StorageRepository.formatBytes(2048L))
        assertEquals("1.5 MB", StorageRepository.formatBytes((1.5 * 1024 * 1024).toLong()))

        assertEquals(AnalyzedFileType.IMAGE, StorageRepository.classifyFileType("photo.png", "image/png"))
        assertEquals(AnalyzedFileType.DOCUMENT, StorageRepository.classifyFileType("report.pdf", null))
        assertEquals(AnalyzedFileType.MEDIA, StorageRepository.classifyFileType("clip.mp4", "video/mp4"))
        assertEquals(AnalyzedFileType.ARCHIVE, StorageRepository.classifyFileType("bundle.zip", null))
        assertEquals(AnalyzedFileType.OTHER, StorageRepository.classifyFileType("blob.bin", null))

        val sampleFiles = listOf(
            AnalyzedFileItem("1", "beta.pdf", "App", 1200L, 100L, null, AnalyzedFileType.DOCUMENT, false),
            AnalyzedFileItem("2", "alpha.png", "App", 4800L, 300L, null, AnalyzedFileType.IMAGE, false),
            AnalyzedFileItem("3", "notes.txt", "App", 300L, 200L, null, AnalyzedFileType.DOCUMENT, false)
        )

        val sortedBySizeDesc = StorageRepository.sortAndFilterFiles(
            files = sampleFiles,
            typeFilter = AnalyzedFileType.ALL,
            sortField = FileSortField.SIZE,
            sortDirection = FileSortDirection.DESCENDING
        )
        assertEquals(listOf("2", "1", "3"), sortedBySizeDesc.map { it.id })

        val docsByNameAsc = StorageRepository.sortAndFilterFiles(
            files = sampleFiles,
            typeFilter = AnalyzedFileType.DOCUMENT,
            sortField = FileSortField.NAME,
            sortDirection = FileSortDirection.ASCENDING
        )
        assertEquals(listOf("1", "3"), docsByNameAsc.map { it.id })

        val cacheFile = File(context.cacheDir, "aerokit_test_cache.tmp")
        cacheFile.writeText("temporary cached bytes")
        assertTrue(cacheFile.exists())

        val beforeSnapshot = StorageRepository.loadAppStorageSnapshot(context)
        assertTrue(beforeSnapshot.cacheBytes >= cacheFile.length())
        assertTrue(beforeSnapshot.breakdown.any { it.id == "app_cache" })

        val freed = StorageRepository.clearAppCache(context)
        assertTrue(freed > 0L)
        assertFalse(cacheFile.exists())
    }

    @Test
    fun sensorRepository_detectsSensorsAndComputesMagnitudesSafely() {
        val detected = SensorRepository.detectAvailableSensors(context)
        assertNotNull(detected)

        val accelValues = SensorRepository.extractValuesForType(
            SupportedSensorType.ACCELEROMETER,
            floatArrayOf(3f, 4f, 0f)
        )
        assertEquals(listOf(3f, 4f, 0f), accelValues)
        assertEquals(5f, SensorRepository.computeMagnitude(SupportedSensorType.ACCELEROMETER, accelValues), 0.001f)

        val lightValues = SensorRepository.extractValuesForType(
            SupportedSensorType.LIGHT,
            floatArrayOf(245.5f, 9f)
        )
        assertEquals(listOf(245.5f), lightValues)
        assertEquals(245.5f, SensorRepository.computeMagnitude(SupportedSensorType.LIGHT, lightValues), 0.001f)

        val rotValues = SensorRepository.extractValuesForType(
            SupportedSensorType.ROTATION_VECTOR,
            floatArrayOf(0.1f, 0.2f, 0.3f, 0.9f)
        )
        assertEquals(4, rotValues.size)
    }
}
