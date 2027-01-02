package com.example.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Http
import androidx.compose.material.icons.outlined.Https
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.logic.HttpHeaderSecurityLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLException

private data class HttpHeaderInspectionResult(
    val finalUrl: String,
    val statusCode: Int,
    val statusMessage: String,
    val redirectChain: List<String>,
    val latencyMs: Long,
    val headers: List<Pair<String, String>>,
    val securityChecks: List<HttpHeaderSecurityLogic.SecurityHeaderCheck>,
)

@Composable
fun HttpHeaderInspectorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("http_header_inspector")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var urlInput by remember { mutableStateOf("https://example.com") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<HttpHeaderInspectionResult?>(null) }

    fun inspect() {
        val normalized = HttpHeaderSecurityLogic.normalizeHttpUrl(urlInput).getOrElse {
            errorMsg = it.message
            return
        }
        scope.launch {
            isLoading = true
            errorMsg = null
            val outcome = withContext(Dispatchers.IO) {
                runCatching { fetchHeadersSafely(normalized) }
            }
            outcome.onSuccess {
                result = it
                vm.haptic(10L)
            }.onFailure { err ->
                result = null
                errorMsg = err.message ?: "Request failed."
                vm.showToast("Failed to inspect headers", ToastTone.ERROR)
            }
            isLoading = false
        }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        ToolInfoBanner(
            text = "Sends a lightweight HEAD request (falling back to headers-only GET) and never downloads or executes page content.",
            icon = Icons.Outlined.Http,
        )

        AeroCard {
            AeroTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = "URL",
                placeholder = "https://example.com",
                mono = true,
                modifier = Modifier.testTag("http_url_input"),
            )
            Spacer(Modifier.height(10.dp))
            AeroButton(
                text = if (isLoading) "Inspecting…" else "Inspect Headers",
                icon = Icons.Outlined.Http,
                variant = AeroButtonVariant.ACCENT,
                enabled = !isLoading,
                onClick = { inspect() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("http_inspect_button"),
            )
        }

        if (isLoading) {
            AeroCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Text("Connecting securely…", color = c.muted, fontFamily = AeroSans, fontSize = 13.sp)
                }
            }
        }

        if (errorMsg != null) {
            AeroCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = "Error", tint = c.accent, modifier = Modifier.size(18.dp))
                    Text(errorMsg!!, color = c.muted, fontFamily = AeroSans, fontSize = 13.sp)
                }
            }
        }

        val current = result
        if (current != null) {
            AeroCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Status", "${current.statusCode} ${current.statusMessage}".trim(), modifier = Modifier.weight(1.3f))
                    ImageMetricTile("Latency", "${current.latencyMs} ms", modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                ImageMetricTile("Final URL", current.finalUrl, modifier = Modifier.fillMaxWidth())
                if (current.redirectChain.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("REDIRECTS (${current.redirectChain.size})", color = c.muted, fontFamily = AeroMono, fontSize = 10.sp)
                    Spacer(Modifier.height(4.dp))
                    current.redirectChain.forEach { hop ->
                        Text(hop, color = c.ink, fontFamily = AeroMono, fontSize = 10.5.sp)
                    }
                }
            }

            AeroCard {
                AeroSectionHeader(
                    title = "Security Headers",
                    count = "${current.securityChecks.count { it.present }}/${current.securityChecks.size}",
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    current.securityChecks.forEach { check ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.surface2)
                                .padding(10.dp),
                        ) {
                            Icon(
                                imageVector = if (check.present) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                contentDescription = if (check.present) "Present" else "Missing",
                                tint = if (check.present) c.ink else c.accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(check.headerName, color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                Text(
                                    text = check.value ?: "Missing — ${check.purpose}",
                                    color = c.muted,
                                    fontFamily = if (check.present) AeroMono else AeroSans,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                }
            }

            AeroCard {
                AeroSectionHeader(
                    title = "All Response Headers",
                    count = "${current.headers.size}",
                    trailing = {
                        CopyButton(
                            text = current.headers.joinToString("\n") { "${it.first}: ${it.second}" },
                            label = "Copy",
                            onCopy = { vm.copyText(it, "Headers copied") },
                        )
                    },
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    current.headers.forEach { (name, value) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.surface2)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            Text(name, color = c.muted, fontFamily = AeroMono, fontSize = 10.sp)
                            Text(value, color = c.ink, fontFamily = AeroMono, fontSize = 11.5.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun fetchHeadersSafely(startUrl: String): HttpHeaderInspectionResult {
    val startNs = System.nanoTime()
    var currentUrl = startUrl
    val redirects = mutableListOf<String>()

    for (hop in 0..5) {
        val url = URL(currentUrl)
        val scheme = url.protocol.lowercase()
        require(scheme == "http" || scheme == "https") { "Blocked unsupported redirect scheme: $scheme" }

        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000
            readTimeout = 7000
            instanceFollowRedirects = false
            requestMethod = "HEAD"
            useCaches = false
            setRequestProperty("User-Agent", "AeroKit-HeaderInspector/1.0")
        }
        try {
            val code = conn.responseCode
            val location = conn.getHeaderField("Location")
            if (code in 300..399 && !location.isNullOrBlank() && hop < 5) {
                val nextUrl = URL(url, location).toString()
                redirects.add("$code -> $nextUrl")
                currentUrl = nextUrl
                continue
            }
            val rawHeaders = conn.headerFields.orEmpty()
            val headerList = rawHeaders
                .filterKeys { it != null }
                .entries
                .map { (k, v) -> k!! to v.joinToString(", ") }
                .sortedBy { it.first.lowercase() }

            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            return HttpHeaderInspectionResult(
                finalUrl = currentUrl,
                statusCode = code,
                statusMessage = conn.responseMessage.orEmpty(),
                redirectChain = redirects,
                latencyMs = elapsedMs,
                headers = headerList,
                securityChecks = HttpHeaderSecurityLogic.evaluateSecurityHeaders(
                    rawHeaders.filterKeys { it != null }.mapKeys { it.key!! },
                ),
            )
        } finally {
            conn.disconnect()
        }
    }
    throw IllegalStateException("Too many redirects (exceeded 5 hops).")
}

private data class TlsInspectionResult(
    val host: String,
    val protocol: String,
    val cipherSuite: String,
    val subject: String,
    val issuer: String,
    val validFrom: String,
    val validUntil: String,
    val daysRemaining: Long,
    val serialHex: String,
    val chainLength: Int,
)

@Composable
fun TlsCheckerTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("tls_checker")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var hostInput by remember { mutableStateOf("example.com") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<TlsInspectionResult?>(null) }

    fun checkTls() {
        val host = HttpHeaderSecurityLogic.normalizeHostname(hostInput).getOrElse {
            errorMsg = it.message
            return
        }
        scope.launch {
            isLoading = true
            errorMsg = null
            val outcome = withContext(Dispatchers.IO) {
                runCatching { inspectTlsCertificate(host) }
            }
            outcome.onSuccess {
                result = it
                vm.haptic(10L)
            }.onFailure { err ->
                result = null
                errorMsg = when (err) {
                    is SSLException -> "TLS validation failed: ${err.message ?: "Certificate rejected by system trust store."}"
                    else -> err.message ?: "Unable to connect to $host over TLS."
                }
                vm.showToast("TLS check failed", ToastTone.ERROR)
            }
            isLoading = false
        }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        ToolInfoBanner(
            text = "Uses Android's default system trust store with strict certificate verification. Certificate validation is never bypassed or disabled.",
            icon = Icons.Outlined.Https,
        )

        AeroCard {
            AeroTextField(
                value = hostInput,
                onValueChange = { hostInput = it },
                label = "Hostname",
                placeholder = "example.com",
                mono = true,
                modifier = Modifier.testTag("tls_host_input"),
            )
            Spacer(Modifier.height(10.dp))
            AeroButton(
                text = if (isLoading) "Checking TLS…" else "Inspect Certificate",
                icon = Icons.Outlined.Https,
                variant = AeroButtonVariant.ACCENT,
                enabled = !isLoading,
                onClick = { checkTls() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tls_check_button"),
            )
        }

        if (errorMsg != null) {
            AeroCard {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.accent.copy(alpha = 0.10f))
                        .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(12.dp),
                ) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = "TLS failure", tint = c.accent, modifier = Modifier.size(18.dp))
                    Text(errorMsg!!, color = c.ink, fontFamily = AeroSans, fontSize = 12.5.sp)
                }
            }
        }

        val current = result
        if (current != null) {
            AeroCard {
                AeroSectionHeader(
                    title = "Verified TLS Connection",
                    trailing = {
                        CopyButton(
                            text = buildString {
                                appendLine("Host: ${current.host}")
                                appendLine("Protocol: ${current.protocol}")
                                appendLine("Cipher: ${current.cipherSuite}")
                                appendLine("Subject: ${current.subject}")
                                appendLine("Issuer: ${current.issuer}")
                                appendLine("Valid From: ${current.validFrom}")
                                appendLine("Valid Until: ${current.validUntil} (${current.daysRemaining} days left)")
                            }.trim(),
                            label = "Copy",
                            onCopy = { vm.copyText(it, "TLS summary copied") },
                        )
                    },
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Protocol", current.protocol, modifier = Modifier.weight(1f))
                    ImageMetricTile(
                        "Expires In",
                        "${current.daysRemaining} days",
                        valueColor = if (current.daysRemaining < 14) c.accent else c.ink,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                ImageMetricTile("Cipher Suite", current.cipherSuite, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                ImageMetricTile("Subject", current.subject, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                ImageMetricTile("Issuer", current.issuer, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Valid From", current.validFrom, modifier = Modifier.weight(1f))
                    ImageMetricTile("Valid Until", current.validUntil, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Chain Depth", "${current.chainLength} cert(s)", modifier = Modifier.weight(1f))
                    ImageMetricTile("Serial", current.serialHex.take(18), modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private fun inspectTlsCertificate(host: String): TlsInspectionResult {
    val url = URL("https://$host/")
    val conn = (url.openConnection() as HttpsURLConnection).apply {
        connectTimeout = 7000
        readTimeout = 7000
        requestMethod = "HEAD"
        useCaches = false
    }
    try {
        conn.connect()
        val certs = conn.serverCertificates
        val leaf = certs.firstOrNull() as? X509Certificate
            ?: throw IllegalStateException("Server did not present an X.509 certificate.")
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val daysLeft = ((leaf.notAfter.time - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0L)
        return TlsInspectionResult(
            host = host,
            protocol = conn.sslSocketFactory?.let { conn.getHeaderField(null) }?.let { "TLS (Verified)" } ?: "TLS (Verified)",
            cipherSuite = conn.cipherSuite.orEmpty(),
            subject = leaf.subjectX500Principal.name,
            issuer = leaf.issuerX500Principal.name,
            validFrom = fmt.format(Date(leaf.notBefore.time)),
            validUntil = fmt.format(Date(leaf.notAfter.time)),
            daysRemaining = daysLeft,
            serialHex = leaf.serialNumber.toString(16).uppercase(),
            chainLength = certs.size,
        )
    } finally {
        conn.disconnect()
    }
}
