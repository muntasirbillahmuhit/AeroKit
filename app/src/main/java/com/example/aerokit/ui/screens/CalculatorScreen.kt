package com.example.aerokit.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.ui.components.AeroTopBar
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroDarkTheme

private class CalcHapticsBridge(private val context: Context) {
    @JavascriptInterface
    fun triggerKeyFeedback(isPrimary: Boolean) {
        if (isPrimary) {
            AeroHaptics.click(context)
        } else {
            AeroHaptics.tick(context)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CalculatorScreen(
    onBackClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val darkTheme = LocalAeroDarkTheme.current
    val bgInt = palette.background.toArgb()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isLoaded by remember { mutableStateOf(false) }
    var webLoadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(context) {
        FavoritesRepository.ensureLoaded(context)
    }
    val favoriteIds by FavoritesRepository.favoriteIdsFlow.collectAsStateWithLifecycle()

    LaunchedEffect(darkTheme, isLoaded, webViewRef) {
        val view = webViewRef ?: return@LaunchedEffect
        if (isLoaded) {
            view.evaluateJavascript(
                "if (window.applyAeroTheme) window.applyAeroTheme($darkTheme);",
                null
            )
        }
    }

    fun cleanupCalculatorWebView(target: WebView?) {
        val view = target ?: return
        if (webViewRef !== view) return
        webViewRef = null
        isLoaded = false
        try {
            view.removeJavascriptInterface("AeroCalcHaptics")
            view.stopLoading()
            view.webViewClient = WebViewClient()
            view.destroy()
        } catch (e: Exception) {
            Log.w("CalculatorScreen", "Error while destroying calculator WebView", e)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cleanupCalculatorWebView(webViewRef)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .navigationBarsPadding()
    ) {
        if (onBackClick != null) {
            AeroTopBar(
                title = "Scientific Calculator",
                subtitle = "FX-991CW PRECISION ENGINE",
                tool = AeroTool.SCIENTIFIC_CALCULATOR,
                onBackClick = onBackClick,
                isFavorite = favoriteIds.contains("scientific_calculator"),
                onToggleFavorite = {
                    FavoritesRepository.toggleFavorite(context, "scientific_calculator")
                },
                actions = {
                    PinWidgetTopBarAction(tool = AeroTool.SCIENTIFIC_CALCULATOR)
                }
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (onBackClick == null) Modifier.systemBarsPadding() else Modifier)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(bgInt)
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false
                        overScrollMode = WebView.OVER_SCROLL_NEVER

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowContentAccess = false
                            @Suppress("DEPRECATION")
                            allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            allowUniversalAccessFromFileURLs = false
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            setSupportZoom(false)
                            builtInZoomControls = false
                            displayZoomControls = false
                            cacheMode = WebSettings.LOAD_DEFAULT
                        }

                        addJavascriptInterface(
                            CalcHapticsBridge(ctx.applicationContext),
                            "AeroCalcHaptics"
                        )

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val url = request?.url?.toString().orEmpty()
                                return !url.startsWith("file:///android_asset/")
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                view?.setBackgroundColor(bgInt)
                                isLoaded = true
                                webLoadError = null
                                view?.evaluateJavascript(
                                    "if (window.applyAeroTheme) window.applyAeroTheme($darkTheme);",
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
                                    webLoadError = "Unable to load calculator engine: ${error?.description ?: "Display error"}."
                                }
                            }
                        }

                        loadUrl("file:///android_asset/calculator.html")
                        webViewRef = this
                    }
                },
                update = { webView ->
                    webView.setBackgroundColor(bgInt)
                },
                onRelease = { webView ->
                    cleanupCalculatorWebView(webView)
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
        }
    }
}
