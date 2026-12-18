package com.example.aerokit.data

import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object NetworkReportBuilder {

    private const val REDACTED_PUBLIC_IP = "[Excluded by privacy toggle]"
    private const val REDACTED_LOCAL_ADDR = "[Excluded by privacy toggle]"
    private const val REDACTED_WIFI_ID = "[Excluded by privacy toggle]"
    private const val REDACTED_CARRIER = "[Excluded by privacy toggle]"

    private fun formatIsoTimestamp(millis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(millis))
    }

    fun buildPlainTextReport(
        dashboard: NetworkDashboardSnapshot?,
        publicIp: IpLookupDetails?,
        dualStackIp: DualStackPublicIpResult?,
        wifi: WifiAnalyzerSnapshot?,
        latestSpeedTest: SpeedTestRecord?,
        latestPing: PingTestResult?,
        latestDns: DnsLookupResult?,
        monitorEvents: List<ConnectionEvent>,
        consent: NetworkReportConsent,
        deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
        androidVersion: String = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT} (API ${Build.VERSION.SDK_INT})",
        generatedAtMillis: Long = System.currentTimeMillis()
    ): String = buildString {
        appendLine("AEROKIT NETWORK DIAGNOSTIC REPORT")
        appendLine("Generated (UTC): ${formatIsoTimestamp(generatedAtMillis)}")
        appendLine("Device: $deviceModel | OS: $androidVersion")
        appendLine()

        appendLine("=== 1. NETWORK DASHBOARD ===")
        if (dashboard == null) {
            appendLine("Status: Not yet sampled")
        } else {
            appendLine("Transport: ${dashboard.transportLabel}")
            appendLine("Status: ${dashboard.connectionStatus}")
            appendLine("Metered: ${if (dashboard.isMetered) "Yes" else "No"} | VPN: ${if (dashboard.hasVpn) "Active" else "None"}")
            dashboard.downstreamBandwidthMbps?.let { appendLine("Est. Link Downstream: $it Mbps") }
            dashboard.upstreamBandwidthMbps?.let { appendLine("Est. Link Upstream: $it Mbps") }
            dashboard.activeInterfaceName?.let { appendLine("Active Interface: $it") }
            if (consent.includeLocalAddresses) {
                appendLine("Local IPv4: ${dashboard.localIpv4}")
                dashboard.localIpv6?.let { appendLine("Local IPv6: $it") }
                if (dashboard.dnsServers.isNotEmpty()) {
                    appendLine("DNS Servers: ${dashboard.dnsServers.joinToString(", ")}")
                }
            } else {
                appendLine("Local IP / DNS: $REDACTED_LOCAL_ADDR")
            }
            dashboard.mobileSummary?.let { mobile ->
                val op = if (consent.includeMobileOperator) {
                    mobile.operatorName ?: mobile.simOperatorName ?: "Unavailable"
                } else {
                    REDACTED_CARRIER
                }
                appendLine("Mobile Network: ${mobile.networkGeneration} | Operator: $op | Roaming: ${if (mobile.isRoaming) "Yes" else "No"}")
            }
        }
        appendLine()

        appendLine("=== 2. WI-FI ANALYZER ===")
        val connWifi = wifi?.connection ?: dashboard?.wifiSummary
        if (connWifi == null) {
            appendLine(wifi?.statusMessage ?: "Not connected to Wi-Fi or permission not granted.")
        } else {
            if (consent.includeWifiIdentifiers) {
                appendLine("SSID: ${connWifi.ssid ?: "Unavailable / OS Restricted"}")
                appendLine("BSSID: ${connWifi.bssid ?: "Unavailable / OS Restricted"}")
            } else {
                appendLine("SSID / BSSID: $REDACTED_WIFI_ID")
            }
            appendLine(
                "Signal: ${connWifi.rssiDbm?.let { "$it dBm (${connWifi.signalQuality})" } ?: "Unavailable"}"
            )
            appendLine(
                "Band & Channel: ${connWifi.bandLabel ?: "—"} | Ch ${connWifi.channel?.toString() ?: "—"} (${connWifi.frequencyMhz?.let { "$it MHz" } ?: "—"})"
            )
            appendLine("Link Speed: ${connWifi.linkSpeedMbps?.let { "$it Mbps" } ?: "Unavailable"}")
            if (wifi != null && wifi.nearbyNetworks.isNotEmpty()) {
                appendLine("Nearby Networks Detected: ${wifi.nearbyNetworks.size}")
            }
        }
        appendLine()

        appendLine("=== 3. PUBLIC IP ===")
        if (!consent.includePublicIp) {
            appendLine("Public IPv4 / IPv6: $REDACTED_PUBLIC_IP")
        } else if (publicIp == null && dualStackIp == null) {
            appendLine("Public IP not yet checked in this session.")
        } else {
            dualStackIp?.let { ds ->
                appendLine("Public IPv4: ${ds.ipv4 ?: ds.ipv4Status}")
                appendLine("Public IPv6: ${ds.ipv6 ?: ds.ipv6Status}")
            }
            publicIp?.let { ip ->
                appendLine("Primary Public IP: ${ip.ip} (${ip.ipVersion}) via ${ip.providerName}")
                val loc = ip.formattedLocation()
                if (loc != "Unavailable") appendLine("Location: $loc")
                ip.isp?.takeIf { it.isNotBlank() }?.let { appendLine("ISP: $it") }
                ip.asn?.takeIf { it.isNotBlank() }?.let { appendLine("ASN: $it") }
            }
        }
        appendLine()

        appendLine("=== 4. SPEED TEST (LATEST) ===")
        if (latestSpeedTest == null) {
            appendLine("No recorded speed test runs yet.")
        } else {
            appendLine("Download: ${SpeedTestHistoryRepository.formatSpeed(latestSpeedTest.downloadMbps)} Mbps")
            appendLine("Upload: ${SpeedTestHistoryRepository.formatSpeed(latestSpeedTest.uploadMbps)} Mbps")
            appendLine("Ping: ${SpeedTestHistoryRepository.formatLatency(latestSpeedTest.pingMs)} ms | Jitter: ${SpeedTestHistoryRepository.formatLatency(latestSpeedTest.jitterMs)} ms")
            appendLine("Server: ${latestSpeedTest.serverName} | Network: ${latestSpeedTest.networkType}")
            appendLine("Tested At (UTC): ${formatIsoTimestamp(latestSpeedTest.timestampMillis)}")
        }
        appendLine()

        appendLine("=== 5. PING TEST (LATEST) ===")
        if (latestPing == null) {
            appendLine("No ping test executed in this session.")
        } else {
            appendLine("Target: ${latestPing.host} (${latestPing.resolvedIp ?: "Unresolved"})")
            appendLine("Method: ${latestPing.methodSummary}")
            appendLine(
                String.format(
                    Locale.US,
                    "Packets: %d sent, %d received (%.1f%% loss)",
                    latestPing.transmitted,
                    latestPing.received,
                    latestPing.packetLossPercent
                )
            )
            if (latestPing.avgMs != null) {
                appendLine(
                    String.format(
                        Locale.US,
                        "RTT min/avg/max: %.1f / %.1f / %.1f ms",
                        latestPing.minMs ?: 0.0,
                        latestPing.avgMs,
                        latestPing.maxMs ?: 0.0
                    )
                )
            }
            latestPing.errorMessage?.let { appendLine("Note: $it") }
        }
        appendLine()

        appendLine("=== 6. DNS LOOKUP (LATEST) ===")
        if (latestDns == null) {
            appendLine("No DNS lookup executed in this session.")
        } else {
            appendLine("Domain: ${latestDns.domain} (${latestDns.durationMs} ms)")
            if (latestDns.errorMessage != null) {
                appendLine("Error: ${latestDns.errorMessage}")
            } else {
                appendLine("A (IPv4): ${if (latestDns.ipv4Addresses.isEmpty()) "None" else latestDns.ipv4Addresses.joinToString(", ")}")
                appendLine("AAAA (IPv6): ${if (latestDns.ipv6Addresses.isEmpty()) "None" else latestDns.ipv6Addresses.joinToString(", ")}")
            }
        }
        appendLine()

        appendLine("=== 7. CONNECTION MONITOR (RECENT EVENTS) ===")
        if (monitorEvents.isEmpty()) {
            appendLine("No recorded connectivity transitions yet.")
        } else {
            monitorEvents.take(10).forEach { ev ->
                appendLine("- [${formatIsoTimestamp(ev.timestampMillis)}] ${ev.statusTitle}: ${ev.detail}")
            }
        }
    }.trimEnd()

    fun buildJsonReport(
        dashboard: NetworkDashboardSnapshot?,
        publicIp: IpLookupDetails?,
        dualStackIp: DualStackPublicIpResult?,
        wifi: WifiAnalyzerSnapshot?,
        latestSpeedTest: SpeedTestRecord?,
        latestPing: PingTestResult?,
        latestDns: DnsLookupResult?,
        monitorEvents: List<ConnectionEvent>,
        consent: NetworkReportConsent,
        deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
        androidVersion: String = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT} (API ${Build.VERSION.SDK_INT})",
        generatedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject().apply {
            put("tool", "AeroKit Network & Connectivity Center")
            put("generatedAtUtc", formatIsoTimestamp(generatedAtMillis))
            put("deviceModel", deviceModel)
            put("androidVersion", androidVersion)
            put(
                "privacyConsent",
                JSONObject().apply {
                    put("includePublicIp", consent.includePublicIp)
                    put("includeLocalAddresses", consent.includeLocalAddresses)
                    put("includeWifiIdentifiers", consent.includeWifiIdentifiers)
                    put("includeMobileOperator", consent.includeMobileOperator)
                }
            )

            put(
                "dashboard",
                dashboard?.let { d ->
                    JSONObject().apply {
                        put("transport", d.transportLabel)
                        put("status", d.connectionStatus)
                        put("connected", d.isConnected)
                        put("validated", d.isInternetValidated)
                        put("metered", d.isMetered)
                        put("vpnActive", d.hasVpn)
                        d.downstreamBandwidthMbps?.let { put("downstreamMbps", it) }
                        d.upstreamBandwidthMbps?.let { put("upstreamMbps", it) }
                        d.activeInterfaceName?.let { put("activeInterface", it) }
                        if (consent.includeLocalAddresses) {
                            put("localIpv4", d.localIpv4)
                            d.localIpv6?.let { put("localIpv6", it) }
                            put("dnsServers", JSONArray(d.dnsServers))
                        }
                        d.mobileSummary?.let { m ->
                            put(
                                "mobile",
                                JSONObject().apply {
                                    put("generation", m.networkGeneration)
                                    put("roaming", m.isRoaming)
                                    if (consent.includeMobileOperator) {
                                        (m.operatorName ?: m.simOperatorName)?.let { put("operator", it) }
                                    }
                                }
                            )
                        }
                    }
                } ?: JSONObject.NULL
            )

            val connWifi = wifi?.connection ?: dashboard?.wifiSummary
            put(
                "wifi",
                connWifi?.let { w ->
                    JSONObject().apply {
                        if (consent.includeWifiIdentifiers) {
                            put("ssid", w.ssid ?: JSONObject.NULL)
                            put("bssid", w.bssid ?: JSONObject.NULL)
                        }
                        w.rssiDbm?.let { put("rssiDbm", it) }
                        put("signalQuality", w.signalQuality)
                        w.frequencyMhz?.let { put("frequencyMhz", it) }
                        w.channel?.let { put("channel", it) }
                        w.bandLabel?.let { put("band", it) }
                        w.linkSpeedMbps?.let { put("linkSpeedMbps", it) }
                        put("nearbyCount", wifi?.nearbyNetworks?.size ?: 0)
                    }
                } ?: JSONObject.NULL
            )

            put(
                "publicIp",
                if (!consent.includePublicIp) {
                    REDACTED_PUBLIC_IP
                } else {
                    JSONObject().apply {
                        dualStackIp?.ipv4?.let { put("ipv4", it) }
                        dualStackIp?.ipv6?.let { put("ipv6", it) }
                        publicIp?.let { p ->
                            put("primaryIp", p.ip)
                            put("ipVersion", p.ipVersion)
                            put("provider", p.providerName)
                            put("location", p.formattedLocation())
                            p.isp?.let { put("isp", it) }
                            p.asn?.let { put("asn", it) }
                        }
                    }
                }
            )

            put(
                "latestSpeedTest",
                latestSpeedTest?.let { s ->
                    JSONObject().apply {
                        put("downloadMbps", s.downloadMbps)
                        put("uploadMbps", s.uploadMbps)
                        put("pingMs", s.pingMs)
                        put("jitterMs", s.jitterMs)
                        put("server", s.serverName)
                        put("networkType", s.networkType)
                        put("timestampUtc", formatIsoTimestamp(s.timestampMillis))
                    }
                } ?: JSONObject.NULL
            )

            put(
                "latestPing",
                latestPing?.let { p ->
                    JSONObject().apply {
                        put("host", p.host)
                        put("resolvedIp", p.resolvedIp ?: JSONObject.NULL)
                        put("method", p.methodSummary)
                        put("transmitted", p.transmitted)
                        put("received", p.received)
                        put("packetLossPercent", p.packetLossPercent)
                        p.minMs?.let { put("minMs", it) }
                        p.avgMs?.let { put("avgMs", it) }
                        p.maxMs?.let { put("maxMs", it) }
                    }
                } ?: JSONObject.NULL
            )

            put(
                "latestDns",
                latestDns?.let { dns ->
                    JSONObject().apply {
                        put("domain", dns.domain)
                        put("durationMs", dns.durationMs)
                        put("ipv4", JSONArray(dns.ipv4Addresses))
                        put("ipv6", JSONArray(dns.ipv6Addresses))
                        dns.errorMessage?.let { put("error", it) }
                    }
                } ?: JSONObject.NULL
            )

            put(
                "recentConnectionEvents",
                JSONArray().apply {
                    monitorEvents.take(10).forEach { ev ->
                        put(
                            JSONObject().apply {
                                put("timestampUtc", formatIsoTimestamp(ev.timestampMillis))
                                put("transport", ev.transportLabel)
                                put("statusTitle", ev.statusTitle)
                                put("detail", ev.detail)
                                put("online", ev.isOnline)
                            }
                        )
                    }
                }
            )
        }
        return root.toString(2)
    }
}
