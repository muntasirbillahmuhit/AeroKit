package com.example.aerokit.ui.screens

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URL
import java.util.Locale

@Composable
fun SpeedTestScreen(onBackClick: () -> Unit) {
    val scope = rememberCoroutineScope()
    var downloadMbps by remember { mutableStateOf("--") }
    var latencyMs by remember { mutableStateOf("--") }
    var testing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("Tap Start to measure live HTTPS latency and throughput.") }

    fun runRealSpeedTest() {
        if (testing) return
        testing = true
        statusMessage = "Measuring latency and download speed..."
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val pingStart = System.nanoTime()
                    val pingConn = (URL("https://speed.cloudflare.com/__down?bytes=1024").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8000
                        readTimeout = 8000
                    }
                    pingConn.inputStream.use { it.readBytes() }
                    pingConn.disconnect()
                    val pingDurationMs = ((System.nanoTime() - pingStart) / 1_000_000L).coerceAtLeast(1L)

                    val dlStart = System.nanoTime()
                    val dlConn = (URL("https://speed.cloudflare.com/__down?bytes=2000000").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 12000
                        readTimeout = 15000
                    }
                    var totalBytes = 0L
                    val buf = ByteArray(16 * 1024)
                    dlConn.inputStream.use { input ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            totalBytes += read
                        }
                    }
                    dlConn.disconnect()
                    val elapsedSec = ((System.nanoTime() - dlStart) / 1_000_000_000.0).coerceAtLeast(0.01)
                    val mbps = (totalBytes * 8.0) / (elapsedSec * 1_000_000.0)
                    Triple(
                        String.format(Locale.US, "%.1f", mbps),
                        "${pingDurationMs} ms",
                        "Downloaded ${totalBytes / 1024} KB in ${String.format(Locale.US, "%.2f", elapsedSec)}s"
                    )
                } catch (e: Exception) {
                    Triple("--", "--", "Network unreachable: ${e.message ?: "Check internet connection"}")
                }
            }
            downloadMbps = result.first
            latencyMs = result.second
            statusMessage = result.third
            testing = false
        }
    }

    ToolScreenScaffold(
        title = "Internet Speed Test",
        subtitle = "Live HTTPS download & latency check",
        tool = AeroTool.SPEED_TEST,
        onBackClick = onBackClick
    ) {
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                elevated = true,
                contentPadding = PaddingValues(24.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "DOWNLOAD SPEED",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .clip(RoundedCornerShape(82.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = downloadMbps,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 36.sp
                                )
                            )
                            Text("Mbps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Latency: $latencyMs",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = { runRealSpeedTest() },
                        enabled = !testing,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (testing) "Testing connection..." else "Start Speed Test")
                    }
                }
            }
        }
    }
}

private data class CityCoord(val name: String, val lat: Double, val lon: Double)

private data class WeatherReport(
    val city: String,
    val tempC: Double,
    val humidity: Int,
    val windKmh: Double,
    val condition: String
)

private fun weatherCodeToLabel(code: Int): String = when (code) {
    0 -> "Clear sky"
    1, 2, 3 -> "Partly cloudy"
    45, 48 -> "Foggy"
    51, 53, 55, 61, 63, 65 -> "Rain"
    71, 73, 75 -> "Snow"
    80, 81, 82 -> "Rain showers"
    95, 96, 99 -> "Thunderstorm"
    else -> "Variable conditions"
}

@Composable
fun WeatherScreen(onBackClick: () -> Unit) {
    val cities = remember {
        listOf(
            CityCoord("Dhaka", 23.8103, 90.4125),
            CityCoord("London", 51.5072, -0.1276),
            CityCoord("New York", 40.7128, -74.0060),
            CityCoord("Tokyo", 35.6762, 139.6503),
            CityCoord("Dubai", 25.2048, 55.2708)
        )
    }
    var selectedCityIndex by rememberSaveable { mutableIntStateOf(0) }
    var report by remember { mutableStateOf<WeatherReport?>(null) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedCityIndex) {
        val city = cities[selectedCityIndex]
        loading = true
        errorMsg = null
        val loaded = withContext(Dispatchers.IO) {
            try {
                val url = URL(
                    "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
                        "&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code"
                )
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val current = JSONObject(body).getJSONObject("current")
                Result.success(
                    WeatherReport(
                        city = city.name,
                        tempC = current.getDouble("temperature_2m"),
                        humidity = current.getInt("relative_humidity_2m"),
                        windKmh = current.getDouble("wind_speed_10m"),
                        condition = weatherCodeToLabel(current.optInt("weather_code", -1))
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        loading = false
        loaded.onSuccess { report = it }
            .onFailure { errorMsg = "Unable to fetch live weather: ${it.message ?: "Offline"}" }
    }

    ToolScreenScaffold(
        title = "Weather",
        subtitle = "Live Open-Meteo conditions",
        tool = AeroTool.WEATHER,
        onBackClick = onBackClick
    ) {
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(cities) { idx, city ->
                    LiquidGlassChip(
                        label = city.name,
                        selected = selectedCityIndex == idx,
                        onClick = { selectedCityIndex = idx }
                    )
                }
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                elevated = true,
                contentPadding = PaddingValues(24.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (loading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text("Loading live forecast for ${cities[selectedCityIndex].name}...")
                        }
                    } else if (report != null) {
                        val r = report!!
                        Text(r.city, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = String.format(Locale.US, "%.1f°C", r.tempC),
                            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(r.condition, style = MaterialTheme.typography.titleMedium)
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Humidity: ${r.humidity}%", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = String.format(Locale.US, "Wind: %.1f km/h", r.windKmh),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    errorMsg?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun IpInfoScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var publicIp by remember { mutableStateOf("Checking...") }
    var networkSummary by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }

    fun refreshNetworkDetails() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val active = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(active)

        val transport = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
        val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val metered = cm?.isActiveNetworkMetered == true
        val downKbps = caps?.linkDownstreamBandwidthKbps ?: 0

        val localIps = try {
            NetworkInterface.getNetworkInterfaces().toList()
                .flatMap { it.inetAddresses.toList() }
                .filter { !it.isLoopbackAddress && it is Inet4Address }
                .mapNotNull { it.hostAddress }
                .distinct()
                .joinToString(", ")
                .ifBlank { "Unavailable" }
        } catch (_: Exception) {
            "Unavailable"
        }

        networkSummary = listOf(
            "Transport" to transport,
            "Internet Validated" to if (validated) "Yes" else "No",
            "Metered Connection" to if (metered) "Yes" else "No",
            "Link Bandwidth" to if (downKbps > 0) "${downKbps / 1000} Mbps" else "Unknown",
            "Local IPv4" to localIps
        )

        publicIp = "Fetching..."
        scope.launch {
            publicIp = withContext(Dispatchers.IO) {
                try {
                    val conn = (URL("https://api.ipify.org?format=json").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 6000
                        readTimeout = 6000
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    JSONObject(body).optString("ip", "Unavailable")
                } catch (_: Exception) {
                    "Unavailable (Offline)"
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshNetworkDetails()
    }

    ToolScreenScaffold(
        title = "IP Information",
        subtitle = "Connection state, local & public IP",
        tool = AeroTool.NETWORK_TOOLS,
        onBackClick = onBackClick
    ) {
        item {
            CopyableOutputCard(
                label = "Public IP Address",
                output = publicIp,
                monospace = true
            )
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                elevated = true,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    networkSummary.forEach { (key, value) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(key, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = { refreshNetworkDetails() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Refresh Network Details")
                    }
                }
            }
        }
    }
}
