package com.example.aerokit.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.R
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.SpeedTestHistoryRepository
import com.example.aerokit.data.SpeedTestRecord
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroDialog
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroTopBar
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroDarkTheme
import com.example.aerokit.ui.theme.LocalAeroDynamicColor
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

private const val SPEEDTEST_HOST = "appassets.aerokit.local"

private fun Color.toCssHex(): String = String.format(Locale.US, "#%06X", toArgb() and 0xFFFFFF)

internal fun buildSpeedTestThemeJson(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    colorScheme: ColorScheme
): String {
    return JSONObject().apply {
        put("darkTheme", darkTheme)
        put("dynamicColor", dynamicColor)
        put("bgTop", colorScheme.background.toCssHex())
        put("bgMid", colorScheme.surface.toCssHex())
        put("bgBot", colorScheme.surfaceVariant.toCssHex())
        put("primary", colorScheme.primary.toCssHex())
        put("secondary", colorScheme.secondary.toCssHex())
        put("tertiary", colorScheme.tertiary.toCssHex())
        put("error", colorScheme.error.toCssHex())
    }.toString()
}

private class AeroSpeedBridge(
    private val context: Context,
    private val themeJsonRef: AtomicReference<String>,
    private val onOpenHistory: () -> Unit,
    private val onShareError: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun getThemeConfigJson(): String = themeJsonRef.get()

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
        } catch (e: Exception) {
            Log.w("AeroSpeedBridge", "Unable to inspect network connectivity state", e)
            JSONObject().apply {
                put("connected", false)
                put("transport", "Unavailable")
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
            } catch (e: Exception) {
                Log.w("AeroSpeedBridge", "Unable to launch share sheet for speed test results", e)
                onShareError("No compatible app found to share speed test results.")
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SpeedTestScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val darkTheme = LocalAeroDarkTheme.current
    val dynamicColor = LocalAeroDynamicColor.current
    val colorScheme = MaterialTheme.colorScheme
    val themeConfigJson = remember(darkTheme, dynamicColor, colorScheme) {
        buildSpeedTestThemeJson(
            darkTheme = darkTheme,
            dynamicColor = dynamicColor,
            colorScheme = colorScheme
        )
    }
    val themeJsonRef = remember { AtomicReference(themeConfigJson) }
    themeJsonRef.set(themeConfigJson)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isWebPageLoaded by remember { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var showInfoDialog by rememberSaveable { mutableStateOf(false) }
    var webLoadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        SpeedTestHistoryRepository.ensureLoaded(context)
        FavoritesRepository.ensureLoaded(context)
    }
    val historyRecords by SpeedTestHistoryRepository.recordsFlow.collectAsStateWithLifecycle()
    val favoriteIds by FavoritesRepository.favoriteIdsFlow.collectAsStateWithLifecycle()

    LaunchedEffect(themeConfigJson, isWebPageLoaded, webViewRef) {
        val view = webViewRef ?: return@LaunchedEffect
        if (isWebPageLoaded) {
            view.evaluateJavascript("if (window.applyAeroTheme) window.applyAeroTheme($themeConfigJson);", null)
        }
    }

    BackHandler(enabled = showHistory) {
        showHistory = false
    }

    fun cleanupWebView(view: WebView?) {
        val target = view ?: webViewRef ?: return
        if (webViewRef == null && view != null) return
        webViewRef = null
        isWebPageLoaded = false
        try {
            target.evaluateJavascript("if (window.cleanupSpeedTest) window.cleanupSpeedTest();", null)
            target.stopLoading()
            target.removeJavascriptInterface("AeroBridge")
            target.destroy()
        } catch (e: Exception) {
            Log.w("SpeedTestScreen", "Error while cleaning up SpeedTest WebView", e)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cleanupWebView(null)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            AeroTopBar(
                title = if (showHistory) "Speed Test History" else "Internet Speed Test",
                subtitle = if (showHistory) "LOCAL METRICS & TRENDS" else "LIBRESPEED TELEMETRY",
                tool = AeroTool.SPEED_TEST,
                onBackClick = {
                    if (showHistory) {
                        showHistory = false
                    } else {
                        webViewRef?.evaluateJavascript("if (window.cleanupSpeedTest) window.cleanupSpeedTest();", null)
                        onBackClick()
                    }
                },
                isFavorite = favoriteIds.contains("speed_test"),
                onToggleFavorite = { FavoritesRepository.toggleFavorite(context, "speed_test") },
                actions = {
                    AeroActionIcon(
                        vector = AeroVectors.Info,
                        contentDescription = "Speed test limitations",
                        onClick = { showInfoDialog = true }
                    )
                    PinWidgetTopBarAction(tool = AeroTool.SPEED_TEST)
                    val historyBg = if (showHistory) palette.textPrimary else palette.surfaceSecondary
                    val historyFg = if (showHistory) {
                        if (darkTheme) Color(0xFF101010) else Color.White
                    } else {
                        palette.textPrimary
                    }
                    Surface(
                        onClick = { showHistory = !showHistory },
                        shape = RoundedCornerShape(10.dp),
                        color = historyBg,
                        border = BorderStroke(1.dp, if (showHistory) palette.textPrimary else palette.divider),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("speed_test_history_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (showHistory) AeroVectors.SpeedTest else AeroVectors.History,
                                contentDescription = if (showHistory) "Live Test" else "View History",
                                tint = historyFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (showHistory) "TEST" else "${historyRecords.size}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = historyFg,
                                maxLines = 1
                            )
                        }
                    }
                }
            )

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
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            overScrollMode = WebView.OVER_SCROLL_NEVER
                            isHorizontalScrollBarEnabled = false
                            isVerticalScrollBarEnabled = false

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                allowFileAccess = false
                                allowContentAccess = false
                                @Suppress("DEPRECATION")
                                allowFileAccessFromFileURLs = false
                                @Suppress("DEPRECATION")
                                allowUniversalAccessFromFileURLs = false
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
                                    themeJsonRef = themeJsonRef,
                                    onOpenHistory = { showHistory = true },
                                    onShareError = { msg -> webLoadError = msg }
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
                                    if (assetName !in setOf("speedtest.html", "speedtest.js", "speedtest_worker.js")) {
                                        return null
                                    }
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
                                            mapOf("Access-Control-Allow-Origin" to "https://$SPEEDTEST_HOST"),
                                            stream
                                        )
                                    } catch (_: Exception) {
                                        null
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    view?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    isWebPageLoaded = true
                                    webLoadError = null
                                    view?.evaluateJavascript(
                                        "if (window.applyAeroTheme) window.applyAeroTheme(${themeJsonRef.get()});",
                                        null
                                    )
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    super.onReceivedError(view, request, error)
                                    if (request?.isForMainFrame == true) {
                                        webLoadError = "Unable to load speed test engine: ${error?.description ?: "Network error"}."
                                    }
                                }
                            }

                            loadUrl("https://$SPEEDTEST_HOST/speedtest.html")
                            webViewRef = this
                        }
                    },
                    update = { view ->
                        view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    },
                    onRelease = { view ->
                        cleanupWebView(view)
                    }
                )

                webLoadError?.let { msg ->
                    AeroInfoNoticeCard(
                        text = msg,
                        isError = true,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(16.dp)
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showHistory,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(modifier = Modifier.fillMaxSize().background(palette.background)) {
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

        if (showInfoDialog) {
            AeroDialog(onDismissRequest = { showInfoDialog = false }) {
                Text(
                    text = "SPEED TEST NOTES",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.network_speed_test_disclaimer),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.size(14.dp))
                AeroPrimaryButton(
                    onClick = { showInfoDialog = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Close")
                }
            }
        }
    }
}

