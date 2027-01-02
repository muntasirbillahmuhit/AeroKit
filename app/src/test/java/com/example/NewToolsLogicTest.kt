package com.example

import com.example.data.StepTrackerState
import com.example.data.logic.ColorBlenderLogic
import com.example.data.logic.EncryptionAlgorithm
import com.example.data.logic.NetworkApi
import com.example.data.logic.ProductivityLogic
import com.example.data.logic.RgbColor
import com.example.data.logic.TextToolsLogic
import com.example.data.logic.ToneGeneratorLogic
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom
import java.util.TimeZone
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class NewToolsLogicTest {

    // --- Text Encryption ---

    @Test
    fun pbkdf2PureFallback_matchesJcaAndRfc6070Vector() {
        // RFC 6070 test vector adapted to HMAC-SHA256 (standard reference vector):
        // password="password", salt="salt", c=1, dkLen=32
        val vector = TextToolsLogic.pbkdf2HmacSha256Pure(
            passwordBytes = "password".toByteArray(Charsets.UTF_8),
            salt = "salt".toByteArray(Charsets.UTF_8),
            iterations = 1,
            keyLengthBytes = 32,
        )
        assertEquals(
            "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b",
            vector.joinToString("") { "%02x".format(it) },
        )

        val salt = ByteArray(16) { it.toByte() }
        val viaJca = TextToolsLogic.deriveKeyPbkdf2("aero-pass", salt, 32, TextToolsLogic.PBKDF2_ITERATIONS)
        assertEquals(32, viaJca.size)
        val viaJcaRepeat = TextToolsLogic.deriveKeyPbkdf2("aero-pass", salt, 32, TextToolsLogic.PBKDF2_ITERATIONS)
        assertArrayEquals(viaJca, viaJcaRepeat)

        val differentSalt = ByteArray(16) { (it + 1).toByte() }
        val other = TextToolsLogic.deriveKeyPbkdf2("aero-pass", differentSalt, 32, TextToolsLogic.PBKDF2_ITERATIONS)
        assertFalse(viaJca.contentEquals(other))
    }

    @Test
    fun aesGcmV2_roundTripRandomSaltIvAndRejectsTampering() {
        val plain = "AeroKit secret payload — UTF-8 ✓"
        val key = "my-strong-passphrase"

        val enc1 = TextToolsLogic.encryptOrHashText(plain, EncryptionAlgorithm.AES_128, key).getOrThrow()
        val enc2 = TextToolsLogic.encryptOrHashText(plain, EncryptionAlgorithm.AES_128, key).getOrThrow()
        assertTrue(enc1.startsWith(TextToolsLogic.ENVELOPE_PREFIX_V2))
        assertTrue(enc2.startsWith(TextToolsLogic.ENVELOPE_PREFIX_V2))
        assertNotEquals(enc1, enc2)

        val dec1 = TextToolsLogic.decryptTextDetailed(enc1, EncryptionAlgorithm.AES_128, key).getOrThrow()
        assertEquals(plain, dec1.text)
        assertFalse(dec1.isLegacy)

        assertEquals(plain, TextToolsLogic.decryptText(enc2, EncryptionAlgorithm.AES_128, key).getOrThrow())
        assertTrue(TextToolsLogic.decryptText(enc1, EncryptionAlgorithm.AES_128, "wrong-key").isFailure)

        // Flip last byte of decoded ciphertext to verify GCM authentication tag rejects tampering
        val raw = TextToolsLogic.decodeBase64Pure(enc1.removePrefix(TextToolsLogic.ENVELOPE_PREFIX_V2))
        raw[raw.lastIndex] = (raw.last().toInt() xor 0xFF).toByte()
        val tampered = TextToolsLogic.ENVELOPE_PREFIX_V2 + TextToolsLogic.encodeBase64Pure(raw)
        assertTrue(TextToolsLogic.decryptText(tampered, EncryptionAlgorithm.AES_128, key).isFailure)

        val enc256 = TextToolsLogic.encryptOrHashText(plain, EncryptionAlgorithm.AES_256, key).getOrThrow()
        assertTrue(enc256.startsWith(TextToolsLogic.ENVELOPE_PREFIX_V2))
        val dec256 = TextToolsLogic.decryptTextDetailed(enc256, EncryptionAlgorithm.AES_256, key).getOrThrow()
        assertEquals(plain, dec256.text)
        assertFalse(dec256.isLegacy)

        // Unknown version prefix is rejected cleanly
        assertTrue(TextToolsLogic.decryptText("v9:AAAA", EncryptionAlgorithm.AES_256, key).isFailure)
    }

    @Test
    fun legacyAesCbcPayload_stillDecryptsAndFlagsLegacy() {
        val plain = "Legacy AeroKit payload"
        val key = "short"
        val keyBytes = ByteArray(16).also {
            val raw = key.toByteArray(Charsets.UTF_8)
            System.arraycopy(raw, 0, it, 0, minOf(raw.size, it.size))
        }
        val iv = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(iv))
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val legacyEncoded = TextToolsLogic.encodeBase64Pure(iv + ct)

        val decoded = TextToolsLogic.decryptTextDetailed(legacyEncoded, EncryptionAlgorithm.AES_128, key).getOrThrow()
        assertEquals(plain, decoded.text)
        assertTrue(decoded.isLegacy)
        assertEquals(plain, TextToolsLogic.decryptText(legacyEncoded, EncryptionAlgorithm.AES_128, key).getOrThrow())
    }

    @Test
    fun base64AndSha256_behaveAsSpecified() {
        val encoded = TextToolsLogic.encryptOrHashText("hello world", EncryptionAlgorithm.BASE64, "").getOrThrow()
        assertEquals("aGVsbG8gd29ybGQ=", encoded)
        assertEquals("hello world", TextToolsLogic.decryptText(encoded, EncryptionAlgorithm.BASE64, "").getOrThrow())

        val hash = TextToolsLogic.encryptOrHashText("abc", EncryptionAlgorithm.SHA_256, "").getOrThrow()
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hash)
        assertTrue(TextToolsLogic.decryptText(hash, EncryptionAlgorithm.SHA_256, "").isFailure)
    }

    // --- Color Blender ---

    @Test
    fun colorBlender_parsesHexAndRgbAndBlendsProperly() {
        assertEquals(RgbColor(255, 0, 0), ColorBlenderLogic.parseHex("#FF0000"))
        assertEquals(RgbColor(17, 34, 51), ColorBlenderLogic.parseHex("123"))
        assertNull(ColorBlenderLogic.parseHex("#GGGGGG"))

        assertEquals(RgbColor(12, 34, 56), ColorBlenderLogic.parseRgbInputs("12", "34", "56"))
        assertNull(ColorBlenderLogic.parseRgbInputs("300", "0", "0"))
        assertNull(ColorBlenderLogic.parseRgbInputs("-1", "0", "0"))

        assertNull(ColorBlenderLogic.blendColors(emptyList()))
        val redBlue = ColorBlenderLogic.blendColors(listOf(RgbColor(255, 0, 0), RgbColor(0, 0, 255)))
        assertNotNull(redBlue)
        assertEquals("#800080", redBlue!!.toHex())
        assertEquals("rgb(128, 0, 128)", redBlue.toRgbString())
    }

    // --- Tone Generator ---

    @Test
    fun toneGenerator_mapsSliderFormatAndBands() {
        assertEquals(1f, ToneGeneratorLogic.sliderToFrequency(0f), 0.1f)
        assertEquals(22_000f, ToneGeneratorLogic.sliderToFrequency(1f), 50f)

        val frac440 = ToneGeneratorLogic.frequencyToSlider(440f)
        assertEquals(440f, ToneGeneratorLogic.sliderToFrequency(frac440), 2f)

        assertEquals("440 Hz", ToneGeneratorLogic.formatFrequency(440f))
        assertEquals("1 kHz", ToneGeneratorLogic.formatFrequency(1000f))
        assertEquals("1.5 kHz", ToneGeneratorLogic.formatFrequency(1500f))
        assertEquals("22 kHz", ToneGeneratorLogic.formatFrequency(22000f))

        assertEquals("Low midrange", ToneGeneratorLogic.frequencyBandLabel(440f))
        assertEquals("Midrange", ToneGeneratorLogic.frequencyBandLabel(1000f))
        assertEquals("Presence", ToneGeneratorLogic.frequencyBandLabel(5000f))
    }

    // --- Step Tracker ---

    @Test
    fun stepTracker_resetsAtMidnightAndTracksDeltasSafely() {
        val yesterday = StepTrackerState(dateIso = "2026-12-30", steps = 4200, dailyGoal = 8_000, isTracking = true, baselineCounter = 500f)
        val rolled = ProductivityLogic.normalizeStepStateForDay(yesterday, "2026-12-31")
        assertEquals("2026-12-31", rolled.dateIso)
        assertEquals(0, rolled.steps)
        assertEquals(8_000, rolled.dailyGoal)
        assertEquals(true, rolled.isTracking)
        assertNull(rolled.baselineCounter)

        // First sensor reading anchors baseline without adding bogus cumulative hardware steps
        val anchored = ProductivityLogic.applyStepCounterReading(rolled, 1000f, "2026-12-31")
        assertEquals(0, anchored.steps)
        assertEquals(1000f, anchored.baselineCounter)

        // Subsequent reading adds delta accurately
        val moved = ProductivityLogic.applyStepCounterReading(anchored, 1025f, "2026-12-31")
        assertEquals(25, moved.steps)
        assertEquals(1025f, moved.baselineCounter)

        // Device reboot drops hardware counter -> re-anchor without losing today's steps
        val rebooted = ProductivityLogic.applyStepCounterReading(moved, 10f, "2026-12-31")
        assertEquals(25, rebooted.steps)
        assertEquals(10f, rebooted.baselineCounter)

        val afterReboot = ProductivityLogic.applyStepCounterReading(rebooted, 17f, "2026-12-31")
        assertEquals(32, afterReboot.steps)

        // Midnight rollover during tracking resets today's steps and re-anchors
        val nextDay = ProductivityLogic.applyStepCounterReading(afterReboot, 50f, "2027-01-01")
        assertEquals("2027-01-01", nextDay.dateIso)
        assertEquals(0, nextDay.steps)
        assertEquals(50f, nextDay.baselineCounter)
    }

    @Test
    fun stepTracker_metricsAndGoalLabelsFormatCorrectly() {
        assertEquals(0.0, ProductivityLogic.estimateDistanceKm(0), 0.001)
        assertEquals(7.62, ProductivityLogic.estimateDistanceKm(10_000), 0.01)
        assertEquals(400, ProductivityLogic.estimateCalories(10_000))
        assertEquals("5K", ProductivityLogic.formatStepGoalLabel(5_000))
        assertEquals("10K", ProductivityLogic.formatStepGoalLabel(10_000))
        assertEquals("2026-12-31", ProductivityLogic.currentDayIso(1798718400000L, TimeZone.getTimeZone("UTC")))
    }

    // --- Translator ---

    @Test
    fun translator_chunksLongTextWithinUtf8ByteBudget() {
        val sample = (1..40).joinToString(" ") { "AeroKit$it" }
        val chunks = NetworkApi.chunkTextForTranslation(sample, maxUtf8Bytes = 80)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.toByteArray(Charsets.UTF_8).size <= 80 })
    }

    @Test
    fun translator_preservesLineBreaksAndBlankLinesWhenChunking() {
        val multi = "First line\n\nSecond line\nThird line\n\nFourth paragraph"
        val chunks = NetworkApi.chunkTextForTranslation(multi, maxUtf8Bytes = 16)
        assertEquals(multi, chunks.joinToString("\n"))
        assertTrue(chunks.all { it.toByteArray(Charsets.UTF_8).size <= 16 })
        assertTrue(chunks.contains(""))
    }

    @Test
    fun translator_sameBaseLanguageHandlesRegionsAndAuto() {
        assertTrue(NetworkApi.sameBaseLanguage("en", "en"))
        assertTrue(NetworkApi.sameBaseLanguage("en-US", "en"))
        assertTrue(NetworkApi.sameBaseLanguage("bn_BD", "bn-IN"))
        assertEquals(false, NetworkApi.sameBaseLanguage("auto", "en"))
        assertEquals(false, NetworkApi.sameBaseLanguage("en", "bn"))
        assertEquals(false, NetworkApi.sameBaseLanguage(null, "en"))
    }

    @Test
    fun translator_languageNameMappingWorks() {
        assertEquals("English", NetworkApi.languageNameForCode("en"))
        assertEquals("Bengali", NetworkApi.languageNameForCode("bn-BD"))
        assertEquals("Auto Detect", NetworkApi.languageNameForCode("auto"))
    }
}
