package com.example.ui.tools

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.util.Log
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.example.BuildConfig
import com.example.data.CalcHistoryEntry
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.logic.CalculatorLogic
import com.example.data.logic.UnitConverterLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import androidx.core.content.edit
import org.json.JSONObject

private val OP_SPLIT_REGEX = Regex("[+\\-×÷]")
private val BASIC_CALC_OPS = setOf("+", "-", "×", "÷")
private val BASIC_CALC_ROWS = listOf(
    listOf("C" to "clear", "⌫" to "back", "%" to "tok", "÷" to "op"),
    listOf("7" to "num", "8" to "num", "9" to "num", "×" to "op"),
    listOf("4" to "num", "5" to "num", "6" to "num", "−" to "op"),
    listOf("1" to "num", "2" to "num", "3" to "num", "+" to "op"),
    listOf("00" to "num", "0" to "num", "." to "num", "=" to "eq"),
)

@Composable
fun BasicCalculatorTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("basic_calculator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var expr by remember { mutableStateOf("") }
    var justEvaluated by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var historyOpen by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(vm.storage.loadCalcHistory()) }

    val preview = remember(expr) { if (expr.isNotEmpty()) CalculatorLogic.evaluateForLivePreview(expr).orEmpty() else "0" }
    val displayResult = if (error != null) "Error" else preview.ifEmpty { "0" }

    val exprScroll = rememberScrollState()
    val resScroll = rememberScrollState()
    LaunchedEffect(expr, displayResult) {
        exprScroll.scrollTo(exprScroll.maxValue)
        resScroll.scrollTo(resScroll.maxValue)
    }

    fun append(token: String) {
        vm.haptic(8L)
        error = null
        val isOp = token in BASIC_CALC_OPS
        if (justEvaluated && !isOp) {
            expr = if (token == ".") "0." else token
            justEvaluated = false
            return
        }
        justEvaluated = false
        expr = when {
            isOp -> {
                if (expr.isEmpty() && token != "-") expr
                else if (expr.isNotEmpty() && expr.last() in charArrayOf('+', '-', '×', '÷')) expr.dropLast(1) + token
                else expr + token
            }
            token == "." -> {
                val lastNum = expr.split(OP_SPLIT_REGEX).lastOrNull().orEmpty()
                if (lastNum.contains('.')) expr else expr + if (lastNum.isEmpty()) "0." else "."
            }
            token == "%" -> {
                if (expr.isEmpty() || expr.last() in charArrayOf('+', '-', '×', '÷', '%')) expr else "$expr%"
            }
            else -> expr + token
        }
    }

    fun evaluate() {
        if (expr.isBlank()) return
        try {
            val valNum = CalculatorLogic.evaluateArithmeticExpression(expr)
            val fmt = UnitConverterLogic.formatValue(valNum, 8)
            val nextHist = (listOf(CalcHistoryEntry(expr, fmt)) + history).take(25)
            history = nextHist
            vm.storage.saveCalcHistory(nextHist)
            expr = fmt
            justEvaluated = true
            error = null
            vm.haptic(14L)
        } catch (e: Exception) {
            error = e.message ?: "Invalid expression"
            vm.showToast("Invalid expression", ToastTone.ERROR)
        }
    }

    val rows = BASIC_CALC_ROWS

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp)) {
        ToolScreenHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
        )

        // Flexible Display Area
        AeroCard(modifier = Modifier.weight(0.38f).fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.Bottom, modifier = Modifier.fillMaxSize()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surface2)
                            .border(1.dp, c.divider, RoundedCornerShape(12.dp))
                            .clickable { historyOpen = true },
                    ) {
                        Icon(Icons.Outlined.History, contentDescription = "Tape history", tint = c.ink, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f).horizontalScroll(exprScroll), contentAlignment = Alignment.CenterEnd) {
                        Text(
                            text = expr.ifEmpty { " " },
                            color = c.muted,
                            fontFamily = AeroMono,
                            fontSize = 18.sp,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CopyButton(text = preview.ifEmpty { expr }.ifEmpty { "0" }, onCopy = { vm.copyText(it) }, label = "Copy")
                    Spacer(Modifier.width(12.dp))
                    Box(modifier = Modifier.weight(1f).horizontalScroll(resScroll), contentAlignment = Alignment.CenterEnd) {
                        Text(
                            text = displayResult,
                            color = if (error != null) c.accent else c.ink,
                            fontFamily = AeroMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = when {
                                displayResult.length <= 7 -> 44.sp
                                displayResult.length <= 10 -> 36.sp
                                displayResult.length <= 14 -> 28.sp
                                else -> 22.sp
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Responsive Keypad
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(0.62f).fillMaxWidth()) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f).fillMaxWidth()) {
                    row.forEach { (label, kind) ->
                        val bg = when (kind) {
                            "eq" -> c.accent
                            "num" -> c.surface
                            else -> c.surface2
                        }
                        val fg = when (kind) {
                            "eq" -> c.onAccent
                            "clear" -> c.accent
                            else -> c.ink
                        }
                        val bdr = if (kind == "eq") c.accent else c.divider
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(14.dp))
                                .background(bg)
                                .border(1.dp, bdr, RoundedCornerShape(14.dp))
                                .clickable {
                                    when (kind) {
                                        "clear" -> { expr = ""; error = null; justEvaluated = false; vm.haptic(10L) }
                                        "back" -> { expr = expr.dropLast(1); error = null; justEvaluated = false; vm.haptic(8L) }
                                        "eq" -> evaluate()
                                        else -> append(if (label == "−") "-" else label)
                                    }
                                },
                        ) {
                            Text(label, color = fg, fontFamily = AeroMono, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars))
    }

    if (historyOpen) {
        AlertDialog(
            onDismissRequest = { historyOpen = false },
            containerColor = c.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Tape History", color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Row {
                        if (history.isNotEmpty()) {
                            IconButton(onClick = { history = emptyList(); vm.storage.saveCalcHistory(emptyList()) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear tape", tint = c.accent)
                            }
                        }
                        IconButton(onClick = { historyOpen = false }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close", tint = c.muted)
                        }
                    }
                }
            },
            text = {
                if (history.isEmpty()) {
                    Text("Evaluated expressions appear here. Tap any entry to reuse its result.", color = c.muted, fontFamily = AeroSans, fontSize = 13.sp)
                } else {
                    Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                        history.forEachIndexed { i, h ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expr = h.result
                                        justEvaluated = false
                                        error = null
                                        historyOpen = false
                                    }
                                    .padding(vertical = 10.dp),
                            ) {
                                Text(h.expr, color = c.muted, fontFamily = AeroMono, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                Text("= ${h.result}", color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                            if (i < history.lastIndex) HorizontalDivider(color = c.divider)
                        }
                    }
                }
            },
            confirmButton = {},
        )
    }
}

private const val SCI_CALC_TAG = "AeroSciWebView"
private const val SCI_CALC_DOMAIN = "appassets.androidplatform.net"
private const val SCI_CALC_URL = "https://$SCI_CALC_DOMAIN/assets/calculator.html"
private const val SCI_CALC_PREFS = "aerokit_sci_calc"
private const val SCI_CALC_STATE_KEY = "workspace_state"
private const val MAX_CALC_STATE_CHARS = 512 * 1024
private const val MAX_CALC_COPY_CHARS = 4 * 1024

private fun buildCalcHostConfigJson(
    isDark: Boolean,
    reducedMotion: Boolean,
    hapticsEnabled: Boolean,
): String = JSONObject().apply {
    put("darkTheme", isDark)
    put("embedded", false)
    put("reducedMotion", reducedMotion)
    put("hapticsEnabled", hapticsEnabled)
    put("appVersion", BuildConfig.VERSION_NAME)
}.toString()

private class AeroCalcJsBridge(
    context: Context,
    private val getConfigJson: () -> String,
    private val onCopyResult: (String) -> Unit,
    private val onKeyFeedback: (Boolean) -> Unit,
) {
    private val prefs = context.applicationContext.getSharedPreferences(SCI_CALC_PREFS, Context.MODE_PRIVATE)

    @JavascriptInterface
    fun getHostConfigJson(): String = getConfigJson()

    @JavascriptInterface
    fun loadStateJson(): String = prefs.getString(SCI_CALC_STATE_KEY, "").orEmpty()

    @JavascriptInterface
    fun saveStateJson(raw: String?) {
        if (raw.isNullOrEmpty() || raw.length > MAX_CALC_STATE_CHARS) return
        prefs.edit { putString(SCI_CALC_STATE_KEY, raw) }
    }

    @JavascriptInterface
    fun copyResultText(text: String?) {
        val clean = text?.trim()?.take(MAX_CALC_COPY_CHARS).orEmpty()
        if (clean.isNotEmpty()) onCopyResult(clean)
    }

    @JavascriptInterface
    fun triggerKeyFeedback(isPrimary: Boolean) {
        onKeyFeedback(isPrimary)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ScientificCalculatorTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("scientific_calculator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val prefs by vm.themePrefs.collectAsStateWithLifecycle()

    val isDark = c.isDark
    val reducedMotion = prefs.reducedMotion
    val hapticsEnabled = prefs.hapticFeedback
    val bgArgb = c.bg.toArgb()

    val latestConfigJson by rememberUpdatedState(
        buildCalcHostConfigJson(isDark, reducedMotion, hapticsEnabled)
    )
    val latestCopy by rememberUpdatedState<(String) -> Unit> { text -> vm.copyText(text) }
    val latestHaptic by rememberUpdatedState<(Boolean) -> Unit> { isPrimary ->
        vm.haptic(if (isPrimary) 12L else 7L)
    }

    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var retryToken by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
        ToolScreenHeader(
            title = tool.name,
            subtitle = "AeroSci Engine",
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.bg)
                .border(1.dp, c.divider, RoundedCornerShape(16.dp)),
        ) {
            if (loadError == null) {
                key(retryToken) {
                    AndroidView(
                        factory = { context ->
                            val assetLoader = WebViewAssetLoader.Builder()
                                .setDomain(SCI_CALC_DOMAIN)
                                .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
                                .build()

                            WebView(context).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                setBackgroundColor(bgArgb)

                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    setSupportZoom(false)
                                }

                                addJavascriptInterface(
                                    AeroCalcJsBridge(
                                        context = context,
                                        getConfigJson = { latestConfigJson },
                                        onCopyResult = { text -> post { latestCopy(text) } },
                                        onKeyFeedback = { primary -> post { latestHaptic(primary) } },
                                    ),
                                    "AeroCalcBridge",
                                )

                                webChromeClient = object : WebChromeClient() {
                                    override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                                        val detail = "${msg.message()} (${msg.sourceId()}:${msg.lineNumber()})"
                                        when (msg.messageLevel()) {
                                            ConsoleMessage.MessageLevel.ERROR -> Log.e(SCI_CALC_TAG, detail)
                                            ConsoleMessage.MessageLevel.WARNING -> Log.w(SCI_CALC_TAG, detail)
                                            else -> Log.d(SCI_CALC_TAG, detail)
                                        }
                                        return true
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun shouldInterceptRequest(
                                        view: WebView,
                                        request: WebResourceRequest,
                                    ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        val target = request?.url?.toString().orEmpty()
                                        return !target.startsWith("https://$SCI_CALC_DOMAIN/assets/")
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        val cfgLiteral = JSONObject.quote(latestConfigJson)
                                        view?.evaluateJavascript(
                                            "if(window.applyAeroHostConfig){window.applyAeroHostConfig($cfgLiteral);}",
                                            null,
                                        )
                                        isLoading = false
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?,
                                    ) {
                                        super.onReceivedError(view, request, error)
                                        if (request?.isForMainFrame == true) {
                                            val desc = error?.description?.toString().orEmpty().ifBlank { "Unable to load calculator" }
                                            Log.e(SCI_CALC_TAG, "Main frame load error (${error?.errorCode}): $desc")
                                            isLoading = false
                                            loadError = desc
                                        }
                                    }

                                    override fun onReceivedHttpError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        errorResponse: WebResourceResponse?,
                                    ) {
                                        super.onReceivedHttpError(view, request, errorResponse)
                                        if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 400) {
                                            val status = errorResponse?.statusCode ?: 0
                                            Log.e(SCI_CALC_TAG, "Main frame HTTP error $status for ${request.url}")
                                            isLoading = false
                                            loadError = "Calculator asset failed to load (HTTP $status)."
                                        }
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: RenderProcessGoneDetail?,
                                    ): Boolean {
                                        val crashed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            detail?.didCrash() == true
                                        } else {
                                            false
                                        }
                                        Log.e(SCI_CALC_TAG, "WebView render process gone (crashed=$crashed)")
                                        isLoading = false
                                        loadError = if (crashed) {
                                            "Calculator renderer crashed. Tap Retry to reload."
                                        } else {
                                            "Calculator renderer was stopped by the system. Tap Retry to reload."
                                        }
                                        view?.destroy()
                                        return true
                                    }
                                }

                                loadUrl(SCI_CALC_URL)
                            }
                        },
                        update = { webView ->
                            webView.setBackgroundColor(bgArgb)
                            if (!isLoading) {
                                val cfgLiteral = JSONObject.quote(latestConfigJson)
                                webView.evaluateJavascript(
                                    "if(window.applyAeroHostConfig){window.applyAeroHostConfig($cfgLiteral);}",
                                    null,
                                )
                            }
                        },
                        onRelease = { webView ->
                            webView.removeJavascriptInterface("AeroCalcBridge")
                            webView.stopLoading()
                            webView.destroy()
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (isLoading) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize().background(c.bg),
                    ) {
                        CircularProgressIndicator(color = c.accent, strokeWidth = 2.5.dp)
                    }
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxSize().background(c.surface).padding(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Scientific Calculator unavailable",
                        color = c.ink,
                        fontFamily = AeroSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = loadError ?: "Unable to load the bundled calculator engine.",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    AeroButton(
                        text = "Retry",
                        variant = AeroButtonVariant.ACCENT,
                        onClick = {
                            loadError = null
                            isLoading = true
                            retryToken++
                        },
                        modifier = Modifier.testTag("sci_calc_retry_button"),
                    )
                }
            }
        }
        Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars))
    }
}

@Composable
fun PercentageCalculatorTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("percentage_calculator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var mode by remember { mutableIntStateOf(0) }
    var rawA by remember { mutableStateOf("20") }
    var rawB by remember { mutableStateOf("250") }

    val outcome = remember(mode, rawA, rawB) { CalculatorLogic.calculatePercentage(mode, rawA, rawB) }

    val (labelA, labelB) = when (mode) {
        0 -> "Percentage (%)" to "Of Value (Y)"
        1 -> "Part (X)" to "Whole (Y)"
        else -> "Initial Value" to "Final Value"
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            AeroChip("X% of Y", mode == 0, { mode = 0 })
            AeroChip("X / Y %", mode == 1, { mode = 1 })
            AeroChip("% Change", mode == 2, { mode = 2 })
        }

        AeroCard {
            AeroTextField(value = rawA, onValueChange = { rawA = it }, label = labelA, mono = true)
            Spacer(Modifier.height(12.dp))
            AeroTextField(value = rawB, onValueChange = { rawB = it }, label = labelB, mono = true)
        }

        AeroCard {
            Text(outcome.answerLabel.uppercase(), color = c.muted, fontFamily = AeroMono, fontSize = 11.sp, letterSpacing = 0.8.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                outcome.answerValue,
                color = if (outcome.errorMessage != null) c.accent else c.ink,
                fontFamily = AeroDot,
                fontWeight = FontWeight.Bold,
                fontSize = 42.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(outcome.summary, color = c.muted, fontFamily = AeroSans, fontSize = 13.5.sp)
            Spacer(Modifier.height(12.dp))
            CopyButton(text = outcome.answerValue, onCopy = { vm.copyText(it) }, label = "Copy Result")
        }
    }
}

@Composable
fun AgeCalculatorTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("age_calculator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var year by remember { mutableStateOf("2000") }
    var month by remember { mutableStateOf("1") }
    var day by remember { mutableStateOf("15") }

    val breakdown = remember(year, month, day) {
        val y = year.toIntOrNull() ?: return@remember null
        val m = month.toIntOrNull() ?: return@remember null
        val d = day.toIntOrNull() ?: return@remember null
        CalculatorLogic.calculateAgeBreakdown(y, m, d)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            AeroSectionHeader("Date of Birth")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroTextField(value = year, onValueChange = { year = it.filter(Char::isDigit).take(4) }, label = "Year", mono = true, modifier = Modifier.weight(1.3f))
                AeroTextField(value = month, onValueChange = { month = it.filter(Char::isDigit).take(2) }, label = "Month", mono = true, modifier = Modifier.weight(1f))
                AeroTextField(value = day, onValueChange = { day = it.filter(Char::isDigit).take(2) }, label = "Day", mono = true, modifier = Modifier.weight(1f))
            }
        }

        if (breakdown == null) {
            AeroCard {
                Text("Enter a valid date of birth (1900 to today).", color = c.accent, fontFamily = AeroMono, fontSize = 12.5.sp)
            }
        } else {
            AeroCard {
                AeroSectionHeader("Exact Age")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("Years", "${breakdown.years}", Modifier.weight(1f))
                    StatTile("Months", "${breakdown.months}", Modifier.weight(1f))
                    StatTile("Days", "${breakdown.days}", Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile("Total Days", "%,d".format(breakdown.totalDays), Modifier.weight(1f))
                    StatTile("Next Birthday", if (breakdown.daysUntilNextBirthday == 0L) "Today!" else "${breakdown.daysUntilNextBirthday}d", Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val c = AeroTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface2)
            .border(1.dp, c.divider, RoundedCornerShape(12.dp))
            .padding(vertical = 12.dp, horizontal = 8.dp),
    ) {
        Text(value, color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1, textAlign = TextAlign.Center)
        Spacer(Modifier.height(2.dp))
        Text(label.uppercase(), color = c.muted, fontFamily = AeroMono, fontSize = 9.5.sp, letterSpacing = 0.6.sp, maxLines = 1)
    }
}
