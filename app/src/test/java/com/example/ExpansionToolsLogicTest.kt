package com.example

import com.example.data.logic.AudioTagLogic
import com.example.data.logic.ColorExtractorLogic
import com.example.data.logic.ContrastCheckerLogic
import com.example.data.logic.DateDifferenceLogic
import com.example.data.logic.DateDifferenceLogic.SimpleDate
import com.example.data.logic.HttpHeaderSecurityLogic
import com.example.data.logic.ImageBlurLogic
import com.example.data.logic.MacOuiLookupLogic
import com.example.data.logic.QrSafetyLogic
import com.example.data.logic.SecureRngLogic
import com.example.data.logic.SubnetCalculatorLogic
import com.example.data.logic.TextDiffLogic
import com.example.data.logic.TextIntegrityLogic
import com.example.data.logic.TotpLogic
import com.example.data.logic.UnitPriceLogic
import com.example.data.logic.WifiQrLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger

class ExpansionToolsLogicTest {

    // --- SubnetCalculatorLogic ---

    @Test
    fun subnet_slash24_privateClassC() {
        val res = SubnetCalculatorLogic.calculate("192.168.1.42/24").getOrThrow()
        assertEquals("192.168.1.0", res.networkAddress)
        assertEquals("192.168.1.255", res.broadcastAddress)
        assertEquals("255.255.255.0", res.subnetMask)
        assertEquals("0.0.0.255", res.wildcardMask)
        assertEquals("192.168.1.1", res.firstUsableHost)
        assertEquals("192.168.1.254", res.lastUsableHost)
        assertEquals(256L, res.totalAddresses)
        assertEquals(254L, res.usableHosts)
        assertEquals("Class C", res.ipClass)
        assertTrue(res.isPrivate)
        assertFalse(res.isLoopback)
    }

    @Test
    fun subnet_slash30_slash31_slash32_and_slash8() {
        val s30 = SubnetCalculatorLogic.calculate("10.0.0.1/30").getOrThrow()
        assertEquals(4L, s30.totalAddresses)
        assertEquals(2L, s30.usableHosts)
        assertEquals("10.0.0.1", s30.firstUsableHost)
        assertEquals("10.0.0.2", s30.lastUsableHost)

        val s31 = SubnetCalculatorLogic.calculate("10.0.0.2/31").getOrThrow()
        assertEquals(2L, s31.totalAddresses)
        assertEquals(2L, s31.usableHosts)
        assertEquals("10.0.0.2", s31.firstUsableHost)
        assertEquals("10.0.0.3", s31.lastUsableHost)
        assertNotNull(s31.note)

        val s32 = SubnetCalculatorLogic.calculate("127.0.0.1/32").getOrThrow()
        assertEquals(1L, s32.totalAddresses)
        assertEquals(1L, s32.usableHosts)
        assertTrue(s32.isLoopback)

        val s8 = SubnetCalculatorLogic.calculate("10.123.45.67/8").getOrThrow()
        assertEquals("10.0.0.0", s8.networkAddress)
        assertEquals("10.255.255.255", s8.broadcastAddress)
        assertEquals(16_777_216L, s8.totalAddresses)
        assertTrue(s8.isPrivate)
    }

    @Test
    fun subnet_invalidInputsFail() {
        assertTrue(SubnetCalculatorLogic.calculate("").isFailure)
        assertTrue(SubnetCalculatorLogic.calculate("999.0.0.1/24").isFailure)
        assertTrue(SubnetCalculatorLogic.calculate("192.168.1.0/33").isFailure)
        assertTrue(SubnetCalculatorLogic.calculate("192.168.1/24").isFailure)
    }

    // --- MacOuiLookupLogic ---

    @Test
    fun mac_knownVendorsAndNormalization() {
        val google = MacOuiLookupLogic.lookup("00-1a-11-aa-bb-cc").getOrThrow()
        assertEquals("00:1A:11:AA:BB:CC", google.normalizedMac)
        assertEquals("00:1A:11", google.ouiPrefix)
        assertEquals("Google, Inc.", google.vendor)
        assertFalse(google.isLocallyAdministered)
        assertFalse(google.isMulticast)

        val rpi = MacOuiLookupLogic.lookup("b827.eb12.3456").getOrThrow()
        assertEquals("B8:27:EB:12:34:56", rpi.normalizedMac)
        assertEquals("Raspberry Pi Foundation", rpi.vendor)
    }

    @Test
    fun mac_localMulticastBroadcastAndInvalid() {
        val local = MacOuiLookupLogic.lookup("DA:A1:19:00:11:22").getOrThrow()
        assertTrue(local.isLocallyAdministered)
        assertFalse(local.isMulticast)

        val mcast = MacOuiLookupLogic.lookup("01:00:5E:00:00:FB").getOrThrow()
        assertTrue(mcast.isMulticast)

        val bcast = MacOuiLookupLogic.lookup("FF:FF:FF:FF:FF:FF").getOrThrow()
        assertTrue(bcast.note.contains("Broadcast"))

        assertTrue(MacOuiLookupLogic.lookup("00:11:22:33").isFailure)
    }

    // --- HttpHeaderSecurityLogic ---

    @Test
    fun httpHeader_normalizationAndEvaluation() {
        assertEquals("https://example.com", HttpHeaderSecurityLogic.normalizeHttpUrl("example.com").getOrThrow())
        assertTrue(HttpHeaderSecurityLogic.normalizeHttpUrl("ftp://example.com").isFailure)
        assertEquals("example.com", HttpHeaderSecurityLogic.normalizeHostname("https://EXAMPLE.COM/path").getOrThrow())
        assertTrue(HttpHeaderSecurityLogic.normalizeHostname("").isFailure)

        val checks = HttpHeaderSecurityLogic.evaluateSecurityHeaders(
            mapOf(
                "Strict-Transport-Security" to listOf("max-age=31536000"),
                "X-Content-Type-Options" to listOf("nosniff"),
            ),
        )
        assertTrue(checks.first { it.headerName == "strict-transport-security" }.present)
        assertTrue(checks.first { it.headerName == "x-content-type-options" }.present)
        assertFalse(checks.first { it.headerName == "content-security-policy" }.present)
    }

    // --- QrSafetyLogic ---

    @Test
    fun qrSafety_detectsRiskLevelsAccurately() {
        val safeHttps = QrSafetyLogic.analyzePayload("https://example.org/docs")
        assertEquals(QrSafetyLogic.RiskLevel.SAFE, safeHttps.riskLevel)
        assertTrue(safeHttps.canOpenExternally)

        val http = QrSafetyLogic.analyzePayload("http://example.org")
        assertEquals(QrSafetyLogic.RiskLevel.CAUTION, http.riskLevel)

        val js = QrSafetyLogic.analyzePayload("javascript:alert(1)")
        assertEquals(QrSafetyLogic.RiskLevel.HIGH, js.riskLevel)
        assertFalse(js.canOpenExternally)

        val intent = QrSafetyLogic.analyzePayload("intent://scan/#Intent;end")
        assertEquals(QrSafetyLogic.RiskLevel.HIGH, intent.riskLevel)

        val rawIp = QrSafetyLogic.analyzePayload("http://192.168.1.5/admin")
        assertEquals(QrSafetyLogic.RiskLevel.CAUTION, rawIp.riskLevel)

        val shortener = QrSafetyLogic.analyzePayload("https://bit.ly/3abc")
        assertEquals(QrSafetyLogic.RiskLevel.CAUTION, shortener.riskLevel)

        val puny = QrSafetyLogic.analyzePayload("https://xn--pple-43d.com")
        assertEquals(QrSafetyLogic.RiskLevel.HIGH, puny.riskLevel)

        val userInfo = QrSafetyLogic.analyzePayload("https://bank.com@evil.example")
        assertEquals(QrSafetyLogic.RiskLevel.HIGH, userInfo.riskLevel)

        val apk = QrSafetyLogic.analyzePayload("https://example.org/app.apk")
        assertEquals(QrSafetyLogic.RiskLevel.HIGH, apk.riskLevel)

        val openWifi = QrSafetyLogic.analyzePayload("WIFI:T:nopass;S:CafeWifi;P:;;")
        assertEquals(QrSafetyLogic.RiskLevel.CAUTION, openWifi.riskLevel)
        assertFalse(openWifi.canOpenExternally)

        val wpaWifi = QrSafetyLogic.analyzePayload("WIFI:T:WPA;S:Home;P:secret123;;")
        assertEquals(QrSafetyLogic.RiskLevel.SAFE, wpaWifi.riskLevel)
    }

    // --- TotpLogic (Official RFC 6238 test vectors) ---

    @Test
    fun totp_rfc6238OfficialVectors() {
        // Base32 of ASCII "12345678901234567890" (20 bytes) for SHA-1
        val secretSha1 = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
        val r59 = TotpLogic.generateCode(
            TotpLogic.TotpConfig("test", "RFC", secretSha1, TotpLogic.HashAlgorithm.SHA1, digits = 8, periodSeconds = 30),
            epochSeconds = 59L,
        ).getOrThrow()
        assertEquals("94287082", r59.code)

        val r1111111109 = TotpLogic.generateCode(
            TotpLogic.TotpConfig("test", "RFC", secretSha1, TotpLogic.HashAlgorithm.SHA1, digits = 8, periodSeconds = 30),
            epochSeconds = 1111111109L,
        ).getOrThrow()
        assertEquals("07081804", r1111111109.code)

        // Base32 of ASCII "12345678901234567890123456789012" (32 bytes) for SHA-256
        val secretSha256 = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZA"
        val r256 = TotpLogic.generateCode(
            TotpLogic.TotpConfig("test", "RFC", secretSha256, TotpLogic.HashAlgorithm.SHA256, digits = 8, periodSeconds = 30),
            epochSeconds = 59L,
        ).getOrThrow()
        assertEquals("46119246", r256.code)

        // Base32 of 64-byte RFC 6238 SHA-512 secret ("12345678901234567890" * 3 + "1234")
        val secretSha512 = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQGEZDGNA"
        val r512 = TotpLogic.generateCode(
            TotpLogic.TotpConfig("test", "RFC", secretSha512, TotpLogic.HashAlgorithm.SHA512, digits = 8, periodSeconds = 30),
            epochSeconds = 59L,
        ).getOrThrow()
        assertEquals("90693936", r512.code)
    }

    @Test
    fun totp_base32AndOtpAuthParsing() {
        assertTrue(TotpLogic.decodeBase32("INVALID!189").isFailure)
        assertTrue(TotpLogic.decodeBase32("").isFailure)

        val uri = "otpauth://totp/Acme%20Corp:alice@example.com?secret=JBSWY3DPEHPK3PXP&issuer=Acme%20Corp&algorithm=SHA256&digits=8&period=60"
        val cfg = TotpLogic.parseOtpAuthUri(uri).getOrThrow()
        assertEquals("Acme Corp", cfg.issuer)
        assertEquals("alice@example.com", cfg.label)
        assertEquals("JBSWY3DPEHPK3PXP", cfg.secretBase32)
        assertEquals(TotpLogic.HashAlgorithm.SHA256, cfg.algorithm)
        assertEquals(8, cfg.digits)
        assertEquals(60, cfg.periodSeconds)

        assertTrue(TotpLogic.parseOtpAuthUri("otpauth://hotp/Test?secret=JBSWY3DPEHPK3PXP").isFailure)
        assertTrue(TotpLogic.parseOtpAuthUri("otpauth://totp/Test").isFailure)
    }

    // --- SecureRngLogic ---

    @Test
    fun secureRng_rangesAndHex() {
        val exact = SecureRngLogic.randomIntegerInRange(BigInteger.valueOf(7), BigInteger.valueOf(7)).getOrThrow()
        assertEquals(BigInteger.valueOf(7), exact)

        assertTrue(SecureRngLogic.randomIntegerInRange(BigInteger.TEN, BigInteger.ONE).isFailure)

        val hugeMin = BigInteger("1000000000000000000000000")
        val hugeMax = BigInteger("1000000000000000000000999")
        val sample = SecureRngLogic.randomIntegerInRange(hugeMin, hugeMax).getOrThrow()
        assertTrue(sample in hugeMin..hugeMax)

        val hexUpper = SecureRngLogic.randomHexBytes(16, uppercase = true).getOrThrow()
        assertEquals(32, hexUpper.length)
        assertTrue(hexUpper.all { it in '0'..'9' || it in 'A'..'F' })

        assertTrue(SecureRngLogic.randomHexBytes(0).isFailure)
        assertTrue(SecureRngLogic.randomHexBytes(513).isFailure)
    }

    // --- WifiQrLogic ---

    @Test
    fun wifiQr_escapingAndValidation() {
        val payload = WifiQrLogic.buildPayload(
            ssid = "My;Home:Net,1\\2",
            password = "pass;word:1",
            security = WifiQrLogic.SecurityType.WPA,
            hidden = true,
        ).getOrThrow()
        assertEquals("WIFI:T:WPA;S:My\\;Home\\:Net\\,1\\\\2;P:pass\\;word\\:1;H:true;;", payload)

        val open = WifiQrLogic.buildPayload("Guest", "", WifiQrLogic.SecurityType.NONE, false).getOrThrow()
        assertEquals("WIFI:T:nopass;S:Guest;P:;;", open)

        assertTrue(WifiQrLogic.buildPayload("", "pw", WifiQrLogic.SecurityType.WPA, false).isFailure)
        assertTrue(WifiQrLogic.buildPayload("Home", "", WifiQrLogic.SecurityType.WPA, false).isFailure)
    }

    // --- TextIntegrityLogic ---

    @Test
    fun textIntegrity_sha256MatchAndMismatch() {
        val match = TextIntegrityLogic.compareTexts("AeroKit", "AeroKit")
        assertTrue(match.isMatch)
        assertEquals(64, match.hashA.length)
        assertEquals(match.hashA, match.hashB)

        val mismatch = TextIntegrityLogic.compareTexts("AeroKit", "aerokit")
        assertFalse(mismatch.isMatch)
    }

    // --- UnitPriceLogic ---

    @Test
    fun unitPrice_comparisonsAndValidation() {
        val weight = UnitPriceLogic.compareProducts(
            listOf(
                UnitPriceLogic.ProductInput("A", 4.0, 500.0, UnitPriceLogic.PriceUnit.GRAM),
                UnitPriceLogic.ProductInput("B", 7.0, 1.0, UnitPriceLogic.PriceUnit.KILOGRAM),
            ),
        ).getOrThrow()
        assertFalse(weight[0].isBestValue)
        assertTrue(weight[1].isBestValue)
        assertEquals(8.0, weight[0].pricePerBaseUnit, 1e-6)
        assertEquals(7.0, weight[1].pricePerBaseUnit, 1e-6)

        val volume = UnitPriceLogic.compareProducts(
            listOf(
                UnitPriceLogic.ProductInput("A", 2.0, 500.0, UnitPriceLogic.PriceUnit.MILLILITER),
                UnitPriceLogic.ProductInput("B", 4.0, 1.0, UnitPriceLogic.PriceUnit.LITER),
            ),
        ).getOrThrow()
        assertTrue(volume[0].isBestValue && volume[1].isBestValue)

        val count = UnitPriceLogic.compareProducts(
            listOf(
                UnitPriceLogic.ProductInput("Single", 1.0, 1.0, UnitPriceLogic.PriceUnit.ITEM),
                UnitPriceLogic.ProductInput("Dozen", 6.0, 1.0, UnitPriceLogic.PriceUnit.DOZEN),
            ),
        ).getOrThrow()
        assertTrue(count[1].isBestValue)

        assertTrue(
            UnitPriceLogic.compareProducts(
                listOf(
                    UnitPriceLogic.ProductInput("A", 1.0, 0.0, UnitPriceLogic.PriceUnit.GRAM),
                    UnitPriceLogic.ProductInput("B", 1.0, 100.0, UnitPriceLogic.PriceUnit.GRAM),
                ),
            ).isFailure,
        )
        assertTrue(
            UnitPriceLogic.compareProducts(
                listOf(
                    UnitPriceLogic.ProductInput("A", 1.0, 100.0, UnitPriceLogic.PriceUnit.GRAM),
                    UnitPriceLogic.ProductInput("B", 1.0, 1.0, UnitPriceLogic.PriceUnit.LITER),
                ),
            ).isFailure,
        )
    }

    // --- DateDifferenceLogic ---

    @Test
    fun dateDiff_leapYearsAndPastDirection() {
        val same = DateDifferenceLogic.calculate(SimpleDate(2025, 5, 10), SimpleDate(2025, 5, 10))
        assertEquals(0L, same.totalDays)
        assertFalse(same.isPast)
        assertFalse(same.includesLeapDay)

        val leap = DateDifferenceLogic.calculate(SimpleDate(2024, 2, 28), SimpleDate(2024, 3, 1))
        assertEquals(2L, leap.totalDays)
        assertTrue(leap.includesLeapDay)

        val nonLeap = DateDifferenceLogic.calculate(SimpleDate(2023, 2, 28), SimpleDate(2023, 3, 1))
        assertEquals(1L, nonLeap.totalDays)
        assertFalse(nonLeap.includesLeapDay)

        val past = DateDifferenceLogic.calculate(SimpleDate(2026, 1, 15), SimpleDate(2024, 1, 15))
        assertTrue(past.isPast)
        assertEquals(2, past.years)
        assertEquals(0, past.months)
        assertEquals(0, past.days)
        assertEquals(731L, past.totalDays) // 2024 is leap year
        assertTrue(past.includesLeapDay)

        // Verify century non-leap & 400-year leap
        assertFalse(DateDifferenceLogic.isLeapYear(1900))
        assertTrue(DateDifferenceLogic.isLeapYear(2000))
        assertEquals(SimpleDate(2024, 3, 1), SimpleDate(2024, 2, 28).plusDays(2))
    }

    // --- TextDiffLogic ---

    @Test
    fun textDiff_lcsSummary() {
        val summary = TextDiffLogic.diffLines("alpha\nbeta\ngamma", "alpha\nbeta2\ngamma\ndelta")
        assertEquals(2, summary.unchangedCount)
        assertEquals(1, summary.removedCount)
        assertEquals(2, summary.addedCount)

        val empty = TextDiffLogic.diffLines("", "")
        assertEquals(0, empty.lines.size)
    }

    // --- ContrastCheckerLogic ---

    @Test
    fun contrast_wcagThresholds() {
        val black = ContrastCheckerLogic.parseHex("#000")!!
        val white = ContrastCheckerLogic.parseHex("#FFFFFF")!!
        val bw = ContrastCheckerLogic.evaluate(black, white)
        assertEquals(21.0, bw.ratio, 0.01)
        assertTrue(bw.aaNormalPass && bw.aaaNormalPass && bw.aaLargePass && bw.aaaLargePass)

        val ww = ContrastCheckerLogic.evaluate(white, white)
        assertEquals(1.0, ww.ratio, 0.01)
        assertFalse(ww.aaNormalPass || ww.aaLargePass)

        assertNull(ContrastCheckerLogic.parseHex("12345"))
        assertNull(ContrastCheckerLogic.parseHex("#GGGGGG"))
    }

    // --- ColorExtractorLogic ---

    @Test
    fun colorExtractor_paletteOrderingAndAlphaSkip() {
        val red = 0xFFFF0000.toInt()
        val blue = 0xFF0000FF.toInt()
        val transparent = 0x0000FF00
        val pixels = intArrayOf(red, red, red, blue, transparent)
        val palette = ColorExtractorLogic.extractDominantColors(pixels, maxColors = 4)
        assertEquals(2, palette.size)
        assertEquals("#FF0000", palette[0].hex)
        assertEquals(75f, palette[0].sharePercent, 0.01f)
        assertEquals("#0000FF", palette[1].hex)
        assertEquals("0°, 100%, 50%", ColorExtractorLogic.rgbToHslString(255, 0, 0))
    }

    // --- ImageBlurLogic ---

    @Test
    fun imageBlur_radiusZeroIdentityAndSmoothing() {
        val w = 5
        val h = 1
        val pixels = intArrayOf(
            0xFF000000.toInt(),
            0xFF000000.toInt(),
            0xFFFFFFFF.toInt(),
            0xFF000000.toInt(),
            0xFF000000.toInt(),
        )
        val same = ImageBlurLogic.applyBoxBlur(pixels, w, h, radius = 0)
        assertEquals(pixels.toList(), same.toList())

        val blurred = ImageBlurLogic.applyBoxBlur(pixels, w, h, radius = 1, passes = 1)
        val centerR = (blurred[2] ushr 16) and 0xFF
        val neighborR = (blurred[1] ushr 16) and 0xFF
        assertTrue(centerR < 255)
        assertTrue(neighborR > 0)
    }

    // --- AudioTagLogic ---

    @Test
    fun audioTag_mp3DetectionAndId3v23RoundTrip() {
        val tagBytes = AudioTagLogic.buildId3v23TagBytes(
            AudioTagLogic.AudioTags(
                title = "Aero Song",
                artist = "AeroKit",
                album = "Tests",
                year = "2026",
                genre = "Electronic",
                comment = "Offline tag",
            ),
        )
        assertTrue(AudioTagLogic.isMp3Bytes(tagBytes, "track.mp3"))
        assertEquals(tagBytes.size, AudioTagLogic.findId3v2EndOffset(tagBytes))
        assertEquals(0, AudioTagLogic.findId3v2EndOffset(byteArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9)))
        assertFalse(AudioTagLogic.isMp3Bytes(byteArrayOf(0x66, 0x4C, 0x61, 0x43), "track.flac"))
    }
}
