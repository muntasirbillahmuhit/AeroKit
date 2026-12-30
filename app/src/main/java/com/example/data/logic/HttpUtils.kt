package com.example.data.logic

import kotlinx.coroutines.CancellationException
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class HttpResponse(
    val code: Int,
    val body: String,
)

/**
 * Shared HTTP helper with guaranteed connection cleanup, bounded response reads,
 * scheme restriction (http/https only), and proper coroutine cancellation propagation.
 */
internal object HttpUtils {
    private const val MAX_BODY_BYTES = 2 * 1024 * 1024 // 2 MB safety cap for JSON API responses

    fun getText(
        urlStr: String,
        connectTimeoutMs: Int = 6000,
        readTimeoutMs: Int = 6000,
        headers: Map<String, String> = emptyMap(),
        useCaches: Boolean = true,
    ): HttpResponse {
        val url = parseSafeHttpUrl(urlStr)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            requestMethod = "GET"
            this.useCaches = useCaches
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { readBoundedUtf8(it, MAX_BODY_BYTES) }.orEmpty()
            HttpResponse(code = code, body = body)
        } finally {
            conn.disconnect()
        }
    }

    fun headStatusCode(
        urlStr: String,
        connectTimeoutMs: Int = 5000,
        readTimeoutMs: Int = 5000,
    ): Int {
        val url = parseSafeHttpUrl(urlStr)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            requestMethod = "HEAD"
            useCaches = false
        }
        return try {
            conn.responseCode
        } finally {
            conn.disconnect()
        }
    }

    fun parseSafeHttpUrl(rawUrl: String): URL {
        val url = URL(rawUrl)
        val protocol = url.protocol.lowercase()
        require(protocol == "http" || protocol == "https") {
            "Unsupported URL scheme: $protocol. Only http and https are allowed."
        }
        return url
    }

    fun isCancellation(t: Throwable): Boolean = t is CancellationException

    private fun readBoundedUtf8(input: java.io.InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            total += n
            if (total > maxBytes) {
                throw IOException("Response exceeds maximum allowed size ($maxBytes bytes)")
            }
            out.write(buf, 0, n)
        }
        return out.toString(Charsets.UTF_8.name())
    }
}
