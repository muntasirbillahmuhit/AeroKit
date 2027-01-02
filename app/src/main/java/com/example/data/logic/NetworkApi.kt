package com.example.data.logic

import com.example.data.DnsLookupSnapshot
import com.example.data.DnsRecord
import com.example.data.IpLookupDetails
import com.example.data.PingResult
import com.example.data.PingSample
import com.example.data.SpeedTestRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.util.UUID
import kotlin.math.abs

data class TranslationLanguage(
    val code: String,
    val name: String,
)

data class TranslationResult(
    val translatedText: String,
    val detectedSourceCode: String? = null,
    val providerName: String = "MyMemory",
)

object NetworkApi {
    val TRANSLATION_LANGUAGES: List<TranslationLanguage> = listOf(
        TranslationLanguage("auto", "Auto Detect"),
        TranslationLanguage("en", "English"),
        TranslationLanguage("bn", "Bengali"),
        TranslationLanguage("hi", "Hindi"),
        TranslationLanguage("es", "Spanish"),
        TranslationLanguage("fr", "French"),
        TranslationLanguage("de", "German"),
        TranslationLanguage("ar", "Arabic"),
        TranslationLanguage("pt", "Portuguese"),
        TranslationLanguage("ru", "Russian"),
        TranslationLanguage("ja", "Japanese"),
        TranslationLanguage("ko", "Korean"),
        TranslationLanguage("zh-CN", "Chinese (Simplified)"),
        TranslationLanguage("it", "Italian"),
        TranslationLanguage("tr", "Turkish"),
        TranslationLanguage("id", "Indonesian"),
        TranslationLanguage("ur", "Urdu"),
        TranslationLanguage("nl", "Dutch"),
    )

    val TARGET_TRANSLATION_LANGUAGES: List<TranslationLanguage> =
        TRANSLATION_LANGUAGES.filterNot { it.code == "auto" }

    private const val MAX_TRANSLATE_CHUNK_BYTES = 400
    private val HTTP_SCHEME_REGEX = Regex("^https?://", RegexOption.IGNORE_CASE)
    private val WHITESPACE_REGEX = Regex("\\s+")
    private const val SPEED_DL_BYTES = 6_000_000
    private const val SPEED_UL_BYTES = 2_000_000
    private const val UPLOAD_CHUNK_BYTES = 32 * 1024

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
        val normalized = if (HTTP_SCHEME_REGEX.containsMatchIn(trimmed)) trimmed else "https://$trimmed"
        // Validate URL scheme upfront before running probes.
        val validUrl = runCatching { HttpUtils.parseSafeHttpUrl(normalized) }.isSuccess
        val safeCount = count.coerceIn(1, 20)
        val samples = mutableListOf<PingSample>()
        for (i in 1..safeCount) {
            currentCoroutineContext().ensureActive()
            val start = System.nanoTime()
            var ok = false
            var ms: Double? = null
            if (validUrl) {
                try {
                    val sep = if (normalized.contains('?')) '&' else '?'
                    HttpUtils.headStatusCode("${normalized}${sep}_aero_ping=${System.currentTimeMillis()}_$i")
                    ms = (System.nanoTime() - start) / 1_000_000.0
                    ok = true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    ok = false
                }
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
        val loss = ((safeCount - good.size).toDouble() / safeCount.toDouble()) * 100.0
        PingResult(normalized, avg, min, max, jitter, loss, samples, System.currentTimeMillis())
    }

    suspend fun lookupDns(domain: String, recordType: String): Result<DnsLookupSnapshot> = withContext(Dispatchers.IO) {
        val clean = domain.trim().removePrefix("https://").removePrefix("http://").substringBefore('/')
        if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Enter a domain name."))
        val encDomain = URLEncoder.encode(clean, "UTF-8")
        val encType = URLEncoder.encode(recordType.trim(), "UTF-8")
        val providers = listOf(
            "Cloudflare DoH" to "https://cloudflare-dns.com/dns-query?name=$encDomain&type=$encType",
            "Google DoH" to "https://dns.google/resolve?name=$encDomain&type=$encType",
        )
        var lastError: Exception? = null
        for ((name, urlStr) in providers) {
            try {
                val start = System.nanoTime()
                val resp = HttpUtils.getText(
                    urlStr = urlStr,
                    connectTimeoutMs = 6000,
                    readTimeoutMs = 6000,
                    headers = mapOf("Accept" to "application/dns-json"),
                )
                if (resp.code !in 200..299) {
                    lastError = IllegalStateException("$name returned HTTP ${resp.code}")
                    continue
                }
                val latency = (System.nanoTime() - start) / 1_000_000L
                val obj = JSONObject(resp.body)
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("DNS lookup failed"))
    }

    suspend fun lookupIp(queryIp: String = ""): Result<IpLookupDetails> = withContext(Dispatchers.IO) {
        val clean = queryIp.trim()
        var lastError: Exception? = null
        try {
            val urlStr = "https://ipwho.is/${if (clean.isNotEmpty()) URLEncoder.encode(clean, "UTF-8") else ""}"
            val resp = HttpUtils.getText(urlStr, connectTimeoutMs = 7000, readTimeoutMs = 7000)
            if (resp.code in 200..299) {
                val obj = JSONObject(resp.body)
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
            } else {
                lastError = IllegalStateException("ipwho.is returned HTTP ${resp.code}")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastError = e
        }

        // Fallback: ipify (only valid for caller's own public IP)
        if (clean.isEmpty()) {
            try {
                val resp = HttpUtils.getText("https://api64.ipify.org?format=json", connectTimeoutMs = 6000, readTimeoutMs = 6000)
                if (resp.code in 200..299) {
                    val ip = JSONObject(resp.body).optString("ip")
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
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("Unable to look up IP info"))
    }

    suspend fun runSpeedTest(onProgress: (stage: String, currentMbps: Double) -> Unit): Result<SpeedTestRecord> =
        withContext(Dispatchers.IO) {
            try {
                // 1. Ping & jitter
                onProgress("Measuring latency…", 0.0)
                val pings = mutableListOf<Double>()
                for (i in 0..2) {
                    currentCoroutineContext().ensureActive()
                    val t0 = System.nanoTime()
                    HttpUtils.getText(
                        urlStr = "https://speed.cloudflare.com/__down?bytes=0&t=${System.currentTimeMillis()}_$i",
                        connectTimeoutMs = 6000,
                        readTimeoutMs = 6000,
                        useCaches = false,
                    )
                    pings.add((System.nanoTime() - t0) / 1_000_000.0)
                }
                val pingMs = pings.average()
                val jitterMs = if (pings.size > 1) pings.zipWithNext { a, b -> abs(b - a) }.average() else 0.0

                // 2. Download (6 MB)
                onProgress("Testing download…", 0.0)
                val dlStart = System.nanoTime()
                var lastEmit = dlStart
                var totalRead = 0L
                val dlUrl = HttpUtils.parseSafeHttpUrl("https://speed.cloudflare.com/__down?bytes=$SPEED_DL_BYTES&t=${System.currentTimeMillis()}")
                val dlConn = (dlUrl.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 15000
                    useCaches = false
                }
                try {
                    val buf = ByteArray(16 * 1024)
                    dlConn.inputStream.use { stream ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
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
                } finally {
                    dlConn.disconnect()
                }
                val dlSec = ((System.nanoTime() - dlStart) / 1_000_000_000.0).coerceAtLeast(0.01)
                val dlMbps = (totalRead * 8.0) / (dlSec * 1_000_000.0)

                // 3. Upload (2 MB streamed via reusable 32 KB chunk to avoid 2 MB heap allocation)
                onProgress("Testing upload…", dlMbps)
                val chunkBuf = ByteArray(UPLOAD_CHUNK_BYTES)
                val ulStart = System.nanoTime()
                lastEmit = ulStart
                val ulUrl = HttpUtils.parseSafeHttpUrl("https://speed.cloudflare.com/__up?t=${System.currentTimeMillis()}")
                val ulConn = (ulUrl.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 15000
                    requestMethod = "POST"
                    doOutput = true
                    useCaches = false
                    setFixedLengthStreamingMode(SPEED_UL_BYTES)
                }
                try {
                    ulConn.outputStream.use { out ->
                        var sent = 0
                        while (sent < SPEED_UL_BYTES) {
                            currentCoroutineContext().ensureActive()
                            val toWrite = minOf(chunkBuf.size, SPEED_UL_BYTES - sent)
                            out.write(chunkBuf, 0, toWrite)
                            sent += toWrite
                            val now = System.nanoTime()
                            val sec = (now - ulStart) / 1_000_000_000.0
                            if (sec > 0.15 && now - lastEmit >= 100_000_000L) {
                                lastEmit = now
                                onProgress("Testing upload…", (sent * 8.0) / (sec * 1_000_000.0))
                            }
                        }
                    }
                    ulConn.responseCode
                } finally {
                    ulConn.disconnect()
                }
                val ulSec = ((System.nanoTime() - ulStart) / 1_000_000_000.0).coerceAtLeast(0.01)
                val ulMbps = (SPEED_UL_BYTES * 8.0) / (ulSec * 1_000_000.0)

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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun sameBaseLanguage(a: String?, b: String?): Boolean {
        if (a.isNullOrBlank() || b.isNullOrBlank()) return false
        if (a.equals("auto", ignoreCase = true) || b.equals("auto", ignoreCase = true)) return false
        val baseA = a.trim().lowercase().substringBefore('-').substringBefore('_')
        val baseB = b.trim().lowercase().substringBefore('-').substringBefore('_')
        return baseA.isNotEmpty() && baseA == baseB
    }

    fun chunkTextForTranslation(text: String, maxUtf8Bytes: Int = MAX_TRANSLATE_CHUNK_BYTES): List<String> {
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (normalized.isEmpty()) return emptyList()
        if (normalized.toByteArray(Charsets.UTF_8).size <= maxUtf8Bytes) return listOf(normalized)

        val chunks = mutableListOf<String>()
        val lines = normalized.split('\n')
        val current = StringBuilder()

        fun flushCurrent() {
            if (current.isNotEmpty()) {
                chunks.add(current.toString())
                current.setLength(0)
            }
        }

        for (rawLine in lines) {
            if (rawLine.isBlank()) {
                flushCurrent()
                chunks.add("")
                continue
            }
            val line = rawLine.trimEnd()
            val lineBytes = line.toByteArray(Charsets.UTF_8).size
            if (lineBytes <= maxUtf8Bytes) {
                val candidate = if (current.isEmpty()) line else "${current}\n$line"
                if (candidate.toByteArray(Charsets.UTF_8).size <= maxUtf8Bytes) {
                    current.setLength(0)
                    current.append(candidate)
                } else {
                    flushCurrent()
                    current.append(line)
                }
                continue
            }

            // Single line exceeds budget: split by words while keeping everything under maxUtf8Bytes.
            flushCurrent()
            val words = line.trim().split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
            for (word in words) {
                val wordBytes = word.toByteArray(Charsets.UTF_8).size
                if (wordBytes > maxUtf8Bytes) {
                    flushCurrent()
                    val hardBuf = StringBuilder()
                    for (ch in word) {
                        val candidate = hardBuf.toString() + ch
                        if (candidate.toByteArray(Charsets.UTF_8).size > maxUtf8Bytes && hardBuf.isNotEmpty()) {
                            chunks.add(hardBuf.toString())
                            hardBuf.setLength(0)
                        }
                        hardBuf.append(ch)
                    }
                    if (hardBuf.isNotEmpty()) chunks.add(hardBuf.toString())
                    continue
                }
                val candidate = if (current.isEmpty()) word else "${current} $word"
                if (candidate.toByteArray(Charsets.UTF_8).size > maxUtf8Bytes) {
                    flushCurrent()
                    current.append(word)
                } else {
                    current.setLength(0)
                    current.append(candidate)
                }
            }
            flushCurrent()
        }
        flushCurrent()
        return chunks
    }

    internal fun parseGoogleTranslateResponse(body: String): Result<TranslationResult> = runCatching {
        val root = org.json.JSONArray(body)
        val segments = root.optJSONArray(0)
            ?: throw IllegalStateException("Empty translation response")
        val builder = StringBuilder()
        for (i in 0 until segments.length()) {
            val part = segments.optJSONArray(i)?.optString(0).orEmpty()
            builder.append(part)
        }
        val translated = builder.toString().trim()
        if (translated.isEmpty()) {
            throw IllegalStateException("Empty translation output")
        }
        val detected = root.optString(2)
            .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        TranslationResult(
            translatedText = translated,
            detectedSourceCode = detected,
            providerName = "Online",
        )
    }

    internal fun parseMyMemoryResponse(body: String): Result<TranslationResult> = runCatching {
        val root = JSONObject(body)
        val status = root.optInt("responseStatus", 200)
        val data = root.optJSONObject("responseData")
        val translated = data?.optString("translatedText")?.trim().orEmpty()
        if (status !in 200..299 || translated.isEmpty()) {
            val details = root.optString("responseDetails").ifBlank { "Translation service returned status $status" }
            throw IllegalStateException(details)
        }
        val detected = data?.optString("detectedLanguage")
            ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        TranslationResult(
            translatedText = translated,
            detectedSourceCode = detected,
            providerName = "MyMemory",
        )
    }

    fun languageNameForCode(code: String?): String? {
        if (code.isNullOrBlank()) return null
        val norm = code.lowercase()
        return TRANSLATION_LANGUAGES.firstOrNull {
            it.code.lowercase() == norm || it.code.substringBefore('-').lowercase() == norm.substringBefore('-')
        }?.name ?: code.uppercase()
    }

    suspend fun translateText(
        text: String,
        sourceCode: String,
        targetCode: String,
    ): Result<TranslationResult> = withContext(Dispatchers.IO) {
        val cleanText = text.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter text to translate."))
        }
        val src = if (sourceCode.isBlank()) "auto" else sourceCode
        val tgt = targetCode.ifBlank { "en" }
        if (sameBaseLanguage(src, tgt)) {
            return@withContext Result.success(
                TranslationResult(translatedText = cleanText, detectedSourceCode = tgt, providerName = ""),
            )
        }

        // Primary online endpoint: supports sl=auto natively and returns detected language.
        val primaryResult = runCatching {
            val encQ = URLEncoder.encode(cleanText, "UTF-8")
            val encSl = URLEncoder.encode(src, "UTF-8")
            val encTl = URLEncoder.encode(tgt, "UTF-8")
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=$encSl&tl=$encTl&dt=t&q=$encQ"
            val resp = HttpUtils.getText(urlStr = url, connectTimeoutMs = 7000, readTimeoutMs = 9000)
            if (resp.code !in 200..299) {
                throw IllegalStateException("HTTP ${resp.code}")
            }
            val parsed = parseGoogleTranslateResponse(resp.body).getOrThrow()
            if (sameBaseLanguage(parsed.detectedSourceCode, tgt)) {
                parsed.copy(translatedText = cleanText)
            } else {
                parsed
            }
        }
        primaryResult.onFailure { if (it is CancellationException) throw it }
        if (primaryResult.isSuccess) {
            return@withContext primaryResult
        }

        // Fallback: MyMemory only accepts explicit ISO source codes (never "autodetect").
        if (src == "auto") {
            return@withContext primaryResult
        }
        val chunks = chunkTextForTranslation(cleanText)
        val translatedParts = mutableListOf<String>()
        var detected: String? = null
        try {
            for (chunk in chunks) {
                currentCoroutineContext().ensureActive()
                if (chunk.isEmpty()) {
                    translatedParts.add("")
                    continue
                }
                val encQ = URLEncoder.encode(chunk, "UTF-8")
                val encPair = URLEncoder.encode("$src|$tgt", "UTF-8")
                val url = "https://api.mymemory.translated.net/get?q=$encQ&langpair=$encPair"
                val resp = HttpUtils.getText(urlStr = url, connectTimeoutMs = 7000, readTimeoutMs = 9000)
                if (resp.code == 403 && resp.body.contains("DISTINCT LANGUAGES", ignoreCase = true)) {
                    return@withContext Result.success(
                        TranslationResult(translatedText = cleanText, detectedSourceCode = src, providerName = ""),
                    )
                }
                if (resp.code !in 200..299) {
                    return@withContext Result.failure(
                        IllegalStateException("Translation service returned HTTP ${resp.code}"),
                    )
                }
                val parsed = parseMyMemoryResponse(resp.body).getOrElse { err ->
                    if (err.message?.contains("DISTINCT LANGUAGES", ignoreCase = true) == true) {
                        return@withContext Result.success(
                            TranslationResult(translatedText = cleanText, detectedSourceCode = src, providerName = ""),
                        )
                    }
                    return@withContext Result.failure(err)
                }
                if (sameBaseLanguage(parsed.detectedSourceCode, tgt)) {
                    translatedParts.add(chunk)
                } else {
                    if (detected == null && !parsed.detectedSourceCode.isNullOrBlank()) {
                        detected = parsed.detectedSourceCode
                    }
                    translatedParts.add(parsed.translatedText)
                }
            }
            Result.success(
                TranslationResult(
                    translatedText = translatedParts.joinToString("\n"),
                    detectedSourceCode = detected,
                    providerName = "",
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
