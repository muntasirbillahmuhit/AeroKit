package com.example.aerokit.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface
import java.util.Locale
import java.util.concurrent.TimeUnit

data class IpLookupDetails(
    val ip: String,
    val ipVersion: String,
    val city: String? = null,
    val region: String? = null,
    val country: String? = null,
    val countryCode: String? = null,
    val continent: String? = null,
    val postal: String? = null,
    val flagEmoji: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isp: String? = null,
    val organization: String? = null,
    val asn: String? = null,
    val domain: String? = null,
    val hostname: String? = null,
    val timezoneId: String? = null,
    val timezoneOffset: String? = null,
    val currencyCode: String? = null,
    val providerName: String,
    val fetchedAtMillis: Long = System.currentTimeMillis()
) {
    fun formattedLocation(): String {
        val parts = listOfNotNull(
            city?.takeIf { it.isNotBlank() },
            region?.takeIf { it.isNotBlank() },
            country?.takeIf { it.isNotBlank() } ?: countryCode?.takeIf { it.isNotBlank() }
        )
        return if (parts.isEmpty()) "Unavailable" else parts.joinToString(", ")
    }

    fun formattedCoordinates(): String? {
        val lat = latitude ?: return null
        val lon = longitude ?: return null
        return String.format(Locale.US, "%.4f, %.4f", lat, lon)
    }

    fun formattedTimezone(): String? {
        val id = timezoneId?.takeIf { it.isNotBlank() } ?: return null
        val utc = timezoneOffset?.takeIf { it.isNotBlank() }
        return if (utc != null) "$id (UTC$utc)" else id
    }

    fun toShareSummary(): String = buildString {
        appendLine("AeroKit IP Information")
        appendLine("IP Address: $ip ($ipVersion)")
        val loc = formattedLocation()
        if (loc != "Unavailable") appendLine("Location: $loc")
        formattedCoordinates()?.let { appendLine("Coordinates: $it") }
        isp?.takeIf { it.isNotBlank() }?.let { appendLine("ISP: $it") }
        organization?.takeIf { it.isNotBlank() }?.let { appendLine("Organization: $it") }
        asn?.takeIf { it.isNotBlank() }?.let { appendLine("ASN: $it") }
        formattedTimezone()?.let { appendLine("Timezone: $it") }
        append("Source: $providerName")
    }
}

data class DeviceNetworkSnapshot(
    val transport: String,
    val isInternetValidated: Boolean,
    val isMetered: Boolean,
    val linkDownstreamMbps: Int?,
    val localIpv4: String,
    val localIpv6: String?,
    val dnsServers: String?
)

data class IpWhoIsFlag(
    val emoji: String?
)

data class IpWhoIsConnection(
    val asn: Long?,
    val org: String?,
    val isp: String?,
    val domain: String?
)

data class IpWhoIsTimezone(
    val id: String?,
    val abbr: String?,
    val utc: String?
)

data class IpWhoIsCurrency(
    val code: String?,
    val symbol: String?
)

data class IpWhoIsResponse(
    val ip: String?,
    val success: Boolean?,
    val message: String?,
    val type: String?,
    val continent: String?,
    val country: String?,
    @SerializedName("country_code") val countryCode: String?,
    val region: String?,
    val city: String?,
    val latitude: Double?,
    val longitude: Double?,
    val postal: String?,
    val flag: IpWhoIsFlag?,
    val connection: IpWhoIsConnection?,
    val timezone: IpWhoIsTimezone?,
    val currency: IpWhoIsCurrency?
)

data class IpInfoIoResponse(
    val ip: String?,
    val hostname: String?,
    val city: String?,
    val region: String?,
    val country: String?,
    val loc: String?,
    val org: String?,
    val postal: String?,
    val timezone: String?
)

data class IpifyResponse(
    val ip: String?
)

interface IpWhoIsService {
    @GET("/")
    suspend fun getOwnIpInfo(): IpWhoIsResponse

    @GET("/{ip}")
    suspend fun getIpInfo(@Path("ip") ip: String): IpWhoIsResponse
}

interface IpInfoIoService {
    @GET("json")
    suspend fun getOwnIpInfo(): IpInfoIoResponse

    @GET("{ip}/json")
    suspend fun getIpInfo(@Path("ip") ip: String): IpInfoIoResponse
}

interface IpifyService {
    @GET("?format=json")
    suspend fun getOwnIp(): IpifyResponse
}

object IpInfoRepository {

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    private val ipWhoIsService: IpWhoIsService by lazy {
        Retrofit.Builder()
            .baseUrl("https://ipwho.is/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(IpWhoIsService::class.java)
    }

    private val ipInfoIoService: IpInfoIoService by lazy {
        Retrofit.Builder()
            .baseUrl("https://ipinfo.io/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(IpInfoIoService::class.java)
    }

    private val ipifyService: IpifyService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api64.ipify.org/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(IpifyService::class.java)
    }

    private val ipifyV4Service: IpifyService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.ipify.org/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(IpifyService::class.java)
    }

    private val ipifyV6Service: IpifyService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api6.ipify.org/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(IpifyService::class.java)
    }

    private val ipv4Regex = Regex(
        "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$"
    )

    private val ipv6SegmentRegex = Regex("^[0-9a-fA-F]{1,4}$")

    fun isValidIpLiteral(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        if (ipv4Regex.matches(trimmed)) return true
        return isValidIpv6Literal(trimmed)
    }

    private fun isValidIpv6Literal(addr: String): Boolean {
        val noZone = addr.substringBefore('%')
        if (!noZone.contains(':')) return false
        val doubleColonCount = noZone.split("::").size - 1
        if (doubleColonCount > 1) return false

        val halves = noZone.split("::")
        val leftGroups = if (halves[0].isEmpty()) emptyList() else halves[0].split(':')
        val rightGroups = if (halves.size > 1 && halves[1].isNotEmpty()) halves[1].split(':') else emptyList()

        // Optional trailing IPv4-mapped suffix (e.g., ::ffff:192.0.2.128)
        val hasTrailingIpv4 = rightGroups.lastOrNull()?.contains('.') == true ||
            (doubleColonCount == 0 && leftGroups.lastOrNull()?.contains('.') == true)

        val allGroups = leftGroups + rightGroups
        val expectedNonTrailing = if (hasTrailingIpv4) {
            val ipv4Part = allGroups.lastOrNull() ?: return false
            if (!ipv4Regex.matches(ipv4Part)) return false
            allGroups.dropLast(1)
        } else {
            allGroups
        }

        if (expectedNonTrailing.any { !ipv6SegmentRegex.matches(it) }) return false
        val groupUnits = expectedNonTrailing.size + if (hasTrailingIpv4) 2 else 0
        return if (doubleColonCount == 1) groupUnits < 8 else groupUnits == 8
    }

    fun inferIpVersion(ip: String): String = if (ip.contains(':')) "IPv6" else "IPv4"

    internal fun mapIpWhoIsResponse(resp: IpWhoIsResponse): Result<IpLookupDetails> {
        if (resp.success == false) {
            val reason = resp.message?.takeIf { it.isNotBlank() } ?: "IP lookup rejected"
            return Result.failure(IllegalArgumentException(reason))
        }
        val ip = resp.ip?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Missing IP in ipwho.is response"))

        val asnStr = resp.connection?.asn?.takeIf { it > 0 }?.let { "AS$it" }
        val tzOffset = resp.timezone?.utc?.takeIf { it.isNotBlank() }
            ?: resp.timezone?.abbr?.takeIf { it.isNotBlank() }

        return Result.success(
            IpLookupDetails(
                ip = ip,
                ipVersion = resp.type?.takeIf { it.isNotBlank() } ?: inferIpVersion(ip),
                city = resp.city,
                region = resp.region,
                country = resp.country,
                countryCode = resp.countryCode,
                continent = resp.continent,
                postal = resp.postal,
                flagEmoji = resp.flag?.emoji,
                latitude = resp.latitude,
                longitude = resp.longitude,
                isp = resp.connection?.isp,
                organization = resp.connection?.org,
                asn = asnStr,
                domain = resp.connection?.domain,
                timezoneId = resp.timezone?.id,
                timezoneOffset = tzOffset,
                currencyCode = resp.currency?.code,
                providerName = "ipwho.is"
            )
        )
    }

    internal fun mapIpInfoIoResponse(resp: IpInfoIoResponse): Result<IpLookupDetails> {
        val ip = resp.ip?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Missing IP in ipinfo.io response"))

        val coords = resp.loc?.split(',')?.takeIf { it.size == 2 }?.let { parts ->
            val lat = parts[0].trim().toDoubleOrNull()
            val lon = parts[1].trim().toDoubleOrNull()
            if (lat != null && lon != null) lat to lon else null
        }

        val rawOrg = resp.org?.trim().orEmpty()
        val parsedAsn = rawOrg.takeIf { it.startsWith("AS", ignoreCase = true) }
            ?.substringBefore(' ')
            ?.takeIf { it.length > 2 }
        val parsedOrgName = if (parsedAsn != null && rawOrg.contains(' ')) {
            rawOrg.substringAfter(' ').trim().ifBlank { null }
        } else {
            rawOrg.ifBlank { null }
        }

        val countryDisplay = resp.country?.takeIf { it.length == 2 }?.let { code ->
            Locale("", code).displayCountry.takeIf { it.isNotBlank() && it != code } ?: code
        } ?: resp.country

        return Result.success(
            IpLookupDetails(
                ip = ip,
                ipVersion = inferIpVersion(ip),
                city = resp.city,
                region = resp.region,
                country = countryDisplay,
                countryCode = resp.country?.takeIf { it.length == 2 },
                postal = resp.postal,
                flagEmoji = resp.country?.takeIf { it.length == 2 }?.let(::countryCodeToFlagEmoji),
                latitude = coords?.first,
                longitude = coords?.second,
                isp = parsedOrgName,
                organization = parsedOrgName,
                asn = parsedAsn,
                hostname = resp.hostname,
                timezoneId = resp.timezone,
                providerName = "ipinfo.io"
            )
        )
    }

    internal fun countryCodeToFlagEmoji(code: String): String? {
        val upper = code.trim().uppercase(Locale.US)
        if (upper.length != 2 || upper.any { it !in 'A'..'Z' }) return null
        val first = Character.toChars(0x1F1E6 + (upper[0] - 'A'))
        val second = Character.toChars(0x1F1E6 + (upper[1] - 'A'))
        return String(first) + String(second)
    }

    suspend fun lookupIpDetails(targetIp: String? = null): Result<IpLookupDetails> =
        withContext(Dispatchers.IO) {
            val cleanedIp = targetIp?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanedIp != null && !isValidIpLiteral(cleanedIp)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Enter a valid IPv4 or IPv6 address (e.g., 8.8.8.8).")
                )
            }

            // 1. Primary keyless HTTPS geolocation API: ipwho.is
            try {
                val resp = if (cleanedIp == null) {
                    ipWhoIsService.getOwnIpInfo()
                } else {
                    ipWhoIsService.getIpInfo(cleanedIp)
                }
                val mapped = mapIpWhoIsResponse(resp)
                if (mapped.isSuccess) {
                    if (cleanedIp == null) {
                        mapped.getOrNull()?.let { NetworkDiagnosticsSessionStore.updatePublicIp(it) }
                    }
                    return@withContext mapped
                }
                if (cleanedIp != null && resp.success == false && !resp.message.isNullOrBlank()) {
                    return@withContext mapped
                }
            } catch (e: Exception) {
                Log.w("IpInfoRepository", "Primary IP lookup provider failed", e)
            }

            // 2. Secondary keyless HTTPS geolocation API: ipinfo.io
            try {
                val resp = if (cleanedIp == null) {
                    ipInfoIoService.getOwnIpInfo()
                } else {
                    ipInfoIoService.getIpInfo(cleanedIp)
                }
                val mapped = mapIpInfoIoResponse(resp)
                if (mapped.isSuccess) {
                    if (cleanedIp == null) {
                        mapped.getOrNull()?.let { NetworkDiagnosticsSessionStore.updatePublicIp(it) }
                    }
                    return@withContext mapped
                }
            } catch (e: Exception) {
                Log.w("IpInfoRepository", "Secondary IP lookup provider failed", e)
                if (cleanedIp != null) {
                    return@withContext Result.failure(
                        IllegalStateException("Unable to look up $cleanedIp: ${e.message ?: "Network error"}")
                    )
                }
            }

            // 3. Final IP-only fallback for own public IP: ipify.org
            if (cleanedIp == null) {
                try {
                    val ip = ipifyService.getOwnIp().ip?.takeIf { it.isNotBlank() }
                    if (ip != null) {
                        val details = IpLookupDetails(
                            ip = ip,
                            ipVersion = inferIpVersion(ip),
                            providerName = "ipify.org"
                        )
                        NetworkDiagnosticsSessionStore.updatePublicIp(details)
                        return@withContext Result.success(details)
                    }
                } catch (e: Exception) {
                    Log.w("IpInfoRepository", "Fallback IP-only lookup (ipify) failed", e)
                }
            }

            Result.failure(
                IllegalStateException("Unable to reach IP lookup services (ipwho.is, ipinfo.io, ipify.org). Check your internet connection and retry.")
            )
        }

    suspend fun fetchDualStackPublicIps(): DualStackPublicIpResult = withContext(Dispatchers.IO) {
        coroutineScope {
            val v4Deferred = async {
                runCatching { ipifyV4Service.getOwnIp().ip?.takeIf { it.isNotBlank() && !it.contains(':') } }
                    .getOrNull()
            }
            val v6Deferred = async {
                runCatching { ipifyV6Service.getOwnIp().ip?.takeIf { it.isNotBlank() && it.contains(':') } }
                    .getOrNull()
            }
            val v4 = v4Deferred.await()
            val v6 = v6Deferred.await()
            val result = DualStackPublicIpResult(
                ipv4 = v4,
                ipv6 = v6,
                ipv4Status = if (v4 != null) "Available" else "Unavailable",
                ipv6Status = if (v6 != null) "Available" else "Unavailable (IPv4-only route or offline)"
            )
            NetworkDiagnosticsSessionStore.updateDualStackIp(result)
            result
        }
    }

    fun readDeviceNetworkSnapshot(context: Context): DeviceNetworkSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val active = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(active)
        val linkProps = cm?.getLinkProperties(active)

        val transport = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }
        val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val metered = cm?.isActiveNetworkMetered == true
        val downKbps = caps?.linkDownstreamBandwidthKbps ?: 0
        val downMbps = if (downKbps > 0) downKbps / 1000 else null

        val allAddresses = try {
            NetworkInterface.getNetworkInterfaces().toList()
                .flatMap { it.inetAddresses.toList() }
                .filter { !it.isLoopbackAddress && !it.isLinkLocalAddress }
        } catch (_: Exception) {
            emptyList()
        }

        val localIpv4 = allAddresses
            .filterIsInstance<Inet4Address>()
            .mapNotNull { it.hostAddress }
            .distinct()
            .joinToString(", ")
            .ifBlank { "Unavailable" }

        val localIpv6 = allAddresses
            .filterIsInstance<Inet6Address>()
            .mapNotNull { it.hostAddress?.substringBefore('%') }
            .distinct()
            .firstOrNull()

        val dnsServers = linkProps?.dnsServers
            ?.mapNotNull { it.hostAddress }
            ?.distinct()
            ?.take(2)
            ?.joinToString(", ")
            ?.ifBlank { null }

        return DeviceNetworkSnapshot(
            transport = transport,
            isInternetValidated = validated,
            isMetered = metered,
            linkDownstreamMbps = downMbps,
            localIpv4 = localIpv4,
            localIpv6 = localIpv6,
            dnsServers = dnsServers
        )
    }
}
