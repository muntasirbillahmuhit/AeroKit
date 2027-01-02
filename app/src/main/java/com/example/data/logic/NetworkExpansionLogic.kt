package com.example.data.logic

import java.net.URI

/**
 * Pure-Kotlin IPv4 CIDR subnet calculator.
 */
object SubnetCalculatorLogic {

    data class SubnetResult(
        val inputIp: String,
        val prefixLength: Int,
        val networkAddress: String,
        val broadcastAddress: String,
        val subnetMask: String,
        val wildcardMask: String,
        val firstUsableHost: String,
        val lastUsableHost: String,
        val totalAddresses: Long,
        val usableHosts: Long,
        val ipClass: String,
        val isPrivate: Boolean,
        val isLoopback: Boolean,
        val note: String? = null,
    )

    fun calculate(cidrOrIp: String, fallbackPrefix: Int? = null): Result<SubnetResult> {
        val raw = cidrOrIp.trim()
        if (raw.isEmpty()) return Result.failure(IllegalArgumentException("Enter an IPv4 CIDR (e.g. 192.168.1.0/24)."))

        val parts = raw.split('/')
        if (parts.size > 2) return Result.failure(IllegalArgumentException("Invalid CIDR format."))

        val ipStr = parts[0].trim()
        val prefix = when {
            parts.size == 2 -> parts[1].trim().toIntOrNull()
                ?: return Result.failure(IllegalArgumentException("Prefix length must be a number between 0 and 32."))
            fallbackPrefix != null -> fallbackPrefix
            else -> 24
        }
        if (prefix !in 0..32) {
            return Result.failure(IllegalArgumentException("CIDR prefix must be between /0 and /32."))
        }

        val ipLong = parseIpv4ToLong(ipStr)
            ?: return Result.failure(IllegalArgumentException("Enter a valid IPv4 address (four octets 0–255)."))

        val maskLong = if (prefix == 0) 0L else (0xFFFFFFFFL shl (32 - prefix)) and 0xFFFFFFFFL
        val wildcardLong = maskLong.inv() and 0xFFFFFFFFL
        val networkLong = ipLong and maskLong
        val broadcastLong = networkLong or wildcardLong
        val total = 1L shl (32 - prefix)

        val (firstUsable, lastUsable, usable, note) = when (prefix) {
            32 -> Quad(
                formatLongToIpv4(networkLong),
                formatLongToIpv4(networkLong),
                1L,
                "/32 represents a single host route.",
            )
            31 -> Quad(
                formatLongToIpv4(networkLong),
                formatLongToIpv4(broadcastLong),
                2L,
                "RFC 3021 point-to-point link: both addresses are usable.",
            )
            else -> Quad(
                formatLongToIpv4(networkLong + 1L),
                formatLongToIpv4(broadcastLong - 1L),
                (total - 2L).coerceAtLeast(0L),
                null,
            )
        }

        val firstOctet = ((networkLong ushr 24) and 0xFFL).toInt()
        val secondOctet = ((networkLong ushr 16) and 0xFFL).toInt()
        val ipClass = when {
            firstOctet in 1..126 -> "Class A"
            firstOctet == 127 -> "Loopback"
            firstOctet in 128..191 -> "Class B"
            firstOctet in 192..223 -> "Class C"
            firstOctet in 224..239 -> "Class D (Multicast)"
            else -> "Class E (Reserved)"
        }
        val isPrivate = firstOctet == 10 ||
            (firstOctet == 172 && secondOctet in 16..31) ||
            (firstOctet == 192 && secondOctet == 168)
        val isLoopback = firstOctet == 127

        return Result.success(
            SubnetResult(
                inputIp = formatLongToIpv4(ipLong),
                prefixLength = prefix,
                networkAddress = formatLongToIpv4(networkLong),
                broadcastAddress = formatLongToIpv4(broadcastLong),
                subnetMask = formatLongToIpv4(maskLong),
                wildcardMask = formatLongToIpv4(wildcardLong),
                firstUsableHost = firstUsable,
                lastUsableHost = lastUsable,
                totalAddresses = total,
                usableHosts = usable,
                ipClass = ipClass,
                isPrivate = isPrivate,
                isLoopback = isLoopback,
                note = note,
            ),
        )
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    fun parseIpv4ToLong(ip: String): Long? {
        val octets = ip.split('.')
        if (octets.size != 4) return null
        var value = 0L
        for (o in octets) {
            if (o.isEmpty() || o.length > 3 || !o.all { it in '0'..'9' }) return null
            val n = o.toIntOrNull() ?: return null
            if (n !in 0..255) return null
            value = (value shl 8) or n.toLong()
        }
        return value
    }

    fun formatLongToIpv4(ip: Long): String {
        val a = (ip ushr 24) and 0xFFL
        val b = (ip ushr 16) and 0xFFL
        val c = (ip ushr 8) and 0xFFL
        val d = ip and 0xFFL
        return "$a.$b.$c.$d"
    }
}

/**
 * Offline MAC address validator and curated IEEE OUI vendor lookup.
 * Note: Android 10+ randomizes Wi-Fi MAC addresses and hides hardware MACs from apps.
 */
object MacOuiLookupLogic {

    data class MacLookupResult(
        val normalizedMac: String,
        val ouiPrefix: String,
        val vendor: String?,
        val isLocallyAdministered: Boolean,
        val isMulticast: Boolean,
        val note: String,
    )

    private val MAC_CLEAN_REGEX = Regex("[^0-9A-Fa-f]")

    fun lookup(rawInput: String): Result<MacLookupResult> {
        val hex = rawInput.replace(MAC_CLEAN_REGEX, "").uppercase()
        if (hex.length != 12) {
            return Result.failure(
                IllegalArgumentException("Enter a valid 48-bit MAC address (12 hex digits, e.g. 00:1A:2B:3C:4D:5E)."),
            )
        }
        val normalized = hex.chunked(2).joinToString(":")
        val oui = hex.substring(0, 6)
        val firstByte = hex.substring(0, 2).toInt(16)
        val isMulticast = (firstByte and 0x01) != 0
        val isLocal = (firstByte and 0x02) != 0
        val vendor = OUI_TABLE[oui]

        val note = when {
            normalized == "FF:FF:FF:FF:FF:FF" -> "Broadcast MAC address."
            isMulticast -> "Multicast group address (lowest bit of first octet is 1)."
            isLocal && vendor == null -> "Locally administered / randomized MAC address (common on modern Android, iOS, and Windows devices)."
            vendor != null -> "Matched offline IEEE OUI prefix ($oui)."
            else -> "Valid MAC format, but prefix $oui is not in AeroKit's compact offline OUI dataset."
        }

        return Result.success(
            MacLookupResult(
                normalizedMac = normalized,
                ouiPrefix = oui.chunked(2).joinToString(":"),
                vendor = vendor,
                isLocallyAdministered = isLocal,
                isMulticast = isMulticast,
                note = note,
            ),
        )
    }

    // Compact built-in offline dataset of widely encountered hardware vendors
    private val OUI_TABLE: Map<String, String> = mapOf(
        "00000C" to "Cisco Systems",
        "000393" to "Apple, Inc.",
        "000569" to "VMware, Inc.",
        "000C29" to "VMware, Inc.",
        "000F66" to "Cisco-Linksys",
        "001122" to "CIMSYS Inc.",
        "001422" to "Dell Inc.",
        "00155D" to "Microsoft Corporation (Hyper-V)",
        "001788" to "Philips Lighting (Hue)",
        "001A11" to "Google, Inc.",
        "001A2B" to "Ayecom Technology Co., Ltd.",
        "001B63" to "Apple, Inc.",
        "001CB3" to "Apple, Inc.",
        "0021E9" to "Apple, Inc.",
        "0023DF" to "Apple, Inc.",
        "00248C" to "ASUSTek Computer Inc.",
        "002590" to "Super Micro Computer, Inc.",
        "0026BB" to "Apple, Inc.",
        "005056" to "VMware, Inc.",
        "0418D6" to "Ubiquiti Inc.",
        "080027" to "Oracle VirtualBox",
        "0C4D12" to "Samsung Electronics",
        "10C37B" to "ASUSTek Computer Inc.",
        "14CC20" to "TP-Link Corporation",
        "18E829" to "Ubiquiti Inc.",
        "1C1B0D" to "Giga-Byte Technology",
        "24A074" to "Apple, Inc.",
        "28CFDA" to "Apple, Inc.",
        "2C5491" to "Microsoft Corporation",
        "34AB95" to "Espressif Inc.",
        "3C5AB4" to "Google, Inc.",
        "40B034" to "Hewlett Packard",
        "44D9E7" to "Ubiquiti Inc.",
        "48BF6B" to "Apple, Inc.",
        "50C7BF" to "TP-Link Corporation",
        "54EF44" to "Lumi United / Aqara",
        "58D56E" to "D-Link International",
        "60A44C" to "ASUSTek Computer Inc.",
        "641666" to "Nest Labs / Google",
        "68FF7B" to "TP-Link Corporation",
        "70886B" to "Intel Corporate",
        "74DA38" to "Edimax Technology",
        "788A20" to "Ubiquiti Inc.",
        "7C6193" to "HTC Corporation",
        "80E650" to "Apple, Inc.",
        "843835" to "Apple, Inc.",
        "8C8590" to "Apple, Inc.",
        "909F33" to "D-Link International",
        "98DED0" to "TP-Link Corporation",
        "A45E60" to "Apple, Inc.",
        "A85B78" to "Apple, Inc.",
        "AC84C6" to "TP-Link Corporation",
        "B0BE76" to "TP-Link Corporation",
        "B42E99" to "Giga-Byte Technology",
        "B827EB" to "Raspberry Pi Foundation",
        "BC5FF4" to "ASRock Incorporation",
        "C05627" to "Belkin International",
        "C44F33" to "Espressif Inc.",
        "C83A35" to "Tenda Technology",
        "CC2D21" to "Tenda Technology",
        "D05099" to "ASRock Incorporation",
        "D46E0E" to "TP-Link Corporation",
        "D8EB97" to "TRENDnet, Inc.",
        "DCA632" to "Raspberry Pi Trading",
        "E03F49" to "ASUSTek Computer Inc.",
        "E45F01" to "Raspberry Pi Trading",
        "E8DE27" to "TP-Link Corporation",
        "EC086B" to "TP-Link Corporation",
        "F01898" to "Apple, Inc.",
        "F4F5D8" to "Google, Inc.",
        "F8E43B" to "ASIX Electronics",
        "FCAA14" to "Giga-Byte Technology",
    )
}

/**
 * Pure-Kotlin helper for HTTP Header Inspector & TLS Checker URL normalization and security header review.
 */
object HttpHeaderSecurityLogic {

    data class SecurityHeaderCheck(
        val headerName: String,
        val present: Boolean,
        val value: String?,
        val purpose: String,
    )

    private val TRACKED_SECURITY_HEADERS = listOf(
        "strict-transport-security" to "Enforces HTTPS connections (HSTS).",
        "content-security-policy" to "Restricts script, style, and resource origins (CSP).",
        "x-frame-options" to "Mitigates clickjacking in iframes.",
        "x-content-type-options" to "Prevents MIME-type sniffing (nosniff).",
        "referrer-policy" to "Controls referrer header leakage.",
        "permissions-policy" to "Restricts powerful browser features.",
        "cross-origin-opener-policy" to "Isolates browsing context (COOP).",
    )

    fun normalizeHttpUrl(raw: String): Result<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Enter a URL or hostname."))
        val withScheme = if (trimmed.contains("://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return runCatching {
            val uri = URI(withScheme)
            val scheme = uri.scheme?.lowercase() ?: throw IllegalArgumentException("Missing URL scheme.")
            require(scheme == "http" || scheme == "https") { "Only http:// and https:// URLs are supported." }
            require(!uri.host.isNullOrBlank()) { "Enter a valid hostname." }
            uri.toString()
        }
    }

    fun normalizeHostname(raw: String): Result<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Enter a hostname (e.g. example.com)."))
        val candidate = if (trimmed.contains("://")) trimmed else "https://$trimmed"
        return runCatching {
            val uri = URI(candidate)
            val host = uri.host?.trim()?.lowercase()
            require(!host.isNullOrBlank()) { "Enter a valid hostname without spaces." }
            host
        }
    }

    fun evaluateSecurityHeaders(headers: Map<String, List<String>>): List<SecurityHeaderCheck> {
        val lowerMap = headers.entries.associate { (k, v) -> k.lowercase() to v.joinToString(", ") }
        return TRACKED_SECURITY_HEADERS.map { (name, purpose) ->
            val found = lowerMap[name]
            SecurityHeaderCheck(
                headerName = name,
                present = !found.isNullOrBlank(),
                value = found?.takeIf { it.isNotBlank() },
                purpose = purpose,
            )
        }
    }
}
