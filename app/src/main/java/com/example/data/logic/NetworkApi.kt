package com.example.data.logic

import com.example.data.DnsLookupSnapshot
import com.example.data.DnsRecord
import com.example.data.IpLookupDetails
import com.example.data.PingResult
import com.example.data.PingSample
import com.example.data.SpeedTestRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import kotlin.math.abs

object NetworkApi {
    private fun dnsTypeName(type: Int): String = when (type) {
        1 -> "A"
        2 -> "NS"
        5 -> "CNAME"
        15 -> "MX"
        16 -> "TXT"
        28 -> "AAAA"
        else -> "TYPE $type"
    }

    suspend fun runPing(rawHost: String, count: Int = 5): PingResult = withContext(Dispatchers.IO) {
        val trimmed = rawHost.trim()
        val normalized = if (Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)) trimmed else "https://$trimmed"
        val samples = mutableListOf<PingSample>()
        for (i in 1..count) {
            val start = System.nanoTime()
            var ok = false
            var ms: Double? = null
            try {
                val sep = if (normalized.contains('?')) '&' else '?'
                val url = URL("${normalized}${sep}_aero_ping=${System.currentTimeMillis()}_$i")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    requestMethod = "HEAD"
                    useCaches = false
                }
                conn.responseCode
                conn.disconnect()
                ms = (System.nanoTime() - start) / 1_000_000.0
                ok = true
            } catch (_: Exception) {
                ok = false
            }
            samples.add(PingSample(i, ms, ok))
        }
        val good = samples.mapNotNull { it.ms }
        val avg = if (good.isNotEmpty()) good.average() else null
        val min = good.minOrNull()
        val max = good.maxOrNull()
        val jitter = if (good.size > 1) {
            good.zipWithNext { a, b -> abs(b - a) }.average()
        } else null
        val loss = ((count - good.size).toDouble() / count.toDouble()) * 100.0
        PingResult(normalized, avg, min, max, jitter, loss, samples, System.currentTimeMillis())
    }

    suspend fun lookupDns(domain: String, recordType: String): Result<DnsLookupSnapshot> = withContext(Dispatchers.IO) {
        val clean = domain.trim().removePrefix("https://").removePrefix("http://").substringBefore('/')
        val encDomain = URLEncoder.encode(clean, "UTF-8")
        val providers = listOf(
            "Cloudflare DoH" to "https://cloudflare-dns.com/dns-query?name=$encDomain&type=$recordType",
            "Google DoH" to "https://dns.google/resolve?name=$encDomain&type=$recordType",
        )
        var lastError: Exception? = null
        for ((name, urlStr) in providers) {
            try {
                val start = System.nanoTime()
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("Accept", "application/dns-json")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val latency = (System.nanoTime() - start) / 1_000_000L
                val obj = JSONObject(body)
                val arr = obj.optJSONArray("Answer")
                val records = mutableListOf<DnsRecord>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val r = arr.getJSONObject(i)
                        val t = r.optInt("type", 0)
                        records.add(
                            DnsRecord(
                                name = r.optString("name"),
                                type = t,
                                typeName = dnsTypeName(t),
                                ttl = r.optInt("TTL", 0),
                                data = r.optString("data"),
                            ),
                        )
                    }
                }
                return@withContext Result.success(
                    DnsLookupSnapshot(clean, recordType, records, latency, name, System.currentTimeMillis()),
                )
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("DNS lookup failed"))
    }

    suspend fun lookupIp(queryIp: String = ""): Result<IpLookupDetails> = withContext(Dispatchers.IO) {
        val clean = queryIp.trim()
        try {
            val urlStr = "https://ipwho.is/${if (clean.isNotEmpty()) URLEncoder.encode(clean, "UTF-8") else ""}"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val obj = JSONObject(body)
            if (obj.optBoolean("success", true) && obj.has("ip")) {
                val connObj = obj.optJSONObject("connection")
                val tzObj = obj.optJSONObject("timezone")
                val curObj = obj.optJSONObject("currency")
                return@withContext Result.success(
                    IpLookupDetails(
                        ip = obj.optString("ip"),
                        ipVersion = obj.optString("type", if (obj.optString("ip").contains(':')) "IPv6" else "IPv4"),
                        city = obj.optString("city").takeIf { it.isNotBlank() },
                        region = obj.optString("region").takeIf { it.isNotBlank() },
                        country = obj.optString("country").takeIf { it.isNotBlank() },
                        countryCode = obj.optString("country_code").takeIf { it.isNotBlank() },
                        continent = obj.optString("continent").takeIf { it.isNotBlank() },
                        postal = obj.optString("postal").takeIf { it.isNotBlank() },
                        latitude = obj.optDouble("latitude").takeIf { it.isFinite() },
                        longitude = obj.optDouble("longitude").takeIf { it.isFinite() },
                        isp = connObj?.optString("isp")?.takeIf { it.isNotBlank() },
                        organization = connObj?.optString("org")?.takeIf { it.isNotBlank() },
                        asn = connObj?.opt("asn")?.toString()?.takeIf { it.isNotBlank() && it != "null" }?.let { "AS$it" },
                        domain = connObj?.optString("domain")?.takeIf { it.isNotBlank() },
                        timezoneId = tzObj?.optString("id")?.takeIf { it.isNotBlank() },
                        timezoneOffset = tzObj?.optString("utc")?.takeIf { it.isNotBlank() },
                        currencyCode = curObj?.optString("code")?.takeIf { it.isNotBlank() },
                        providerName = "ipwho.is",
                        fetchedAtMillis = System.currentTimeMillis(),
                    ),
                )
            }
        } catch (_: Exception) {
        }

        // Fallback: ipify
        try {
            val conn = (URL("https://api64.ipify.org?format=json").openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val ip = JSONObject(body).optString("ip")
            if (ip.isNotBlank()) {
                return@withContext Result.success(
                    IpLookupDetails(
                        ip = ip,
                        ipVersion = if (ip.contains(':')) "IPv6" else "IPv4",
                        providerName = "api64.ipify.org",
                        fetchedAtMillis = System.currentTimeMillis(),
                    ),
                )
            }
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }
        Result.failure(IllegalStateException("Unable to look up IP info"))
    }

    suspend fun runSpeedTest(onProgress: (stage: String, currentMbps: Double) -> Unit): Result<SpeedTestRecord> =
        withContext(Dispatchers.IO) {
            try {
                // 1. Ping & jitter
                onProgress("Measuring latency…", 0.0)
                val pings = mutableListOf<Double>()
                for (i in 0..2) {
                    val t0 = System.nanoTime()
                    val conn = (URL("https://speed.cloudflare.com/__down?bytes=0&t=${System.currentTimeMillis()}_$i").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 6000
                        readTimeout = 6000
                        useCaches = false
                    }
                    conn.inputStream.use { it.readBytes() }
                    conn.disconnect()
                    pings.add((System.nanoTime() - t0) / 1_000_000.0)
                }
                val pingMs = pings.average()
                val jitterMs = if (pings.size > 1) pings.zipWithNext { a, b -> abs(b - a) }.average() else 0.0

                // 2. Download (6 MB)
                onProgress("Testing download…", 0.0)
                val dlBytesTarget = 6_000_000
                val dlStart = System.nanoTime()
                var lastEmit = dlStart
                var totalRead = 0L
                val dlConn = (URL("https://speed.cloudflare.com/__down?bytes=$dlBytesTarget&t=${System.currentTimeMillis()}").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 15000
                    useCaches = false
                }
                val buf = ByteArray(16 * 1024)
                dlConn.inputStream.use { stream ->
                    while (true) {
                        val n = stream.read(buf)
                        if (n <= 0) break
                        totalRead += n
                        val now = System.nanoTime()
                        val sec = (now - dlStart) / 1_000_000_000.0
                        if (sec > 0.15 && now - lastEmit >= 100_000_000L) {
                            lastEmit = now
                            onProgress("Testing download…", (totalRead * 8.0) / (sec * 1_000_000.0))
                        }
                    }
                }
                dlConn.disconnect()
                val dlSec = ((System.nanoTime() - dlStart) / 1_000_000_000.0).coerceAtLeast(0.01)
                val dlMbps = (totalRead * 8.0) / (dlSec * 1_000_000.0)

                // 3. Upload (2 MB)
                onProgress("Testing upload…", dlMbps)
                val payload = ByteArray(2_000_000)
                val ulStart = System.nanoTime()
                lastEmit = ulStart
                val ulConn = (URL("https://speed.cloudflare.com/__up?t=${System.currentTimeMillis()}").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 15000
                    requestMethod = "POST"
                    doOutput = true
                    useCaches = false
                    setFixedLengthStreamingMode(payload.size)
                }
                ulConn.outputStream.use { out ->
                    var offset = 0
                    val chunk = 32 * 1024
                    while (offset < payload.size) {
                        val end = minOf(offset + chunk, payload.size)
                        out.write(payload, offset, end - offset)
                        offset = end
                        val now = System.nanoTime()
                        val sec = (now - ulStart) / 1_000_000_000.0
                        if (sec > 0.15 && now - lastEmit >= 100_000_000L) {
                            lastEmit = now
                            onProgress("Testing upload…", (offset * 8.0) / (sec * 1_000_000.0))
                        }
                    }
                }
                ulConn.responseCode
                ulConn.disconnect()
                val ulSec = ((System.nanoTime() - ulStart) / 1_000_000_000.0).coerceAtLeast(0.01)
                val ulMbps = (payload.size * 8.0) / (ulSec * 1_000_000.0)

                Result.success(
                    SpeedTestRecord(
                        id = UUID.randomUUID().toString(),
                        timestampMillis = System.currentTimeMillis(),
                        downloadMbps = dlMbps,
                        uploadMbps = ulMbps,
                        pingMs = pingMs,
                        jitterMs = jitterMs,
                        serverName = "Cloudflare Edge",
                    ),
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
