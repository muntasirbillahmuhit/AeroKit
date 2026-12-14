package com.example.aerokit

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.data.IpInfoIoResponse
import com.example.aerokit.data.IpInfoRepository
import com.example.aerokit.data.IpLookupDetails
import com.example.aerokit.data.IpWhoIsConnection
import com.example.aerokit.data.IpWhoIsCurrency
import com.example.aerokit.data.IpWhoIsFlag
import com.example.aerokit.data.IpWhoIsResponse
import com.example.aerokit.data.IpWhoIsTimezone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class IpInfoRepositoryTest {

    @Test
    fun isValidIpLiteral_acceptsValidIpv4AndIpv6() {
        assertTrue(IpInfoRepository.isValidIpLiteral("8.8.8.8"))
        assertTrue(IpInfoRepository.isValidIpLiteral(" 1.1.1.1 "))
        assertTrue(IpInfoRepository.isValidIpLiteral("192.168.0.1"))
        assertTrue(IpInfoRepository.isValidIpLiteral("2001:4860:4860::8888"))
        assertTrue(IpInfoRepository.isValidIpLiteral("2606:4700:4700:0000:0000:0000:0000:1111"))
        assertTrue(IpInfoRepository.isValidIpLiteral("::1"))
        assertTrue(IpInfoRepository.isValidIpLiteral("::ffff:192.0.2.128"))
    }

    @Test
    fun isValidIpLiteral_rejectsInvalidInputsAndHostnames() {
        assertFalse(IpInfoRepository.isValidIpLiteral(""))
        assertFalse(IpInfoRepository.isValidIpLiteral("   "))
        assertFalse(IpInfoRepository.isValidIpLiteral("999.1.1.1"))
        assertFalse(IpInfoRepository.isValidIpLiteral("8.8.8"))
        assertFalse(IpInfoRepository.isValidIpLiteral("google.com"))
        assertFalse(IpInfoRepository.isValidIpLiteral("2001::8888::1"))
        assertFalse(IpInfoRepository.isValidIpLiteral("2001:db8:zzzz::1"))
    }

    @Test
    fun mapIpWhoIsResponse_mapsFullDetails() {
        val response = IpWhoIsResponse(
            ip = "8.8.8.8",
            success = true,
            message = null,
            type = "IPv4",
            continent = "North America",
            country = "United States",
            countryCode = "US",
            region = "California",
            city = "Mountain View",
            latitude = 37.386,
            longitude = -122.0838,
            postal = "94035",
            flag = IpWhoIsFlag(emoji = "🇺🇸"),
            connection = IpWhoIsConnection(
                asn = 15169L,
                org = "Google LLC",
                isp = "Google LLC",
                domain = "google.com"
            ),
            timezone = IpWhoIsTimezone(
                id = "America/Los_Angeles",
                abbr = "PST",
                utc = "-08:00"
            ),
            currency = IpWhoIsCurrency(code = "USD", symbol = "$")
        )

        val result = IpInfoRepository.mapIpWhoIsResponse(response)
        assertTrue(result.isSuccess)
        val details = result.getOrThrow()
        assertEquals("8.8.8.8", details.ip)
        assertEquals("IPv4", details.ipVersion)
        assertEquals("Mountain View, California, United States", details.formattedLocation())
        assertEquals("37.3860, -122.0838", details.formattedCoordinates())
        assertEquals("America/Los_Angeles (UTC-08:00)", details.formattedTimezone())
        assertEquals("AS15169", details.asn)
        assertEquals("Google LLC", details.isp)
        assertEquals("google.com", details.domain)
        assertEquals("USD", details.currencyCode)
        assertEquals("🇺🇸", details.flagEmoji)
        assertEquals("ipwho.is", details.providerName)
    }

    @Test
    fun mapIpWhoIsResponse_returnsFailureWhenRejectedOrMissingIp() {
        val rejected = IpWhoIsResponse(
            ip = "127.0.0.1",
            success = false,
            message = "Reserved range",
            type = null,
            continent = null,
            country = null,
            countryCode = null,
            region = null,
            city = null,
            latitude = null,
            longitude = null,
            postal = null,
            flag = null,
            connection = null,
            timezone = null,
            currency = null
        )
        val rejectedResult = IpInfoRepository.mapIpWhoIsResponse(rejected)
        assertTrue(rejectedResult.isFailure)
        assertEquals("Reserved range", rejectedResult.exceptionOrNull()?.message)

        val missingIp = rejected.copy(ip = null, success = true, message = null)
        val missingResult = IpInfoRepository.mapIpWhoIsResponse(missingIp)
        assertTrue(missingResult.isFailure)
    }

    @Test
    fun mapIpInfoIoResponse_parsesCoordinatesOrgAsnAndFlag() {
        val response = IpInfoIoResponse(
            ip = "1.1.1.1",
            hostname = "one.one.one.one",
            city = "Sydney",
            region = "New South Wales",
            country = "AU",
            loc = "-33.8688,151.2093",
            org = "AS13335 Cloudflare, Inc.",
            postal = "2000",
            timezone = "Australia/Sydney"
        )

        val result = IpInfoRepository.mapIpInfoIoResponse(response)
        assertTrue(result.isSuccess)
        val details = result.getOrThrow()
        assertEquals("1.1.1.1", details.ip)
        assertEquals("IPv4", details.ipVersion)
        assertEquals("AS13335", details.asn)
        assertEquals("Cloudflare, Inc.", details.organization)
        assertEquals("Cloudflare, Inc.", details.isp)
        assertEquals("one.one.one.one", details.hostname)
        assertEquals(-33.8688, details.latitude!!, 0.0001)
        assertEquals(151.2093, details.longitude!!, 0.0001)
        assertEquals("🇦🇺", details.flagEmoji)
        assertEquals("ipinfo.io", details.providerName)

        val missingIp = IpInfoRepository.mapIpInfoIoResponse(response.copy(ip = " "))
        assertTrue(missingIp.isFailure)
    }

    @Test
    fun ipLookupDetails_formattingAndShareSummary() {
        val minimal = IpLookupDetails(
            ip = "2001:4860:4860::8888",
            ipVersion = "IPv6",
            providerName = "ipify.org"
        )
        assertEquals("Unavailable", minimal.formattedLocation())
        assertNull(minimal.formattedCoordinates())
        assertNull(minimal.formattedTimezone())
        val summary = minimal.toShareSummary()
        assertTrue(summary.contains("2001:4860:4860::8888 (IPv6)"))
        assertTrue(summary.contains("Source: ipify.org"))
    }

    @Test
    fun readDeviceNetworkSnapshot_returnsValidSnapshotInRobolectric() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = IpInfoRepository.readDeviceNetworkSnapshot(context)
        assertNotNull(snapshot)
        assertTrue(snapshot.transport.isNotBlank())
        assertTrue(snapshot.localIpv4.isNotBlank())
    }
}
