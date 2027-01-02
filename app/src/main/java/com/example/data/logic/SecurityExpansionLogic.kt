package com.example.data.logic

import java.math.BigInteger
import java.net.URI
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

/**
 * Pure-Kotlin QR payload safety analyzer. Never opens links automatically.
 */
object QrSafetyLogic {

    enum class RiskLevel(val label: String) {
        SAFE("LOW RISK"),
        CAUTION("CAUTION"),
        HIGH("HIGH RISK"),
    }

    data class SafetyReport(
        val rawPayload: String,
        val payloadType: String,
        val scheme: String?,
        val host: String?,
        val riskLevel: RiskLevel,
        val findings: List<String>,
        val canOpenExternally: Boolean,
    )

    private val DANGEROUS_SCHEMES = setOf("javascript", "data", "file", "content", "intent", "vbscript", "apk")
    private val SHORTENER_HOSTS = setOf("bit.ly", "tinyurl.com", "t.co", "goo.gl", "ow.ly", "is.gd", "rb.gy", "cutt.ly", "shorturl.at", "tiny.cc")
    private val SUSPICIOUS_TLDS = setOf(".zip", ".mov", ".tk", ".ml", ".ga", ".cf", ".gq", ".xyz", ".top", ".click")
    private val IPV4_HOST_REGEX = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
    private val URI_SCHEME_REGEX = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):")

    fun analyzePayload(raw: String): SafetyReport {
        val trimmed = raw.trim()
        val findings = mutableListOf<String>()
        var risk = RiskLevel.SAFE

        fun escalate(level: RiskLevel, reason: String) {
            findings.add(reason)
            if (level.ordinal > risk.ordinal) risk = level
        }

        if (trimmed.isEmpty()) {
            return SafetyReport(trimmed, "Empty", null, null, RiskLevel.CAUTION, listOf("Empty QR payload."), false)
        }

        val schemeMatch = URI_SCHEME_REGEX.find(trimmed)
        val scheme = schemeMatch?.groupValues?.getOrNull(1)?.lowercase()

        if (scheme == "wifi") {
            if (trimmed.contains("T:nopass", ignoreCase = true)) {
                escalate(RiskLevel.CAUTION, "Open (unencrypted) Wi-Fi network.")
            } else {
                findings.add("Wi-Fi configuration payload. Verify the network name before connecting.")
            }
            return SafetyReport(trimmed, "Wi-Fi Config", scheme, null, risk, findings, false)
        }

        if (scheme in DANGEROUS_SCHEMES) {
            escalate(RiskLevel.HIGH, "Dangerous scheme '$scheme:' can execute code or invoke internal intents.")
            return SafetyReport(trimmed, "Potentially Dangerous URI", scheme, null, risk, findings, false)
        }

        if (scheme == "http" || scheme == "https") {
            val uri = runCatching { URI(trimmed) }.getOrNull()
            val host = uri?.host?.lowercase()
            if (scheme == "http") {
                escalate(RiskLevel.CAUTION, "Uses unencrypted HTTP instead of HTTPS.")
            }
            if (uri?.userInfo != null) {
                escalate(RiskLevel.HIGH, "Contains '@' userinfo in URL — common phishing disguise.")
            }
            if (host == null) {
                escalate(RiskLevel.HIGH, "Malformed URL or unreadable host.")
            } else {
                if (host.startsWith("xn--") || host.contains(".xn--")) {
                    escalate(RiskLevel.HIGH, "Internationalized Punycode domain (possible lookalike homograph attack).")
                }
                if (IPV4_HOST_REGEX.matches(host)) {
                    escalate(RiskLevel.CAUTION, "Links directly to a raw IP address instead of a domain name.")
                }
                if (host in SHORTENER_HOSTS) {
                    escalate(RiskLevel.CAUTION, "Uses URL shortener '$host' which hides the real destination.")
                }
                if (SUSPICIOUS_TLDS.any { host.endsWith(it) }) {
                    escalate(RiskLevel.CAUTION, "Uses a TLD frequently associated with spam or phishing.")
                }
                if (uri.port > 0 && uri.port !in setOf(80, 443)) {
                    escalate(RiskLevel.CAUTION, "Uses unusual port :${uri.port}.")
                }
                if (host.split('.').size >= 5) {
                    escalate(RiskLevel.CAUTION, "Excessive subdomains may disguise the true root domain.")
                }
            }
            val lower = trimmed.lowercase()
            if (lower.endsWith(".apk") || lower.contains(".apk?")) {
                escalate(RiskLevel.HIGH, "Appears to link directly to an APK download.")
            }
            if (findings.isEmpty()) {
                findings.add("No obvious phishing indicators found. Still verify the domain carefully.")
            }
            return SafetyReport(trimmed, "Web Link", scheme, host, risk, findings, true)
        }

        if (scheme == "tel" || scheme == "mailto" || scheme == "smsto" || scheme == "sms") {
            findings.add("Action URI ($scheme:). Verify the recipient/number before taking action.")
            return SafetyReport(trimmed, "Action URI", scheme, null, RiskLevel.CAUTION, findings, true)
        }

        findings.add("Plain text or unknown data format. No automatic action will be taken.")
        return SafetyReport(trimmed, "Text / Data", scheme, null, RiskLevel.SAFE, findings, false)
    }
}

/**
 * RFC 6238 TOTP generator supporting SHA-1, SHA-256, and SHA-512 locally.
 * Never logs or transmits secret keys.
 */
object TotpLogic {

    enum class HashAlgorithm(val label: String, val jcaName: String) {
        SHA1("SHA-1", "HmacSHA1"),
        SHA256("SHA-256", "HmacSHA256"),
        SHA512("SHA-512", "HmacSHA512"),
    }

    data class TotpConfig(
        val label: String,
        val issuer: String,
        val secretBase32: String,
        val algorithm: HashAlgorithm = HashAlgorithm.SHA1,
        val digits: Int = 6,
        val periodSeconds: Int = 30,
    )

    data class TotpCodeResult(
        val code: String,
        val remainingSeconds: Int,
        val periodSeconds: Int,
    )

    fun decodeBase32(input: String): Result<ByteArray> {
        val clean = input.trim().uppercase().replace(" ", "").replace("-", "").trimEnd('=')
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Enter a Base32 secret key."))
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        var buffer = 0
        var bitsLeft = 0
        val out = ArrayList<Byte>(clean.length * 5 / 8)
        for (ch in clean) {
            val valIdx = alphabet.indexOf(ch)
            if (valIdx < 0) return Result.failure(IllegalArgumentException("Invalid Base32 character '$ch'. Use A–Z and 2–7."))
            buffer = (buffer shl 5) or valIdx
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                out.add(((buffer shr bitsLeft) and 0xFF).toByte())
            }
        }
        return Result.success(out.toByteArray())
    }

    fun generateCode(
        config: TotpConfig,
        epochSeconds: Long,
    ): Result<TotpCodeResult> {
        val keyBytes = decodeBase32(config.secretBase32).getOrElse { return Result.failure(it) }
        if (keyBytes.isEmpty()) return Result.failure(IllegalArgumentException("Secret key decoded to empty bytes."))
        val period = config.periodSeconds.coerceIn(10, 120)
        val digits = config.digits.coerceIn(6, 8)
        val counter = epochSeconds / period.toLong()
        val remaining = (period - (epochSeconds % period).toInt()).let { if (it == 0) period else it }

        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance(config.algorithm.jcaName)
        mac.init(SecretKeySpec(keyBytes, config.algorithm.jcaName))
        val hmac = mac.doFinal(counterBytes)

        val offset = hmac.last().toInt() and 0x0F
        val binary = ((hmac[offset].toInt() and 0x7F) shl 24) or
            ((hmac[offset + 1].toInt() and 0xFF) shl 16) or
            ((hmac[offset + 2].toInt() and 0xFF) shl 8) or
            (hmac[offset + 3].toInt() and 0xFF)

        val modulo = 10.0.pow(digits).toInt()
        val code = (binary % modulo).toString().padStart(digits, '0')
        return Result.success(TotpCodeResult(code = code, remainingSeconds = remaining, periodSeconds = period))
    }

    fun parseOtpAuthUri(rawUri: String): Result<TotpConfig> {
        val trimmed = rawUri.trim()
        if (!trimmed.startsWith("otpauth://totp/", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Only otpauth://totp/... URIs are supported."))
        }
        return runCatching {
            val uri = URI(trimmed)
            val rawLabel = uri.path?.removePrefix("/")?.let { URLDecoder.decode(it, "UTF-8") }.orEmpty()
            val params = mutableMapOf<String, String>()
            uri.rawQuery?.split('&')?.forEach { pair ->
                val eq = pair.indexOf('=')
                if (eq > 0) {
                    val k = URLDecoder.decode(pair.substring(0, eq), "UTF-8").lowercase()
                    val v = URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
                    params[k] = v
                }
            }
            val secret = params["secret"]?.trim().orEmpty()
            require(secret.isNotEmpty()) { "URI is missing the secret parameter." }
            decodeBase32(secret).getOrThrow()

            val algo = when (params["algorithm"]?.uppercase()) {
                "SHA256" -> HashAlgorithm.SHA256
                "SHA512" -> HashAlgorithm.SHA512
                else -> HashAlgorithm.SHA1
            }
            val digits = params["digits"]?.toIntOrNull()?.takeIf { it in 6..8 } ?: 6
            val period = params["period"]?.toIntOrNull()?.takeIf { it in 10..120 } ?: 30
            val issuer = params["issuer"].orEmpty().ifBlank {
                if (rawLabel.contains(':')) rawLabel.substringBefore(':').trim() else "Account"
            }
            val account = if (rawLabel.contains(':')) rawLabel.substringAfter(':').trim() else rawLabel.ifBlank { issuer }

            TotpConfig(
                label = account,
                issuer = issuer,
                secretBase32 = secret.uppercase(),
                algorithm = algo,
                digits = digits,
                periodSeconds = period,
            )
        }
    }
}

/**
 * Cryptographically secure random number generator using java.security.SecureRandom + BigInteger.
 * Handles arbitrary large integer ranges without overflow or modulo bias.
 */
object SecureRngLogic {
    private val secureRandom = SecureRandom()

    fun randomIntegerInRange(minInclusive: BigInteger, maxInclusive: BigInteger): Result<BigInteger> {
        if (minInclusive > maxInclusive) {
            return Result.failure(IllegalArgumentException("Minimum must be less than or equal to maximum."))
        }
        val span = maxInclusive.subtract(minInclusive).add(BigInteger.ONE)
        if (span == BigInteger.ONE) return Result.success(minInclusive)

        val bitLength = span.bitLength()
        while (true) {
            val candidate = BigInteger(bitLength, secureRandom)
            if (candidate < span) {
                return Result.success(minInclusive.add(candidate))
            }
        }
    }

    fun randomHexBytes(byteCount: Int, uppercase: Boolean = false): Result<String> {
        if (byteCount !in 1..512) {
            return Result.failure(IllegalArgumentException("Byte length must be between 1 and 512."))
        }
        val bytes = ByteArray(byteCount)
        secureRandom.nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        return Result.success(if (uppercase) hex.uppercase() else hex)
    }
}

/**
 * Local Wi-Fi QR payload builder using the standard WIFI: URI specification.
 */
object WifiQrLogic {

    enum class SecurityType(val label: String, val code: String) {
        WPA("WPA / WPA2 / WPA3", "WPA"),
        WEP("WEP", "WEP"),
        NONE("Open (No Password)", "nopass"),
    }

    fun escapeWifiField(value: String): String = value
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace(":", "\\:")

    fun buildPayload(
        ssid: String,
        password: String,
        security: SecurityType,
        hidden: Boolean,
    ): Result<String> {
        val cleanSsid = ssid.trim()
        if (cleanSsid.isEmpty()) return Result.failure(IllegalArgumentException("Enter the Wi-Fi network name (SSID)."))
        if (security != SecurityType.NONE && password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a password or choose Open (No Password)."))
        }
        val escapedSsid = escapeWifiField(cleanSsid)
        val escapedPass = if (security == SecurityType.NONE) "" else escapeWifiField(password)
        val hiddenFlag = if (hidden) "H:true;" else ""
        return Result.success("WIFI:T:${security.code};S:$escapedSsid;P:$escapedPass;$hiddenFlag;")
    }
}

/**
 * Text SHA-256 fingerprint generator and comparator.
 */
object TextIntegrityLogic {

    data class IntegrityReport(
        val hashA: String,
        val hashB: String,
        val isMatch: Boolean,
        val charsA: Int,
        val charsB: Int,
    ) {
        fun toReportText(): String = buildString {
            appendLine("AeroKit Text Integrity Report")
            appendLine("Status: ${if (isMatch) "MATCH" else "MISMATCH"}")
            appendLine("Text A ($charsA chars) SHA-256: $hashA")
            appendLine("Text B ($charsB chars) SHA-256: $hashB")
        }.trim()
    }

    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }

    fun compareTexts(textA: String, textB: String): IntegrityReport {
        val hashA = sha256Hex(textA)
        val hashB = sha256Hex(textB)
        return IntegrityReport(
            hashA = hashA,
            hashB = hashB,
            isMatch = hashA == hashB,
            charsA = textA.length,
            charsB = textB.length,
        )
    }
}
