package com.example.aerokit.data

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.math.abs

object NetworkProbesEngine {

    private val hostCharAllowlistRegex = Regex("^[A-Za-z0-9.:\\-]+$")
    private val domainRegex = Regex(
        "^(?=.{1,253}$)(?:[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?\\.)+[A-Za-z]{2,63}$"
    )
    private val singleLabelHostRegex = Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?$")
    private val pingTimeRegex = Regex("time[=<]\\s*([0-9]+(?:\\.[0-9]+)?)\\s*ms", RegexOption.IGNORE_CASE)

    fun normalizeHostOrDomain(raw: String): String {
        val trimmed = raw.trim()
        val withoutScheme = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
        val withoutPath = withoutScheme.substringBefore('/')
        return if (withoutPath.startsWith('[') && withoutPath.contains(']')) {
            withoutPath.substringAfter('[').substringBefore(']')
        } else {
            val colonCount = withoutPath.count { it == ':' }
            if (colonCount == 1) withoutPath.substringBefore(':') else withoutPath
        }.trim()
    }

    fun isValidDomainName(raw: String): Boolean {
        val host = raw.trim().trimEnd('.')
        if (host.isEmpty() || host.length > 253) return false
        if (IpInfoRepository.isValidIpLiteral(host)) return false
        return domainRegex.matches(host)
    }

    fun isValidPingTarget(raw: String): Boolean {
        val target = raw.trim().trimEnd('.')
        if (target.isEmpty() || target.length > 253) return false
        if (!hostCharAllowlistRegex.matches(target)) return false
        if (IpInfoRepository.isValidIpLiteral(target)) return true
        if (domainRegex.matches(target)) return true
        return target.equals("localhost", ignoreCase = true) ||
            (singleLabelHostRegex.matches(target) && !target.all { it.isDigit() })
    }

    internal fun parsePingTimeMs(output: String): Double? {
        val match = pingTimeRegex.find(output) ?: return null
        return match.groupValues.getOrNull(1)?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
    }

    fun computePingResult(
        host: String,
        resolvedIp: String?,
        samples: List<PingSample>,
        plannedCount: Int,
        isRunning: Boolean,
        errorMessage: String? = null
    ): PingTestResult {
        val transmitted = samples.size
        val successfulRtts = samples.filter { it.success && it.rttMs != null }.mapNotNull { it.rttMs }
        val received = successfulRtts.size
        val lossPercent = if (transmitted == 0) {
            0.0
        } else {
            ((transmitted - received).toDouble() / transmitted.toDouble()) * 100.0
        }
        val minMs = successfulRtts.minOrNull()
        val maxMs = successfulRtts.maxOrNull()
        val avgMs = if (successfulRtts.isNotEmpty()) successfulRtts.average() else null
        val jitterMs = if (successfulRtts.size >= 2) {
            successfulRtts.zipWithNext { a, b -> abs(b - a) }.average()
        } else {
            null
        }
        val methods = samples.filter { it.success }.map { it.method.label }.distinct()
        val methodSummary = when {
            methods.isNotEmpty() -> methods.joinToString(" / ")
            samples.any { it.method == PingProbeMethod.UNREACHABLE } -> "ICMP / TCP Fallback"
            else -> if (plannedCount > 0) "Preparing probes..." else "Idle"
        }

        return PingTestResult(
            host = host,
            resolvedIp = resolvedIp,
            samples = samples,
            transmitted = transmitted,
            received = received,
            packetLossPercent = lossPercent,
            minMs = minMs,
            avgMs = avgMs,
            maxMs = maxMs,
            jitterMs = jitterMs,
            methodSummary = methodSummary,
            isRunning = isRunning,
            errorMessage = errorMessage
        )
    }

    fun runPingSession(
        rawHost: String,
        packetCount: Int = 4,
        timeoutMs: Int = 2000,
        singleProbeExecutor: ((sequence: Int, target: String, resolvedAddress: InetAddress, timeoutMs: Int) -> PingSample)? = null
    ): Flow<PingTestResult> = flow {
        val target = rawHost.trim()
        val count = packetCount.coerceIn(1, 20)
        val clampedTimeout = timeoutMs.coerceIn(500, 10000)

        if (!isValidPingTarget(target)) {
            val invalid = PingTestResult(
                host = target,
                resolvedIp = null,
                samples = emptyList(),
                transmitted = 0,
                received = 0,
                packetLossPercent = 0.0,
                minMs = null,
                avgMs = null,
                maxMs = null,
                jitterMs = null,
                methodSummary = "Invalid Target",
                isRunning = false,
                errorMessage = "Enter a valid hostname or IPv4/IPv6 address without spaces or special characters."
            )
            emit(invalid)
            return@flow
        }

        emit(
            computePingResult(
                host = target,
                resolvedIp = null,
                samples = emptyList(),
                plannedCount = count,
                isRunning = true
            )
        )

        val resolvedAddress = try {
            withContext(Dispatchers.IO) { InetAddress.getByName(target) }
        } catch (e: UnknownHostException) {
            val failed = PingTestResult(
                host = target,
                resolvedIp = null,
                samples = emptyList(),
                transmitted = 0,
                received = 0,
                packetLossPercent = 100.0,
                minMs = null,
                avgMs = null,
                maxMs = null,
                jitterMs = null,
                methodSummary = "DNS Unresolved",
                isRunning = false,
                errorMessage = "Could not resolve host \"$target\". Check the hostname or internet connection."
            )
            NetworkDiagnosticsSessionStore.updatePingResult(failed)
            emit(failed)
            return@flow
        } catch (e: Exception) {
            val failed = PingTestResult(
                host = target,
                resolvedIp = null,
                samples = emptyList(),
                transmitted = 0,
                received = 0,
                packetLossPercent = 100.0,
                minMs = null,
                avgMs = null,
                maxMs = null,
                jitterMs = null,
                methodSummary = "Resolution Error",
                isRunning = false,
                errorMessage = e.message ?: "Unable to resolve target host."
            )
            NetworkDiagnosticsSessionStore.updatePingResult(failed)
            emit(failed)
            return@flow
        }

        val resolvedIp = resolvedAddress.hostAddress?.substringBefore('%')
        val samples = mutableListOf<PingSample>()
        val executor = singleProbeExecutor ?: { seq, tgt, addr, tmOut ->
            executeRealPingProbe(seq, tgt, addr, tmOut)
        }

        for (seq in 1..count) {
            currentCoroutineContext().ensureActive()
            val sample = executor(seq, target, resolvedAddress, clampedTimeout)
            samples.add(sample)
            val isLast = seq == count
            val progress = computePingResult(
                host = target,
                resolvedIp = resolvedIp,
                samples = samples.toList(),
                plannedCount = count,
                isRunning = !isLast
            )
            if (isLast) {
                NetworkDiagnosticsSessionStore.updatePingResult(progress)
            }
            emit(progress)
            if (!isLast) {
                delay(280L)
            }
        }
    }.flowOn(Dispatchers.IO)

    internal fun executeRealPingProbe(
        sequence: Int,
        target: String,
        resolvedAddress: InetAddress,
        timeoutMs: Int
    ): PingSample {
        val ipString = resolvedAddress.hostAddress?.substringBefore('%') ?: target

        // 1. Attempt non-root system ICMP binary when permitted by device SELinux policy
        tryIcmpSystemBinary(sequence, target, resolvedAddress, timeoutMs)?.let { return it }

        // 2. Fallback to real TCP handshake RTT on ports 443 and 80 (accurate unprivileged latency)
        val tcpPorts = listOf(443 to PingProbeMethod.TCP_443, 80 to PingProbeMethod.TCP_80)
        for ((port, method) in tcpPorts) {
            val startNs = System.nanoTime()
            val sock = Socket()
            try {
                sock.connect(InetSocketAddress(resolvedAddress, port), timeoutMs)
                val rttMs = (System.nanoTime() - startNs) / 1_000_000.0
                return PingSample(
                    sequence = sequence,
                    targetIp = ipString,
                    rttMs = rttMs,
                    method = method,
                    success = true
                )
            } catch (_: Exception) {
                // Try next TCP port or isReachable fallback
            } finally {
                runCatching { sock.close() }
            }
        }

        // 3. Last-resort InetAddress.isReachable (OS TCP/ICMP echo on port 7)
        val reachStartNs = System.nanoTime()
        val reachable = runCatching { resolvedAddress.isReachable(timeoutMs) }.getOrDefault(false)
        if (reachable) {
            val rttMs = (System.nanoTime() - reachStartNs) / 1_000_000.0
            return PingSample(
                sequence = sequence,
                targetIp = ipString,
                rttMs = rttMs,
                method = PingProbeMethod.INET_REACHABLE,
                success = true
            )
        }

        return PingSample(
            sequence = sequence,
            targetIp = ipString,
            rttMs = null,
            method = PingProbeMethod.UNREACHABLE,
            success = false,
            errorReason = "No response within ${timeoutMs} ms"
        )
    }

    private fun tryIcmpSystemBinary(
        sequence: Int,
        target: String,
        resolvedAddress: InetAddress,
        timeoutMs: Int
    ): PingSample? {
        if (resolvedAddress is Inet6Address) return null
        val ipArg = resolvedAddress.hostAddress?.takeIf { IpInfoRepository.isValidIpLiteral(it) } ?: target
        if (!isValidPingTarget(ipArg)) return null
        val timeoutSec = ((timeoutMs + 999) / 1000).coerceIn(1, 10)
        var process: Process? = null
        return try {
            process = ProcessBuilder(
                "/system/bin/ping",
                "-c",
                "1",
                "-W",
                timeoutSec.toString(),
                ipArg
            )
                .redirectErrorStream(true)
                .start()

            val completed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                process.waitFor(timeoutMs.toLong() + 500L, TimeUnit.MILLISECONDS)
            } else {
                val deadline = System.currentTimeMillis() + timeoutMs.toLong() + 500L
                var done = false
                while (System.currentTimeMillis() < deadline) {
                    val exited = try {
                        process.exitValue()
                        true
                    } catch (_: IllegalThreadStateException) {
                        false
                    }
                    if (exited) {
                        done = true
                        break
                    }
                    Thread.sleep(40L)
                }
                done
            }
            if (!completed) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    process.destroyForcibly()
                } else {
                    process.destroy()
                }
                return null
            }
            val output = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            val exitCode = process.exitValue()
            if (exitCode == 0) {
                val parsedMs = parsePingTimeMs(output)
                if (parsedMs != null) {
                    PingSample(
                        sequence = sequence,
                        targetIp = ipArg,
                        rttMs = parsedMs,
                        method = PingProbeMethod.ICMP,
                        success = true
                    )
                } else {
                    null
                }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    process?.destroyForcibly()
                } else {
                    process?.destroy()
                }
            }
        }
    }

    suspend fun lookupDns(
        rawDomain: String,
        resolver: ((String) -> Array<InetAddress>)? = null
    ): DnsLookupResult = withContext(Dispatchers.IO) {
        val cleaned = rawDomain.trim().trimEnd('.')
        if (cleaned.isEmpty()) {
            return@withContext DnsLookupResult(
                domain = rawDomain,
                canonicalHostName = null,
                ipv4Addresses = emptyList(),
                ipv6Addresses = emptyList(),
                durationMs = 0L,
                errorMessage = "Enter a domain name such as example.com or cloudflare.com."
            )
        }
        if (IpInfoRepository.isValidIpLiteral(cleaned)) {
            return@withContext DnsLookupResult(
                domain = cleaned,
                canonicalHostName = null,
                ipv4Addresses = emptyList(),
                ipv6Addresses = emptyList(),
                durationMs = 0L,
                errorMessage = "Enter a domain name (e.g. google.com) rather than an IP address."
            )
        }
        if (!isValidDomainName(cleaned)) {
            return@withContext DnsLookupResult(
                domain = cleaned,
                canonicalHostName = null,
                ipv4Addresses = emptyList(),
                ipv6Addresses = emptyList(),
                durationMs = 0L,
                errorMessage = "Invalid domain format. Example: dns.google or example.org."
            )
        }

        val startNs = System.nanoTime()
        try {
            val addresses = resolver?.invoke(cleaned) ?: InetAddress.getAllByName(cleaned)
            val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

            val ipv4 = addresses.filterIsInstance<Inet4Address>()
                .mapNotNull { it.hostAddress }
                .distinct()
            val ipv6 = addresses.filterIsInstance<Inet6Address>()
                .mapNotNull { it.hostAddress?.substringBefore('%') }
                .distinct()
            val canonical = addresses.firstOrNull()?.canonicalHostName
                ?.takeIf { it.isNotBlank() && !IpInfoRepository.isValidIpLiteral(it) }

            val result = if (ipv4.isEmpty() && ipv6.isEmpty()) {
                DnsLookupResult(
                    domain = cleaned,
                    canonicalHostName = canonical,
                    ipv4Addresses = emptyList(),
                    ipv6Addresses = emptyList(),
                    durationMs = durationMs,
                    errorMessage = "No A (IPv4) or AAAA (IPv6) records returned for $cleaned."
                )
            } else {
                DnsLookupResult(
                    domain = cleaned,
                    canonicalHostName = canonical,
                    ipv4Addresses = ipv4,
                    ipv6Addresses = ipv6,
                    durationMs = durationMs,
                    errorMessage = null
                )
            }
            NetworkDiagnosticsSessionStore.updateDnsResult(result)
            result
        } catch (_: UnknownHostException) {
            val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            val failed = DnsLookupResult(
                domain = cleaned,
                canonicalHostName = null,
                ipv4Addresses = emptyList(),
                ipv6Addresses = emptyList(),
                durationMs = durationMs,
                errorMessage = "DNS resolution failed for \"$cleaned\" (NXDOMAIN or offline)."
            )
            NetworkDiagnosticsSessionStore.updateDnsResult(failed)
            failed
        } catch (e: Exception) {
            val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            val failed = DnsLookupResult(
                domain = cleaned,
                canonicalHostName = null,
                ipv4Addresses = emptyList(),
                ipv6Addresses = emptyList(),
                durationMs = durationMs,
                errorMessage = e.message ?: "Unable to resolve DNS records."
            )
            NetworkDiagnosticsSessionStore.updateDnsResult(failed)
            failed
        }
    }
}
