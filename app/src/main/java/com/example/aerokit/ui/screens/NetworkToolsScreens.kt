package com.example.aerokit.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.SpeedTestHistoryRepository
import com.example.aerokit.data.SpeedTestRecord
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.LiquidGlassBackdrop
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID

private const val SPEEDTEST_HOST = "appassets.aerokit.local"

private class AeroSpeedBridge(
    private val context: Context,
    private val onOpenHistory: () -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun getNetworkInfoJson(): String {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val active = cm?.activeNetwork
            val caps = cm?.getNetworkCapabilities(active)
            val connected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            val transport = when {
                !connected || caps == null -> "Offline"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Network"
            }
            JSONObject().apply {
                put("connected", connected)
                put("transport", transport)
            }.toString()
        } catch (_: Exception) {
            JSONObject().apply {
                put("connected", true)
                put("transport", "Online")
            }.toString()
        }
    }

    @JavascriptInterface
    fun saveResult(jsonPayload: String): Boolean {
        return try {
            val obj = JSONObject(jsonPayload)
            val dl = obj.optDouble("downloadMbps", Double.NaN)
            val ul = obj.optDouble("uploadMbps", Double.NaN)
            val ping = obj.optDouble("pingMs", Double.NaN)
            val jitter = obj.optDouble("jitterMs", 0.0)
            val stability = if (obj.has("stabilityPercent") && !obj.isNull("stabilityPercent")) {
                obj.optInt("stabilityPercent", -1).takeIf { it in 0..100 }
            } else {
                null
            }
            val record = SpeedTestRecord(
                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                downloadMbps = dl,
                uploadMbps = ul,
                pingMs = ping,
                jitterMs = jitter,
                stabilityPercent = stability,
                serverName = obj.optString("serverName").ifBlank { "LibreSpeed Server" },
                serverSponsor = obj.optString("serverSponsor", ""),
                networkType = obj.optString("networkType").ifBlank { "Network" }
            )
            SpeedTestHistoryRepository.saveRecord(context, record)
        } catch (_: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun getHistoryCount(): Int = SpeedTestHistoryRepository.getRecords(context).size

    @JavascriptInterface
    fun openHistory() {
        mainHandler.post { onOpenHistory() }
    }

    @JavascriptInterface
    fun shareResults(summary: String) {
        val clean = summary.trim()
        if (clean.isEmpty()) return
        mainHandler.post {
            try {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "AeroKit Internet Speed Test Results")
                    putExtra(Intent.EXTRA_TEXT, clean)
                }
                val chooser = Intent.createChooser(sendIntent, "Share Speed Test Results").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            } catch (_: Exception) {}
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SpeedTestScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val webBgColor = android.graphics.Color.parseColor("#070B14")
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showHistory by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        SpeedTestHistoryRepository.ensureLoaded(context)
    }
    val historyRecords by SpeedTestHistoryRepository.recordsFlow.collectAsStateWithLifecycle()

    BackHandler(enabled = showHistory) {
        showHistory = false
    }

    fun cleanupWebView(view: WebView?) {
        val target = view ?: webViewRef ?: return
        if (webViewRef == null && view != null) return
        webViewRef = null
        try {
            target.evaluateJavascript("if (window.cleanupSpeedTest) window.cleanupSpeedTest();", null)
            target.stopLoading()
            target.removeJavascriptInterface("AeroBridge")
            target.destroy()
        } catch (_: Exception) {}
    }

    DisposableEffect(Unit) {
        onDispose {
            cleanupWebView(null)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070B14))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF121C30).copy(alpha = 0.82f),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AeroActionIcon(
                    vector = AeroVectors.ArrowBack,
                    contentDescription = if (showHistory) "Back to Speed Test" else "Back",
                    tint = Color(0xFFF1F5F9),
                    modifier = Modifier.testTag("tool_back_button"),
                    onClick = {
                        if (showHistory) {
                            showHistory = false
                        } else {
                            webViewRef?.evaluateJavascript("if (window.cleanupSpeedTest) window.cleanupSpeedTest();", null)
                            onBackClick()
                        }
                    }
                )
                Spacer(modifier = Modifier.width(6.dp))
                AeroToolIcon(
                    tool = AeroTool.SPEED_TEST,
                    size = 38.dp,
                    cornerRadius = 12.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (showHistory) "Speed Test History" else "Internet Speed Test",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFF1F5F9),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (showHistory) {
                            "Local results & network trends"
                        } else {
                            "LibreSpeed · Live throughput & latency"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    onClick = { showHistory = !showHistory },
                    shape = RoundedCornerShape(14.dp),
                    color = if (showHistory) Color(0xFF5FA4FF).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (showHistory) Color(0xFF5FA4FF).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("speed_test_history_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (showHistory) AeroVectors.SpeedTest else AeroVectors.History,
                            contentDescription = if (showHistory) "Live Test" else "View History",
                            tint = if (showHistory) Color(0xFF5FA4FF) else Color(0xFFF1F5F9),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (showHistory) "Test" else "History (${historyRecords.size})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (showHistory) Color(0xFF5FA4FF) else Color(0xFFF1F5F9),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(webBgColor)
                        overScrollMode = WebView.OVER_SCROLL_NEVER
                        isHorizontalScrollBarEnabled = false
                        isVerticalScrollBarEnabled = false

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            setSupportZoom(false)
                            builtInZoomControls = false
                            displayZoomControls = false
                            cacheMode = WebSettings.LOAD_NO_CACHE
                        }

                        addJavascriptInterface(
                            AeroSpeedBridge(
                                context = ctx,
                                onOpenHistory = { showHistory = true }
                            ),
                            "AeroBridge"
                        )

                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val uri = request?.url ?: return super.shouldInterceptRequest(view, request)
                                if (uri.host != SPEEDTEST_HOST) {
                                    return super.shouldInterceptRequest(view, request)
                                }
                                val assetName = uri.path?.trimStart('/') ?: return null
                                val mime = when {
                                    assetName.endsWith(".html") -> "text/html"
                                    assetName.endsWith(".js") -> "application/javascript"
                                    else -> "text/plain"
                                }
                                return try {
                                    val stream = ctx.assets.open(assetName)
                                    WebResourceResponse(
                                        mime,
                                        "UTF-8",
                                        200,
                                        "OK",
                                        mapOf("Access-Control-Allow-Origin" to "*"),
                                        stream
                                    )
                                } catch (_: Exception) {
                                    null
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                view?.setBackgroundColor(webBgColor)
                            }
                        }

                        loadUrl("https://$SPEEDTEST_HOST/speedtest.html")
                        webViewRef = this
                    }
                },
                update = { view ->
                    view.setBackgroundColor(webBgColor)
                },
                onRelease = { view ->
                    cleanupWebView(view)
                }
            )

            androidx.compose.animation.AnimatedVisibility(
                visible = showHistory,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                LiquidGlassBackdrop(
                    modifier = Modifier.fillMaxSize()
                ) {
                    SpeedTestHistoryPanel(
                        records = historyRecords,
                        onDeleteRecord = { id ->
                            SpeedTestHistoryRepository.deleteRecord(context, id)
                        },
                        onClearHistory = {
                            SpeedTestHistoryRepository.clearHistory(context)
                        },
                        onRunTestClick = {
                            showHistory = false
                        }
                    )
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
                val body = try {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    conn.disconnect()
                }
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
