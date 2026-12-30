package com.example

import com.example.data.logic.DeveloperLogic
import com.example.data.logic.PasswordConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeveloperLogicTest {

    @Test
    fun formatJson_prettyAndMinifyAndErrors() {
        val (pretty, err) = DeveloperLogic.formatJson("""{"a":1,"b":[2,3]}""", 2, false)
        assertNull(err)
        assertTrue(pretty.contains("\n"))

        val (min, minErr) = DeveloperLogic.formatJson("""{ "a" : 1 }""", 2, true)
        assertNull(minErr)
        assertEquals("""{"a":1}""", min)

        val (_, badErr) = DeveloperLogic.formatJson("{invalid", 2, false)
        assertNotNull(badErr)
    }

    @Test
    fun generateUuids_respectsCountCaseAndHyphens() {
        val uuids = DeveloperLogic.generateUuids(5, uppercase = true, removeHyphens = true).lines()
        assertEquals(5, uuids.size)
        uuids.forEach { u ->
            assertEquals(32, u.length)
            assertEquals(u.uppercase(), u)
            assertTrue(!u.contains('-'))
        }
    }

    @Test
    fun parseEpochTimestamp_detectsSecondsMillisAndInvalid() {
        val sec = DeveloperLogic.parseEpochTimestamp("1700000000")
        assertNull(sec.error)
        assertEquals("Seconds", sec.unitDetected)
        assertEquals(1_700_000_000_000L, sec.millis)

        val ms = DeveloperLogic.parseEpochTimestamp("1700000000000")
        assertNull(ms.error)
        assertEquals("Milliseconds", ms.unitDetected)

        val bad = DeveloperLogic.parseEpochTimestamp("not_a_number")
        assertNotNull(bad.error)
    }

    @Test
    fun generatePassword_respectsLengthAndExcludesAmbiguous() {
        val cfg = PasswordConfig(length = 24, excludeAmbiguous = true)
        val (pw, report) = DeveloperLogic.generatePassword(cfg)
        assertEquals(24, pw.length)
        assertTrue(pw.none { it in "0O1lI" })
        assertTrue(report.entropyBits > 80.0)
    }

    @Test
    fun classifyScannedPayload_identifiesTypes() {
        assertEquals("Web Link", DeveloperLogic.classifyScannedPayload("https://example.com").type)
        assertEquals("Text / Data", DeveloperLogic.classifyScannedPayload("""{"k":"v"}""").type)
        assertEquals("Wi-Fi Network", DeveloperLogic.classifyScannedPayload("WIFI:T:WPA;S:Home;P:pass;;").type)
        assertEquals("Product Barcode", DeveloperLogic.classifyScannedPayload("012345678905", "EAN_13").type)
    }
}
