package com.example

import com.example.data.LocationFormatter
import com.example.data.RootCheckItem
import com.example.data.RootCheckStatus
import com.example.data.RootCheckerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceUtilityLogicTest {

    @Test
    fun rootChecker_testKeysBuildClassification() {
        assertEquals(
            RootCheckStatus.FOUND,
            RootCheckerEngine.checkTestKeysBuild("release-keys,test-keys").status,
        )
        assertEquals(
            RootCheckStatus.NOT_FOUND,
            RootCheckerEngine.checkTestKeysBuild("release-keys").status,
        )
        assertEquals(
            RootCheckStatus.INCONCLUSIVE,
            RootCheckerEngine.checkTestKeysBuild(null).status,
        )
    }

    @Test
    fun rootChecker_roPropertiesClassification() {
        assertEquals(
            RootCheckStatus.FOUND,
            RootCheckerEngine.evaluateRoProperties("0", "0").status,
        )
        assertEquals(
            RootCheckStatus.FOUND,
            RootCheckerEngine.evaluateRoProperties("1", "1").status,
        )
        assertEquals(
            RootCheckStatus.NOT_FOUND,
            RootCheckerEngine.evaluateRoProperties("1", "0").status,
        )
        assertEquals(
            RootCheckStatus.INCONCLUSIVE,
            RootCheckerEngine.evaluateRoProperties("", "").status,
        )
    }

    @Test
    fun rootChecker_mountsClassification() {
        val rwMounts = "/dev/block/dm-0 /system ext4 rw,seclabel,relatime 0 0\n"
        val roMounts = "/dev/block/dm-0 /system ext4 ro,seclabel,relatime 0 0\n"
        assertEquals(
            RootCheckStatus.FOUND,
            RootCheckerEngine.evaluateMountsContent(rwMounts).status,
        )
        assertEquals(
            RootCheckStatus.NOT_FOUND,
            RootCheckerEngine.evaluateMountsContent(roMounts).status,
        )
        assertEquals(
            RootCheckStatus.INCONCLUSIVE,
            RootCheckerEngine.evaluateMountsContent(null).status,
        )
    }

    @Test
    fun rootChecker_buildReportCountsCorrectly() {
        val cleanReport = RootCheckerEngine.buildReport(
            listOf(
                RootCheckItem("a", "A", RootCheckStatus.NOT_FOUND, "ok"),
                RootCheckItem("b", "B", RootCheckStatus.INCONCLUSIVE, "restricted"),
            ),
        )
        assertFalse(cleanReport.isRooted)
        assertEquals(0, cleanReport.foundCount)
        assertEquals(1, cleanReport.notFoundCount)
        assertEquals(1, cleanReport.inconclusiveCount)

        val rootedReport = RootCheckerEngine.buildReport(
            listOf(
                RootCheckItem("a", "A", RootCheckStatus.FOUND, "found"),
                RootCheckItem("b", "B", RootCheckStatus.NOT_FOUND, "ok"),
            ),
        )
        assertTrue(rootedReport.isRooted)
        assertEquals(1, rootedReport.foundCount)
    }

    @Test
    fun locationFormatter_formatsCoordinatesAndMissingFields() {
        assertEquals("22.292545° N", LocationFormatter.formatLatitude(22.292545))
        assertEquals("33.868820° S", LocationFormatter.formatLatitude(-33.868820))
        assertEquals("91.123152° E", LocationFormatter.formatLongitude(91.123152))
        assertEquals("118.243685° W", LocationFormatter.formatLongitude(-118.243685))
        assertEquals("Unavailable", LocationFormatter.formatAccuracy(null))
        assertEquals("±12.4 m", LocationFormatter.formatAccuracy(12.4f))
        assertEquals("Unavailable", LocationFormatter.formatAltitude(null))
        assertEquals("45.2 m", LocationFormatter.formatAltitude(45.2))
        assertEquals("GPS", LocationFormatter.formatProvider("gps"))
        assertEquals("Network", LocationFormatter.formatProvider("network"))
        assertEquals("Fused", LocationFormatter.formatProvider("fused"))

        val share = LocationFormatter.buildShareText(
            latitude = 22.292545,
            longitude = 91.123152,
            accuracyMeters = 8.5f,
            provider = "gps",
            altitudeMeters = null,
            timestampMs = 0L,
        )
        assertTrue(share.contains("22.292545° N"))
        assertTrue(share.contains("91.123152° E"))
        assertTrue(share.contains("±8.5 m"))
        assertTrue(share.contains("GPS"))
        assertFalse(share.contains("Altitude:"))
    }
}
