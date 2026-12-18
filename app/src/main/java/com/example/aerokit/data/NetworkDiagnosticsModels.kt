package com.example.aerokit.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import java.util.UUID

enum class NetworkTransportType(val label: String) {
    WIFI("Wi-Fi"),
    CELLULAR("Mobile Data"),
    ETHERNET("Ethernet"),
    VPN("VPN"),
    OTHER("Network"),
    OFFLINE("Offline")
}

data class NetworkInterfaceSummary(
    val name: String,
    val displayName: String,
    val isUp: Boolean,
    val mtu: Int?,
    val ipv4Addresses: List<String>,
    val ipv6Addresses: List<String>
)

data class WifiConnectionSummary(
    val ssid: String?,
    val bssid: String?,
    val rssiDbm: Int?,
    val linkSpeedMbps: Int?,
    val rxLinkSpeedMbps: Int?,
    val txLinkSpeedMbps: Int?,
    val frequencyMhz: Int?,
    val channel: Int?,
    val bandLabel: String?,
    val signalQuality: String,
    val isIdentifierRestricted: Boolean
)

data class MobileNetworkSummary(
    val operatorName: String?,
    val simOperatorName: String?,
    val networkGeneration: String,
    val isRoaming: Boolean,
    val isMetered: Boolean,
    val capabilityNote: String? = null
)

data class NetworkDashboardSnapshot(
    val transportType: NetworkTransportType,
    val transportLabel: String,
    val connectionStatus: String,
    val isConnected: Boolean,
    val isInternetValidated: Boolean,
    val isMetered: Boolean,
    val hasVpn: Boolean,
    val downstreamBandwidthMbps: Int?,
    val upstreamBandwidthMbps: Int?,
    val activeInterfaceName: String?,
    val localIpv4: String,
    val localIpv6: String?,
    val dnsServers: List<String>,
    val domain: String?,
    val interfaces: List<NetworkInterfaceSummary>,
    val wifiSummary: WifiConnectionSummary?,
    val mobileSummary: MobileNetworkSummary?,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class WifiScanAp(
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val channel: Int?,
    val bandLabel: String,
    val capabilities: String,
    val qualityLabel: String,
    val normalizedLevel: Float
)

data class WifiAnalyzerSnapshot(
    val hardwareAvailable: Boolean,
    val wifiEnabled: Boolean,
    val hasPermission: Boolean,
    val hasFineLocationPermission: Boolean,
    val locationServicesEnabled: Boolean,
    val connection: WifiConnectionSummary?,
    val nearbyNetworks: List<WifiScanAp>,
    val statusMessage: String,
    val lastScanAttemptedAtMillis: Long? = null
)

enum class PingProbeMethod(val label: String) {
    ICMP("ICMP"),
    TCP_443("TCP :443"),
    TCP_80("TCP :80"),
    INET_REACHABLE("OS Reachable"),
    UNREACHABLE("Timeout / Unreachable")
}

data class PingSample(
    val sequence: Int,
    val targetIp: String?,
    val rttMs: Double?,
    val method: PingProbeMethod,
    val success: Boolean,
    val errorReason: String? = null
)

data class PingTestConfig(
    val host: String,
    val packetCount: Int = 4,
    val timeoutMs: Int = 2000
)

data class PingTestResult(
    val host: String,
    val resolvedIp: String?,
    val samples: List<PingSample>,
    val transmitted: Int,
    val received: Int,
    val packetLossPercent: Double,
    val minMs: Double?,
    val avgMs: Double?,
    val maxMs: Double?,
    val jitterMs: Double?,
    val methodSummary: String,
    val isRunning: Boolean = false,
    val errorMessage: String? = null,
    val completedAtMillis: Long = System.currentTimeMillis()
)

data class DnsLookupResult(
    val domain: String,
    val canonicalHostName: String?,
    val ipv4Addresses: List<String>,
    val ipv6Addresses: List<String>,
    val durationMs: Long,
    val lookedUpAtMillis: Long = System.currentTimeMillis(),
    val errorMessage: String? = null
) {
    val isSuccess: Boolean
        get() = errorMessage == null && (ipv4Addresses.isNotEmpty() || ipv6Addresses.isNotEmpty())
}

data class DualStackPublicIpResult(
    val ipv4: String? = null,
    val ipv6: String? = null,
    val ipv4Status: String = "Checking...",
    val ipv6Status: String = "Checking...",
    val checkedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
data class ConnectionEvent(
    val id: String = UUID.randomUUID().toString(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val transportLabel: String,
    val statusTitle: String,
    val detail: String,
    val isOnline: Boolean,
    val isValidated: Boolean,
    val isMetered: Boolean
)

data class NetworkReportConsent(
    val includePublicIp: Boolean = false,
    val includeLocalAddresses: Boolean = false,
    val includeWifiIdentifiers: Boolean = false,
    val includeMobileOperator: Boolean = false
)

object NetworkDiagnosticsSessionStore {
    private val _latestDashboard = MutableStateFlow<NetworkDashboardSnapshot?>(null)
    val latestDashboard: StateFlow<NetworkDashboardSnapshot?> = _latestDashboard.asStateFlow()

    private val _latestPublicIpDetails = MutableStateFlow<IpLookupDetails?>(null)
    val latestPublicIpDetails: StateFlow<IpLookupDetails?> = _latestPublicIpDetails.asStateFlow()

    private val _latestDualStackIp = MutableStateFlow<DualStackPublicIpResult?>(null)
    val latestDualStackIp: StateFlow<DualStackPublicIpResult?> = _latestDualStackIp.asStateFlow()

    private val _latestWifiSnapshot = MutableStateFlow<WifiAnalyzerSnapshot?>(null)
    val latestWifiSnapshot: StateFlow<WifiAnalyzerSnapshot?> = _latestWifiSnapshot.asStateFlow()

    private val _latestPingResult = MutableStateFlow<PingTestResult?>(null)
    val latestPingResult: StateFlow<PingTestResult?> = _latestPingResult.asStateFlow()

    private val _latestDnsResult = MutableStateFlow<DnsLookupResult?>(null)
    val latestDnsResult: StateFlow<DnsLookupResult?> = _latestDnsResult.asStateFlow()

    fun updateDashboard(snapshot: NetworkDashboardSnapshot) {
        _latestDashboard.value = snapshot
    }

    fun updatePublicIp(details: IpLookupDetails) {
        _latestPublicIpDetails.value = details
    }

    fun updateDualStackIp(dualStack: DualStackPublicIpResult) {
        _latestDualStackIp.value = dualStack
    }

    fun updateWifiSnapshot(snapshot: WifiAnalyzerSnapshot) {
        _latestWifiSnapshot.value = snapshot
    }

    fun updatePingResult(result: PingTestResult) {
        _latestPingResult.value = result
    }

    fun updateDnsResult(result: DnsLookupResult) {
        _latestDnsResult.value = result
    }

    internal fun clearForTest() {
        _latestDashboard.value = null
        _latestPublicIpDetails.value = null
        _latestDualStackIp.value = null
        _latestWifiSnapshot.value = null
        _latestPingResult.value = null
        _latestDnsResult.value = null
    }
}
