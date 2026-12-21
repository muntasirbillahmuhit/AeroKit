package com.example.aerokit.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface
import kotlin.math.roundToInt

object NetworkDiagnosticsRepository {

    @SuppressLint("InlinedApi")
    fun requiredWifiPermissions(sdkInt: Int = Build.VERSION.SDK_INT): Array<String> {
        return if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.NEARBY_WIFI_DEVICES,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
    }

    fun hasFineLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("InlinedApi")
    fun hasNearbyWifiPermission(context: Context, sdkInt: Int = Build.VERSION.SDK_INT): Boolean {
        return if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            hasFineLocationPermission(context)
        }
    }

    fun hasWifiAnalysisPermission(context: Context, sdkInt: Int = Build.VERSION.SDK_INT): Boolean {
        val fine = hasFineLocationPermission(context)
        return if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
            fine || hasNearbyWifiPermission(context, sdkInt)
        } else {
            fine
        }
    }

    fun isLocationServicesEnabled(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lm.isLocationEnabled
            } else {
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }
        } catch (_: Exception) {
            false
        }
    }

    fun frequencyToWifiChannel(frequencyMhz: Int): Int? {
        return when {
            frequencyMhz == 2484 -> 14
            frequencyMhz in 2412..2472 -> ((frequencyMhz - 2412) / 5) + 1
            frequencyMhz in 5170..5885 -> (frequencyMhz - 5000) / 5
            frequencyMhz in 5955..7115 -> (frequencyMhz - 5950) / 5
            else -> null
        }
    }

    fun frequencyToBandLabel(frequencyMhz: Int): String {
        return when {
            frequencyMhz in 2400..2500 -> "2.4 GHz"
            frequencyMhz in 5000..5900 -> "5 GHz"
            frequencyMhz in 5925..7125 -> "6 GHz"
            else -> "${frequencyMhz} MHz"
        }
    }

    fun rssiToQualityLabel(rssiDbm: Int): String {
        return when {
            rssiDbm >= -50 -> "Excellent"
            rssiDbm >= -60 -> "Very Good"
            rssiDbm >= -67 -> "Good"
            rssiDbm >= -75 -> "Fair"
            rssiDbm >= -85 -> "Weak"
            else -> "Very Weak"
        }
    }

    fun rssiToNormalizedLevel(rssiDbm: Int): Float {
        return ((rssiDbm + 100f) / 60f).coerceIn(0.05f, 1f)
    }

    @Suppress("DEPRECATION")
    fun formatNetworkGenerationLabel(networkType: Int): String {
        return when (networkType) {
            TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
            TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
            TelephonyManager.NETWORK_TYPE_HSPAP,
            TelephonyManager.NETWORK_TYPE_HSPA,
            TelephonyManager.NETWORK_TYPE_HSDPA,
            TelephonyManager.NETWORK_TYPE_HSUPA,
            TelephonyManager.NETWORK_TYPE_UMTS,
            TelephonyManager.NETWORK_TYPE_EVDO_0,
            TelephonyManager.NETWORK_TYPE_EVDO_A,
            TelephonyManager.NETWORK_TYPE_EVDO_B,
            TelephonyManager.NETWORK_TYPE_EHRPD -> "3G"
            TelephonyManager.NETWORK_TYPE_GPRS,
            TelephonyManager.NETWORK_TYPE_EDGE,
            TelephonyManager.NETWORK_TYPE_CDMA,
            TelephonyManager.NETWORK_TYPE_1xRTT,
            TelephonyManager.NETWORK_TYPE_IDEN -> "2G"
            TelephonyManager.NETWORK_TYPE_IWLAN -> "Wi-Fi Calling"
            else -> "Cellular"
        }
    }

    fun sanitizeWifiSsid(rawSsid: String?): String? {
        val cleaned = rawSsid?.trim()?.removeSurrounding("\"") ?: return null
        if (cleaned.isEmpty() || cleaned.equals("<unknown ssid>", ignoreCase = true)) {
            return null
        }
        return cleaned
    }

    fun sanitizeWifiBssid(rawBssid: String?): String? {
        val cleaned = rawBssid?.trim() ?: return null
        if (cleaned.isEmpty() || cleaned == "02:00:00:00:00:00" || cleaned == "00:00:00:00:00:00") {
            return null
        }
        return cleaned
    }

    /**
     * Deduplicates scan results that share the same (BSSID, frequencyMhz) pair,
     * keeping the strongest RSSI entry and ordering strongest-first.
     */
    fun deduplicateNearbyNetworks(items: List<WifiScanAp>): List<WifiScanAp> {
        val bestByKey = LinkedHashMap<String, WifiScanAp>(items.size)
        for (item in items) {
            val key = "${item.bssid.lowercase()}_${item.frequencyMhz}"
            val existing = bestByKey[key]
            if (existing == null || item.rssiDbm > existing.rssiDbm) {
                bestByKey[key] = item
            }
        }
        return bestByKey.values.sortedByDescending { it.rssiDbm }
    }

    fun readNetworkInterfaces(): List<NetworkInterfaceSummary> {
        return try {
            val ifaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            ifaces.mapNotNull { nif ->
                val addrs = nif.inetAddresses.toList()
                val ipv4 = addrs.filterIsInstance<Inet4Address>()
                    .filter { !it.isLoopbackAddress }
                    .mapNotNull { it.hostAddress }
                    .distinct()
                val ipv6 = addrs.filterIsInstance<Inet6Address>()
                    .filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
                    .mapNotNull { it.hostAddress?.substringBefore('%') }
                    .distinct()
                val isUp = runCatching { nif.isUp }.getOrDefault(false)
                val isLoopback = runCatching { nif.isLoopback }.getOrDefault(false)
                if (isLoopback && ipv4.isEmpty() && ipv6.isEmpty()) return@mapNotNull null
                if (!isUp && ipv4.isEmpty() && ipv6.isEmpty()) return@mapNotNull null
                val mtu = runCatching { nif.mtu.takeIf { it > 0 } }.getOrNull()
                NetworkInterfaceSummary(
                    name = nif.name.orEmpty(),
                    displayName = nif.displayName?.takeIf { it.isNotBlank() } ?: nif.name.orEmpty(),
                    isUp = isUp,
                    mtu = mtu,
                    ipv4Addresses = ipv4,
                    ipv6Addresses = ipv6
                )
            }.sortedByDescending { it.isUp && (it.ipv4Addresses.isNotEmpty() || it.ipv6Addresses.isNotEmpty()) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun readDashboardSnapshot(context: Context): NetworkDashboardSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val active: Network? = cm?.activeNetwork
        val caps: NetworkCapabilities? = active?.let { cm.getNetworkCapabilities(it) }
        val linkProps: LinkProperties? = active?.let { cm.getLinkProperties(it) }

        val transportType = resolveTransportType(caps)
        val hasVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val isConnected = active != null && caps != null && (hasInternet || transportType != NetworkTransportType.OFFLINE)
        val isValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val isMetered = cm?.isActiveNetworkMetered == true

        val status = when {
            !isConnected -> "Offline"
            isValidated -> "Connected · Internet Validated"
            else -> "Connected · Captive / Unvalidated"
        }

        val downMbps = caps?.linkDownstreamBandwidthKbps?.takeIf { it > 0 }?.let { (it / 1000.0).roundToInt().coerceAtLeast(1) }
        val upMbps = caps?.linkUpstreamBandwidthKbps?.takeIf { it > 0 }?.let { (it / 1000.0).roundToInt().coerceAtLeast(1) }

        val interfaces = readNetworkInterfaces()
        val linkAddrs = linkProps?.linkAddresses?.mapNotNull { it.address } ?: emptyList()

        val linkIpv4 = linkAddrs.filterIsInstance<Inet4Address>()
            .filter { !it.isLoopbackAddress }
            .mapNotNull { it.hostAddress }
            .distinct()
        val ifaceIpv4 = interfaces.flatMap { it.ipv4Addresses }.distinct()
        val localIpv4 = (if (linkIpv4.isNotEmpty()) linkIpv4 else ifaceIpv4)
            .joinToString(", ")
            .ifBlank { "Unavailable" }

        val linkIpv6 = linkAddrs.filterIsInstance<Inet6Address>()
            .filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
            .mapNotNull { it.hostAddress?.substringBefore('%') }
            .distinct()
            .firstOrNull()
        val localIpv6 = linkIpv6 ?: interfaces.flatMap { it.ipv6Addresses }.firstOrNull()

        val dnsServers = linkProps?.dnsServers
            ?.mapNotNull { it.hostAddress?.substringBefore('%') }
            ?.distinct()
            .orEmpty()

        val wifiSummary = if (transportType == NetworkTransportType.WIFI) {
            readConnectedWifiSummary(context, caps)
        } else {
            null
        }

        val mobileSummary = if (transportType == NetworkTransportType.CELLULAR) {
            readMobileSummary(context, isMetered)
        } else {
            null
        }

        val snapshot = NetworkDashboardSnapshot(
            transportType = transportType,
            transportLabel = if (hasVpn && transportType != NetworkTransportType.VPN) {
                "${transportType.label} + VPN"
            } else {
                transportType.label
            },
            connectionStatus = status,
            isConnected = isConnected,
            isInternetValidated = isValidated,
            isMetered = isMetered,
            hasVpn = hasVpn,
            downstreamBandwidthMbps = downMbps,
            upstreamBandwidthMbps = upMbps,
            activeInterfaceName = linkProps?.interfaceName,
            localIpv4 = localIpv4,
            localIpv6 = localIpv6,
            dnsServers = dnsServers,
            domain = linkProps?.domains?.takeIf { it.isNotBlank() },
            interfaces = interfaces,
            wifiSummary = wifiSummary,
            mobileSummary = mobileSummary,
            updatedAtMillis = System.currentTimeMillis()
        )
        NetworkDiagnosticsSessionStore.updateDashboard(snapshot)
        return snapshot
    }

    internal fun resolveTransportType(caps: NetworkCapabilities?): NetworkTransportType {
        return when {
            caps == null -> NetworkTransportType.OFFLINE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransportType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkTransportType.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransportType.CELLULAR
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> NetworkTransportType.VPN
            else -> NetworkTransportType.OTHER
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    internal fun readConnectedWifiSummary(
        context: Context,
        caps: NetworkCapabilities?
    ): WifiConnectionSummary? {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return null

        val transportWifiInfo: WifiInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            caps?.transportInfo as? WifiInfo
        } else {
            null
        }

        val wifiInfo = transportWifiInfo ?: runCatching { wm.connectionInfo }.getOrNull()
        val hasFine = hasFineLocationPermission(context)

        val rawRssi = wifiInfo?.rssi?.takeIf { it in -127..-1 }
            ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                caps?.signalStrength?.takeIf { it in -127..-1 }
            } else {
                null
            }

        val ssid = sanitizeWifiSsid(wifiInfo?.ssid)
        val bssid = sanitizeWifiBssid(wifiInfo?.bssid)
        val freq = wifiInfo?.frequency?.takeIf { it > 0 }
        val channel = freq?.let(::frequencyToWifiChannel)
        val band = freq?.let(::frequencyToBandLabel)
        val linkSpeed = wifiInfo?.linkSpeed?.takeIf { it > 0 }
        val rxSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wifiInfo?.rxLinkSpeedMbps?.takeIf { it > 0 }
        } else {
            null
        }
        val txSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wifiInfo?.txLinkSpeedMbps?.takeIf { it > 0 }
        } else {
            null
        }

        if (rawRssi == null && ssid == null && freq == null && linkSpeed == null) {
            return null
        }

        return WifiConnectionSummary(
            ssid = ssid,
            bssid = bssid,
            rssiDbm = rawRssi,
            linkSpeedMbps = linkSpeed,
            rxLinkSpeedMbps = rxSpeed,
            txLinkSpeedMbps = txSpeed,
            frequencyMhz = freq,
            channel = channel,
            bandLabel = band,
            signalQuality = rawRssi?.let(::rssiToQualityLabel) ?: "Unknown",
            isIdentifierRestricted = ssid == null && !hasFine
        )
    }

    @SuppressLint("MissingPermission")
    internal fun readMobileSummary(context: Context, isMetered: Boolean): MobileNetworkSummary {
        val tm = context.applicationContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val operator = tm?.networkOperatorName?.takeIf { it.isNotBlank() }
        val simOperator = tm?.simOperatorName?.takeIf { it.isNotBlank() }
        val isRoaming = runCatching { tm?.isNetworkRoaming == true }.getOrDefault(false)

        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        val generation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !hasPhoneState) {
            "Cellular (Generation OS-restricted)"
        } else {
            val rawType = runCatching {
                @Suppress("DEPRECATION")
                tm?.dataNetworkType ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
            }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
            if (rawType == TelephonyManager.NETWORK_TYPE_UNKNOWN) {
                "Cellular"
            } else {
                formatNetworkGenerationLabel(rawType)
            }
        }

        val note = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !hasPhoneState) {
            "Android 11+ restricts exact cellular generation (LTE/5G) without Phone State permission."
        } else {
            null
        }

        return MobileNetworkSummary(
            operatorName = operator,
            simOperatorName = simOperator,
            networkGeneration = generation,
            isRoaming = isRoaming,
            isMetered = isMetered,
            capabilityNote = note
        )
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun readWifiAnalyzerSnapshot(
        context: Context,
        lastScanAttemptedAtMillis: Long? = null
    ): WifiAnalyzerSnapshot {
        val hasWifiFeature = runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI)
        }.getOrDefault(true)
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

        if (!hasWifiFeature || wm == null) {
            val unavailable = WifiAnalyzerSnapshot(
                hardwareAvailable = false,
                wifiEnabled = false,
                hasPermission = false,
                hasFineLocationPermission = false,
                locationServicesEnabled = isLocationServicesEnabled(context),
                connection = null,
                nearbyNetworks = emptyList(),
                statusMessage = "Wi-Fi hardware is unavailable on this device.",
                lastScanAttemptedAtMillis = lastScanAttemptedAtMillis
            )
            NetworkDiagnosticsSessionStore.updateWifiSnapshot(unavailable)
            return unavailable
        }

        val wifiEnabled = runCatching { wm.isWifiEnabled }.getOrDefault(false)
        val hasPerm = hasWifiAnalysisPermission(context)
        val hasFine = hasFineLocationPermission(context)
        val locationEnabled = isLocationServicesEnabled(context)

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeCaps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val connection = if (wifiEnabled) {
            readConnectedWifiSummary(context, activeCaps)
        } else {
            null
        }

        val nearby = if (wifiEnabled && hasPerm) {
            runCatching {
                wm.scanResults.orEmpty()
                    .mapNotNull { sr ->
                        val bssid = sanitizeWifiBssid(sr.BSSID) ?: return@mapNotNull null
                        val ssid = sanitizeWifiSsid(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                sr.wifiSsid?.toString()
                            } else {
                                sr.SSID
                            }
                        ) ?: "<Hidden Network>"
                        val freq = sr.frequency
                        val rssi = sr.level
                        WifiScanAp(
                            ssid = ssid,
                            bssid = bssid,
                            rssiDbm = rssi,
                            frequencyMhz = freq,
                            channel = frequencyToWifiChannel(freq),
                            bandLabel = frequencyToBandLabel(freq),
                            capabilities = sr.capabilities.orEmpty().ifBlank { "OPEN" },
                            qualityLabel = rssiToQualityLabel(rssi),
                            normalizedLevel = rssiToNormalizedLevel(rssi)
                        )
                    }
                    .let(::deduplicateNearbyNetworks)
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val message = when {
            !wifiEnabled -> "Wi-Fi radio is turned off. Enable Wi-Fi to inspect channel and signal telemetry."
            !hasPerm -> "Grant Wi-Fi / Location permission to read SSID, BSSID, and nearby access points."
            !locationEnabled ->
                "Turn on system Location services so Android can return Wi-Fi SSID and scan results."
            nearby.isEmpty() ->
                "No nearby Wi-Fi scan results cached yet. Tap Scan Nearby (Android throttles scans to 4 per 2 min)."
            else -> "Showing ${nearby.size} nearby access points detected by Android."
        }

        val snapshot = WifiAnalyzerSnapshot(
            hardwareAvailable = true,
            wifiEnabled = wifiEnabled,
            hasPermission = hasPerm,
            hasFineLocationPermission = hasFine,
            locationServicesEnabled = locationEnabled,
            connection = connection,
            nearbyNetworks = nearby,
            statusMessage = message,
            lastScanAttemptedAtMillis = lastScanAttemptedAtMillis
        )
        NetworkDiagnosticsSessionStore.updateWifiSnapshot(snapshot)
        return snapshot
    }

    @Suppress("DEPRECATION")
    fun triggerWifiScan(context: Context): Boolean {
        if (!hasWifiAnalysisPermission(context)) return false
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            ?: return false
        if (!runCatching { wm.isWifiEnabled }.getOrDefault(false)) return false
        return runCatching { wm.startScan() }.getOrDefault(false)
    }

    fun observeConnectivity(context: Context): Flow<NetworkDashboardSnapshot> = callbackFlow {
        val appContext = context.applicationContext
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        trySend(readDashboardSnapshot(appContext))

        if (cm == null) {
            awaitClose { }
            return@callbackFlow
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(readDashboardSnapshot(appContext))
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(readDashboardSnapshot(appContext))
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                trySend(readDashboardSnapshot(appContext))
            }

            override fun onLost(network: Network) {
                trySend(readDashboardSnapshot(appContext))
            }
        }

        val registered = runCatching {
            cm.registerDefaultNetworkCallback(callback)
        }.isSuccess

        awaitClose {
            if (registered) {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }
}
