package com.example.aerokit

import android.Manifest
import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.data.ConnectionMonitorRepository
import com.example.aerokit.data.DnsLookupResult
import com.example.aerokit.data.DualStackPublicIpResult
import com.example.aerokit.data.IpLookupDetails
import com.example.aerokit.data.NetworkDashboardSnapshot
import com.example.aerokit.data.NetworkDiagnosticsRepository
import com.example.aerokit.data.NetworkDiagnosticsSessionStore
import com.example.aerokit.data.NetworkProbesEngine
import com.example.aerokit.data.NetworkReportBuilder
import com.example.aerokit.data.NetworkReportConsent
import com.example.aerokit.data.NetworkTransportType
import com.example.aerokit.data.PingProbeMethod
import com.example.aerokit.data.PingSample
import com.example.aerokit.data.SpeedTestHistoryRepository
import com.example.aerokit.data.SpeedTestRecord
import com.example.aerokit.data.WifiConnectionSummary
import com.example.aerokit.data.WifiScanAp
import com.example.aerokit.ui.screens.DnsLookupViewModel
import com.example.aerokit.ui.screens.PingTestViewModel
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.net.InetAddress
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NetworkConnectivityCenterTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        ConnectionMonitorRepository.resetForTest()
        NetworkDiagnosticsSessionStore.clearForTest()
        SpeedTestHistoryRepository.resetCacheForTest()
    }

    @After
    fun tearDown() {
        ConnectionMonitorRepository.resetForTest()
        NetworkDiagnosticsSessionStore.clearForTest()
    }

    @Test
    fun dashboardSnapshot_distinguishesWifiCellularAndOfflineAndMonitorTracksTransitions() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val shadowCm = Shadows.shadowOf(cm)

        // 1. Wi-Fi validated
        val wifiCaps = ShadowNetworkCapabilities.newInstance()
        Shadows.shadowOf(wifiCaps).apply {
            addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }
        val activeNet = cm.activeNetwork
        assertNotNull(activeNet)
        shadowCm.setNetworkCapabilities(activeNet, wifiCaps)

        val wifiSnap = NetworkDiagnosticsRepository.readDashboardSnapshot(context)
        assertEquals(NetworkTransportType.WIFI, wifiSnap.transportType)
        assertTrue(wifiSnap.isConnected)
        assertTrue(wifiSnap.isInternetValidated)
        assertTrue(ConnectionMonitorRepository.recordSnapshotTransitionIfChanged(context, wifiSnap))
        // Identical duplicate snapshot does not create duplicate log entry
        assertFalse(ConnectionMonitorRepository.recordSnapshotTransitionIfChanged(context, wifiSnap))

        // 2. Switched to Mobile Data
        val cellCaps = ShadowNetworkCapabilities.newInstance()
        Shadows.shadowOf(cellCaps).apply {
            addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }
        shadowCm.setNetworkCapabilities(activeNet, cellCaps)
        val cellSnap = NetworkDiagnosticsRepository.readDashboardSnapshot(context)
        assertEquals(NetworkTransportType.CELLULAR, cellSnap.transportType)
        assertTrue(ConnectionMonitorRepository.recordSnapshotTransitionIfChanged(context, cellSnap))

        // 3. Offline transition
        shadowCm.setNetworkCapabilities(activeNet, null)
        val offlineSnap = NetworkDiagnosticsRepository.readDashboardSnapshot(context)
        assertEquals(NetworkTransportType.OFFLINE, offlineSnap.transportType)
        assertFalse(offlineSnap.isConnected)
        assertTrue(ConnectionMonitorRepository.recordSnapshotTransitionIfChanged(context, offlineSnap))

        val events = ConnectionMonitorRepository.eventsFlow.value
        assertEquals(3, events.size)
        assertEquals("Offline", events[0].statusTitle)
        assertTrue(events[1].statusTitle.contains("Mobile Data"))
        assertTrue(events[2].statusTitle.contains("Wi-Fi"))

        ConnectionMonitorRepository.clearHistory(context)
        assertTrue(ConnectionMonitorRepository.eventsFlow.value.isEmpty())
    }

    @Test
    fun wifiAnalyzer_handlesPermissionDeniedAndGrantedAndChannelMapping() {
        assertEquals(1, NetworkDiagnosticsRepository.frequencyToWifiChannel(2412))
        assertEquals(6, NetworkDiagnosticsRepository.frequencyToWifiChannel(2437))
        assertEquals(14, NetworkDiagnosticsRepository.frequencyToWifiChannel(2484))
        assertEquals(36, NetworkDiagnosticsRepository.frequencyToWifiChannel(5180))
        assertEquals(149, NetworkDiagnosticsRepository.frequencyToWifiChannel(5745))
        assertEquals(1, NetworkDiagnosticsRepository.frequencyToWifiChannel(5955))
        assertEquals("2.4 GHz", NetworkDiagnosticsRepository.frequencyToBandLabel(2437))
        assertEquals("5 GHz", NetworkDiagnosticsRepository.frequencyToBandLabel(5180))
        assertEquals("6 GHz", NetworkDiagnosticsRepository.frequencyToBandLabel(5955))
        assertEquals("Excellent", NetworkDiagnosticsRepository.rssiToQualityLabel(-45))
        assertEquals("Weak", NetworkDiagnosticsRepository.rssiToQualityLabel(-82))

        val app = context as Application
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.denyPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.NEARBY_WIFI_DEVICES
        )
        val wifiMgr = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        wifiMgr.isWifiEnabled = true

        val deniedSnap = NetworkDiagnosticsRepository.readWifiAnalyzerSnapshot(context)
        assertFalse(deniedSnap.hasPermission)
        assertTrue(deniedSnap.nearbyNetworks.isEmpty())
        assertTrue(deniedSnap.statusMessage.contains("permission", ignoreCase = true))

        shadowApp.grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.NEARBY_WIFI_DEVICES
        )
        val grantedSnap = NetworkDiagnosticsRepository.readWifiAnalyzerSnapshot(context)
        assertTrue(grantedSnap.hasPermission)
        assertTrue(grantedSnap.hasFineLocationPermission)
    }

    @Test
    fun wifiAnalyzer_deduplicatesDuplicateBssidAndFrequencyKeepingStrongest() {
        val raw = listOf(
            WifiScanAp("HomeWiFi", "AA:BB:CC:DD:EE:01", -70, 2437, 6, "2.4 GHz", "WPA2", "Fair", 0.5f),
            WifiScanAp("HomeWiFi", "aa:bb:cc:dd:ee:01", -52, 2437, 6, "2.4 GHz", "WPA2", "Very Good", 0.8f),
            WifiScanAp("HomeWiFi_5G", "AA:BB:CC:DD:EE:01", -60, 5180, 36, "5 GHz", "WPA3", "Very Good", 0.67f),
            WifiScanAp("Neighbor", "11:22:33:44:55:66", -48, 2412, 1, "2.4 GHz", "WPA2", "Excellent", 0.87f)
        )
        val deduped = NetworkDiagnosticsRepository.deduplicateNearbyNetworks(raw)
        assertEquals(3, deduped.size)
        assertEquals("Neighbor", deduped[0].ssid)
        assertEquals(-52, deduped[1].rssiDbm)
        assertEquals(2437, deduped[1].frequencyMhz)
        assertEquals(5180, deduped[2].frequencyMhz)
    }

    @Test
    fun dnsLookup_resolvesIpv4AndIpv6AndHandlesInvalidAndErrors() = runBlocking {
        assertTrue(NetworkProbesEngine.isValidDomainName("cloudflare.com"))
        assertTrue(NetworkProbesEngine.isValidDomainName("sub.example.co.uk"))
        assertFalse(NetworkProbesEngine.isValidDomainName("8.8.8.8"))
        assertFalse(NetworkProbesEngine.isValidDomainName("invalid host; ls"))

        val fakeResolver: (String) -> Array<InetAddress> = { host ->
            arrayOf(
                InetAddress.getByAddress(host, byteArrayOf(1, 1, 1, 1)),
                InetAddress.getByAddress(
                    host,
                    byteArrayOf(
                        0x26, 0x06, 0x47, 0x00, 0x47, 0x00, 0x00, 0x00,
                        0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x11, 0x11
                    )
                )
            )
        }
        val ok = NetworkProbesEngine.lookupDns("cloudflare.com", resolver = fakeResolver)
        assertTrue(ok.isSuccess)
        assertEquals(listOf("1.1.1.1"), ok.ipv4Addresses)
        assertEquals(listOf("2606:4700:4700:0:0:0:0:1111"), ok.ipv6Addresses)
        assertNull(ok.errorMessage)

        val ipRejected = NetworkProbesEngine.lookupDns("8.8.8.8", resolver = fakeResolver)
        assertFalse(ipRejected.isSuccess)
        assertNotNull(ipRejected.errorMessage)

        val nxDomain = NetworkProbesEngine.lookupDns("missing.invalid") {
            throw UnknownHostException("NXDOMAIN")
        }
        assertFalse(nxDomain.isSuccess)
        assertTrue(nxDomain.errorMessage!!.contains("failed", ignoreCase = true))
    }

    @Test
    fun pingEngine_validatesTargetsParsesOutputComputesStatsAndHandlesTimeout() = runBlocking {
        assertTrue(NetworkProbesEngine.isValidPingTarget("1.1.1.1"))
        assertTrue(NetworkProbesEngine.isValidPingTarget("google.com"))
        assertTrue(NetworkProbesEngine.isValidPingTarget("2001:4860:4860::8888"))
        assertFalse(NetworkProbesEngine.isValidPingTarget(""))
        assertFalse(NetworkProbesEngine.isValidPingTarget("8.8.8.8; rm -rf /"))
        assertFalse(NetworkProbesEngine.isValidPingTarget("host with spaces"))

        assertEquals(
            14.3,
            NetworkProbesEngine.parsePingTimeMs("64 bytes from 8.8.8.8: icmp_seq=1 ttl=117 time=14.3 ms")!!,
            0.001
        )

        val samples = listOf(
            PingSample(1, "1.1.1.1", 10.0, PingProbeMethod.ICMP, true),
            PingSample(2, "1.1.1.1", 20.0, PingProbeMethod.ICMP, true),
            PingSample(3, "1.1.1.1", null, PingProbeMethod.UNREACHABLE, false, "Timeout"),
            PingSample(4, "1.1.1.1", 30.0, PingProbeMethod.TCP_443, true)
        )
        val stats = NetworkProbesEngine.computePingResult(
            host = "1.1.1.1",
            resolvedIp = "1.1.1.1",
            samples = samples,
            plannedCount = 4,
            isRunning = false
        )
        assertEquals(4, stats.transmitted)
        assertEquals(3, stats.received)
        assertEquals(25.0, stats.packetLossPercent, 0.01)
        assertEquals(10.0, stats.minMs!!, 0.01)
        assertEquals(20.0, stats.avgMs!!, 0.01)
        assertEquals(30.0, stats.maxMs!!, 0.01)
        assertEquals(10.0, stats.jitterMs!!, 0.01)
        assertEquals("ICMP / TCP :443", stats.methodSummary)

        val emissions = NetworkProbesEngine.runPingSession(
            rawHost = "127.0.0.1",
            packetCount = 2,
            timeoutMs = 1000,
            singleProbeExecutor = { seq, _, addr, _ ->
                if (seq == 1) {
                    PingSample(seq, addr.hostAddress, 12.5, PingProbeMethod.TCP_443, true)
                } else {
                    PingSample(seq, addr.hostAddress, null, PingProbeMethod.UNREACHABLE, false, "Timeout")
                }
            }
        ).toList()

        val finalEmission = emissions.last()
        assertFalse(finalEmission.isRunning)
        assertEquals(2, finalEmission.transmitted)
        assertEquals(1, finalEmission.received)
        assertEquals(50.0, finalEmission.packetLossPercent, 0.01)

        val invalidEmissions = NetworkProbesEngine.runPingSession("bad host!").toList()
        assertNotNull(invalidEmissions.single().errorMessage)
    }

    @Test
    fun speedTestHistory_rejectsInvalidMeasurements() {
        val invalid = SpeedTestRecord(
            downloadMbps = Double.NaN,
            uploadMbps = 10.0,
            pingMs = 15.0,
            jitterMs = 2.0
        )
        assertFalse(SpeedTestHistoryRepository.isValidRecord(invalid))
        assertFalse(SpeedTestHistoryRepository.saveRecord(context, invalid))
    }

    @Test
    fun networkReport_redactsSensitiveFieldsUnlessConsented() {
        val dashboard = NetworkDashboardSnapshot(
            transportType = NetworkTransportType.WIFI,
            transportLabel = "Wi-Fi",
            connectionStatus = "Connected · Internet Validated",
            isConnected = true,
            isInternetValidated = true,
            isMetered = false,
            hasVpn = false,
            downstreamBandwidthMbps = 120,
            upstreamBandwidthMbps = 40,
            activeInterfaceName = "wlan0",
            localIpv4 = "192.168.1.44",
            localIpv6 = "fd00::44",
            dnsServers = listOf("192.168.1.1"),
            domain = null,
            interfaces = emptyList(),
            wifiSummary = WifiConnectionSummary(
                ssid = "MyHomePrivateWifi",
                bssid = "AA:BB:CC:DD:EE:FF",
                rssiDbm = -52,
                linkSpeedMbps = 433,
                rxLinkSpeedMbps = 433,
                txLinkSpeedMbps = 400,
                frequencyMhz = 5180,
                channel = 36,
                bandLabel = "5 GHz",
                signalQuality = "Very Good",
                isIdentifierRestricted = false
            ),
            mobileSummary = null
        )
        val publicIp = IpLookupDetails(ip = "203.0.113.99", ipVersion = "IPv4", providerName = "ipwho.is")
        val dualStack = DualStackPublicIpResult(ipv4 = "203.0.113.99", ipv6 = null, ipv4Status = "Available", ipv6Status = "Unavailable")
        val dns = DnsLookupResult("cloudflare.com", null, listOf("1.1.1.1"), emptyList(), 12L)

        val redactedText = NetworkReportBuilder.buildPlainTextReport(
            dashboard = dashboard,
            publicIp = publicIp,
            dualStackIp = dualStack,
            wifi = null,
            latestSpeedTest = null,
            latestPing = null,
            latestDns = dns,
            monitorEvents = emptyList(),
            consent = NetworkReportConsent(
                includePublicIp = false,
                includeLocalAddresses = false,
                includeWifiIdentifiers = false,
                includeMobileOperator = false
            )
        )
        assertFalse(redactedText.contains("203.0.113.99"))
        assertFalse(redactedText.contains("192.168.1.44"))
        assertFalse(redactedText.contains("MyHomePrivateWifi"))
        assertFalse(redactedText.contains("AA:BB:CC:DD:EE:FF"))
        assertTrue(redactedText.contains("[Excluded by privacy toggle]"))
        assertTrue(redactedText.contains("-52 dBm"))

        val consentedJson = NetworkReportBuilder.buildJsonReport(
            dashboard = dashboard,
            publicIp = publicIp,
            dualStackIp = dualStack,
            wifi = null,
            latestSpeedTest = null,
            latestPing = null,
            latestDns = dns,
            monitorEvents = emptyList(),
            consent = NetworkReportConsent(
                includePublicIp = true,
                includeLocalAddresses = true,
                includeWifiIdentifiers = true,
                includeMobileOperator = true
            )
        )
        assertTrue(consentedJson.contains("203.0.113.99"))
        assertTrue(consentedJson.contains("192.168.1.44"))
        assertTrue(consentedJson.contains("MyHomePrivateWifi"))
        assertTrue(consentedJson.contains("AA:BB:CC:DD:EE:FF"))
    }

    @Test
    fun pingAndDnsViewModels_preserveConfigurationInputs() {
        val pingVm = PingTestViewModel()
        pingVm.setHostInput("8.8.8.8")
        pingVm.setPacketCount(6)
        pingVm.setTimeoutMs(4000)
        assertEquals("8.8.8.8", pingVm.hostInput.value)
        assertEquals(6, pingVm.packetCount.value)
        assertEquals(4000, pingVm.timeoutMs.value)

        val dnsVm = DnsLookupViewModel()
        dnsVm.setDomainInput("github.com")
        assertEquals("github.com", dnsVm.domainInput.value)
    }
}
