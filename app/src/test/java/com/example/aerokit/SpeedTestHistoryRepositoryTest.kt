package com.example.aerokit

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.data.SpeedTestHistoryRepository
import com.example.aerokit.data.SpeedTestRecord
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SpeedTestHistoryRepositoryTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        SpeedTestHistoryRepository.clearHistory(context)
        SpeedTestHistoryRepository.resetCacheForTest()
    }

    @Test
    fun testSaveReloadOrderingAndDeduplication() {
        val older = SpeedTestRecord(
            id = "run-1",
            timestampMillis = 1_700_000_000_000L,
            downloadMbps = 42.5,
            uploadMbps = 18.2,
            pingMs = 24.0,
            jitterMs = 3.5,
            stabilityPercent = 91,
            serverName = "Amsterdam, NL",
            serverSponsor = "Clouvider",
            networkType = "Wi-Fi"
        )
        val newer = SpeedTestRecord(
            id = "run-2",
            timestampMillis = 1_700_000_500_000L,
            downloadMbps = 115.8,
            uploadMbps = 48.0,
            pingMs = 14.2,
            jitterMs = 1.8,
            stabilityPercent = 96,
            serverName = "London, UK",
            serverSponsor = "Clouvider",
            networkType = "Cellular"
        )

        assertTrue(SpeedTestHistoryRepository.saveRecord(context, older))
        assertTrue(SpeedTestHistoryRepository.saveRecord(context, newer))
        // Duplicate ID must be ignored
        assertFalse(SpeedTestHistoryRepository.saveRecord(context, older))

        // Force reload from SharedPreferences
        SpeedTestHistoryRepository.resetCacheForTest()
        val reloaded = SpeedTestHistoryRepository.getRecords(context)
        assertEquals(2, reloaded.size)
        assertEquals("run-2", reloaded[0].id)
        assertEquals("run-1", reloaded[1].id)
        assertEquals(115.8, reloaded[0].downloadMbps, 0.001)
    }

    @Test
    fun testRejectInvalidRecordsAndDeleteOrClear() {
        val invalidNan = SpeedTestRecord(
            id = "bad-1",
            timestampMillis = 1_700_000_000_000L,
            downloadMbps = Double.NaN,
            uploadMbps = 10.0,
            pingMs = 15.0,
            jitterMs = 2.0
        )
        val invalidNegative = SpeedTestRecord(
            id = "bad-2",
            timestampMillis = 1_700_000_000_000L,
            downloadMbps = 20.0,
            uploadMbps = -1.0,
            pingMs = 15.0,
            jitterMs = 2.0
        )
        assertFalse(SpeedTestHistoryRepository.saveRecord(context, invalidNan))
        assertFalse(SpeedTestHistoryRepository.saveRecord(context, invalidNegative))
        assertTrue(SpeedTestHistoryRepository.getRecords(context).isEmpty())

        val valid = SpeedTestRecord(
            id = "good-1",
            timestampMillis = 1_700_000_100_000L,
            downloadMbps = 80.0,
            uploadMbps = 25.0,
            pingMs = 19.0,
            jitterMs = 2.5
        )
        assertTrue(SpeedTestHistoryRepository.saveRecord(context, valid))
        assertEquals(1, SpeedTestHistoryRepository.getRecords(context).size)

        SpeedTestHistoryRepository.deleteRecord(context, "good-1")
        assertTrue(SpeedTestHistoryRepository.getRecords(context).isEmpty())

        SpeedTestHistoryRepository.saveRecord(context, valid)
        SpeedTestHistoryRepository.clearHistory(context)
        SpeedTestHistoryRepository.resetCacheForTest()
        assertTrue(SpeedTestHistoryRepository.getRecords(context).isEmpty())
    }

    @Test
    fun testSummaryComputationAndShareFormatting() {
        val emptySummary = SpeedTestHistoryRepository.computeSummary(emptyList())
        assertEquals(0, emptySummary.totalTests)
        assertEquals(0.0, emptySummary.maxDownloadMbps, 0.001)

        val records = listOf(
            SpeedTestRecord(
                id = "a",
                timestampMillis = 1_700_000_000_000L,
                downloadMbps = 60.0,
                uploadMbps = 20.0,
                pingMs = 30.0,
                jitterMs = 4.0,
                stabilityPercent = 88,
                serverName = "Node A",
                networkType = "Wi-Fi"
            ),
            SpeedTestRecord(
                id = "b",
                timestampMillis = 1_700_000_100_000L,
                downloadMbps = 100.0,
                uploadMbps = 40.0,
                pingMs = 10.0,
                jitterMs = 2.0,
                stabilityPercent = 96,
                serverName = "Node B",
                serverSponsor = "Sponsor B",
                networkType = "Wi-Fi"
            )
        )
        val summary = SpeedTestHistoryRepository.computeSummary(records)
        assertEquals(2, summary.totalTests)
        assertEquals(80.0, summary.avgDownloadMbps, 0.001)
        assertEquals(100.0, summary.maxDownloadMbps, 0.001)
        assertEquals(30.0, summary.avgUploadMbps, 0.001)
        assertEquals(20.0, summary.avgPingMs, 0.001)
        assertEquals(3.0, summary.avgJitterMs, 0.001)

        val shared = SpeedTestHistoryRepository.formatShareText(records[1])
        assertTrue(shared.contains("100.0 Mbps"))
        assertTrue(shared.contains("Node B (Sponsor B)"))
        assertTrue(shared.contains("Stability: 96%"))
    }

    @Test
    fun testBuildSpeedTestThemeJsonLightAndDark() {
        val lightScheme = androidx.compose.material3.lightColorScheme(
            primary = androidx.compose.ui.graphics.Color(0xFF1D6FF2),
            background = androidx.compose.ui.graphics.Color(0xFFEFF4FB)
        )
        val lightJson = org.json.JSONObject(
            com.example.aerokit.ui.screens.buildSpeedTestThemeJson(
                darkTheme = false,
                dynamicColor = true,
                colorScheme = lightScheme
            )
        )
        assertFalse(lightJson.getBoolean("darkTheme"))
        assertTrue(lightJson.getBoolean("dynamicColor"))
        assertEquals("#1D6FF2", lightJson.getString("primary"))
        assertEquals("#EFF4FB", lightJson.getString("bgTop"))

        val darkScheme = androidx.compose.material3.darkColorScheme(
            primary = androidx.compose.ui.graphics.Color(0xFF5FA4FF),
            background = androidx.compose.ui.graphics.Color(0xFF090E18)
        )
        val darkJson = org.json.JSONObject(
            com.example.aerokit.ui.screens.buildSpeedTestThemeJson(
                darkTheme = true,
                dynamicColor = false,
                colorScheme = darkScheme
            )
        )
        assertTrue(darkJson.getBoolean("darkTheme"))
        assertFalse(darkJson.getBoolean("dynamicColor"))
        assertEquals("#5FA4FF", darkJson.getString("primary"))
        assertEquals("#090E18", darkJson.getString("bgTop"))
    }
}
