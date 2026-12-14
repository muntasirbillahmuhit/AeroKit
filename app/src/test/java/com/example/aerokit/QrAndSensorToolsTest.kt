package com.example.aerokit

import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.screens.azimuthToCardinal
import com.example.aerokit.ui.screens.computePitchRollDegrees
import com.example.aerokit.ui.screens.decodeQrFromBitmap
import com.example.aerokit.ui.screens.generateQrCodeBitmap
import com.example.aerokit.ui.screens.smoothAzimuthDegrees
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QrAndSensorToolsTest {

    @Test
    fun testQrEncodeDecodeRoundtripTextUrlAndWifi() {
        val payloads = listOf(
            "https://aerokit.app/tools?id=42",
            "WIFI:T:WPA;S:AeroNet;P:SecretPass123;;",
            "AeroKit QR Studio & Scanner"
        )
        payloads.forEach { payload ->
            val bitmap = generateQrCodeBitmap(payload, 320)
            assertNotNull("QR bitmap should generate for $payload", bitmap)
            val decoded = decodeQrFromBitmap(bitmap!!)
            assertNotNull("QR bitmap should decode for $payload", decoded)
            assertEquals(payload, decoded!!.first)
            assertEquals("QR_CODE", decoded.second)
            bitmap.recycle()
        }

        assertNull(generateQrCodeBitmap("   ", 256))
        assertNull(generateQrCodeBitmap("hello", 0))
    }

    @Test
    fun testCompassAzimuthCardinalAndCircularSmoothing() {
        assertEquals("N", azimuthToCardinal(0f))
        assertEquals("N", azimuthToCardinal(355f))
        assertEquals("NE", azimuthToCardinal(45f))
        assertEquals("E", azimuthToCardinal(90f))
        assertEquals("SE", azimuthToCardinal(135f))
        assertEquals("S", azimuthToCardinal(180f))
        assertEquals("SW", azimuthToCardinal(225f))
        assertEquals("W", azimuthToCardinal(270f))
        assertEquals("NW", azimuthToCardinal(315f))
        assertEquals("E", azimuthToCardinal(-270f))

        // Crossing 355 -> 5 with alpha=0.5 should step clockwise through 0 deg, not 180 deg!
        val smoothedUp = smoothAzimuthDegrees(current = 355f, target = 5f, alpha = 0.5f)
        assertEquals(0f, smoothedUp, 0.01f)

        // Crossing 5 -> 355 with alpha=0.5 should step counter-clockwise through 0 deg
        val smoothedDown = smoothAzimuthDegrees(current = 5f, target = 355f, alpha = 0.5f)
        assertEquals(0f, smoothedDown, 0.01f)
    }

    @Test
    fun testBubbleLevelPitchRollMath() {
        val (flatPitch, flatRoll) = computePitchRollDegrees(0f, 0f, 9.81f)
        assertEquals(0f, flatPitch, 0.01f)
        assertEquals(0f, flatRoll, 0.01f)

        val (upPitch, upRoll) = computePitchRollDegrees(0f, 9.81f, 0f)
        assertEquals(90f, upPitch, 0.01f)
        assertEquals(0f, upRoll, 0.01f)

        val (rightPitch, rightRoll) = computePitchRollDegrees(6.9367f, 0f, 6.9367f)
        assertEquals(0f, rightPitch, 0.01f)
        assertEquals(45f, rightRoll, 0.1f)
    }

    @Test
    fun testToolsRegisteredInToolRegistryAndIconSystem() {
        val qrScannerTool = ToolRegistry.toolById("qr_scanner")
        assertNotNull(qrScannerTool)
        assertEquals(Screen.QrScanner.route, qrScannerTool!!.route)
        assertEquals(AeroTool.QR_SCANNER, AeroTool.resolveForName(qrScannerTool.name, qrScannerTool.categoryId))

        val compassTool = ToolRegistry.toolById("compass_level")
        assertNotNull(compassTool)
        assertEquals(Screen.CompassLevel.route, compassTool!!.route)
        assertEquals(AeroTool.COMPASS_LEVEL, AeroTool.resolveForName(compassTool.name, compassTool.categoryId))
    }
}
