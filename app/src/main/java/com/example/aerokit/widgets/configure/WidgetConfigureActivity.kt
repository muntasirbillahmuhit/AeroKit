package com.example.aerokit.widgets.configure

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.aerokit.data.ThemePreferencesRepository
import com.example.aerokit.data.WidgetConfig
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroTopBar
import com.example.aerokit.ui.theme.AeroKitTheme
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.widgets.glance.*
import com.example.aerokit.widgets.providers.DigitalClockAppWidgetProvider
import kotlinx.coroutines.launch

class WidgetConfigureActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            Log.w(TAG, "Missing valid EXTRA_APPWIDGET_ID; cancelling widget configuration.")
            finish()
            return
        }

        val appWidgetManager = AppWidgetManager.getInstance(this)
        val appWidgetInfo = appWidgetManager.getAppWidgetInfo(appWidgetId)
        val providerClassName = appWidgetInfo?.provider?.className.orEmpty()
        if (appWidgetInfo == null || providerClassName.isBlank()) {
            Log.w(TAG, "No AppWidgetProviderInfo found for appWidgetId=$appWidgetId")
            Toast.makeText(this, "Widget instance could not be found.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val isUniversal = providerClassName.endsWith("UniversalWidgetReceiver")
        val isClock = providerClassName.endsWith("DigitalClockAppWidgetProvider")
        val existingConfig = WidgetDataRepository.getWidgetConfig(this, appWidgetId)
        ThemePreferencesRepository.ensureLoaded(this)

        setContent {
            val themePrefs by ThemePreferencesRepository.preferencesFlow.collectAsStateWithLifecycle()
            val darkTheme = ThemePreferencesRepository.resolveDarkTheme(themePrefs.themeMode, isSystemInDarkTheme())
            var errorMessage by remember { mutableStateOf<String?>(null) }
            var isSaving by remember { mutableStateOf(false) }

            AeroKitTheme(
                darkTheme = darkTheme,
                dynamicColor = themePrefs.dynamicColor
            ) {
                val palette = AeroThemeTokens.palette
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.background)
                ) {
                    ConfigureScreen(
                        initialConfig = existingConfig,
                        showToolSelector = isUniversal,
                        showClockOptions = isClock,
                        errorMessage = errorMessage,
                        isSaving = isSaving,
                        onSave = { config ->
                            if (isSaving) return@ConfigureScreen
                            isSaving = true
                            errorMessage = null
                            WidgetDataRepository.saveWidgetConfig(this@WidgetConfigureActivity, appWidgetId, config)
                            applyAndFinish(
                                providerClassName = providerClassName,
                                onError = { msg ->
                                    isSaving = false
                                    errorMessage = msg
                                }
                            )
                        },
                        onReset = {
                            if (isSaving) return@ConfigureScreen
                            isSaving = true
                            errorMessage = null
                            WidgetDataRepository.removeWidgetConfig(this@WidgetConfigureActivity, appWidgetId)
                            WidgetDataRepository.saveWidgetConfig(this@WidgetConfigureActivity, appWidgetId, WidgetConfig())
                            applyAndFinish(
                                providerClassName = providerClassName,
                                onError = { msg ->
                                    isSaving = false
                                    errorMessage = msg
                                }
                            )
                        },
                        onCancel = { finish() }
                    )
                }
            }
        }
    }

    private fun applyAndFinish(
        providerClassName: String,
        onError: (String) -> Unit
    ) {
        lifecycleScope.launch {
            val result = applyWidgetUpdate(this@WidgetConfigureActivity, appWidgetId, providerClassName)
            if (result.isSuccess) {
                val resultValue = Intent().apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                setResult(Activity.RESULT_OK, resultValue)
                finish()
            } else {
                val reason = result.exceptionOrNull()?.localizedMessage
                    ?: "Failed to update widget."
                setResult(Activity.RESULT_CANCELED)
                onError("Unable to apply configuration ($reason). Please retry.")
            }
        }
    }

    companion object {
        private const val TAG = "WidgetConfigureActivity"

        internal suspend fun applyWidgetUpdate(
            context: Context,
            appWidgetId: Int,
            providerClassName: String
        ): Result<Unit> {
            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
                return Result.failure(IllegalArgumentException("Invalid appWidgetId"))
            }
            if (providerClassName.isBlank()) {
                return Result.failure(IllegalArgumentException("Missing provider class name"))
            }
            return try {
                val mgr = AppWidgetManager.getInstance(context)
                if (providerClassName.endsWith("DigitalClockAppWidgetProvider")) {
                    DigitalClockAppWidgetProvider.updateWidget(context, mgr, appWidgetId)
                } else {
                    val glanceMgr = GlanceAppWidgetManager(context)
                    val glanceId = glanceMgr.getGlanceIdBy(appWidgetId)
                    when {
                        providerClassName.endsWith("BatteryWidgetReceiver") ->
                            BatteryGlanceWidget().update(context, glanceId)
                        providerClassName.endsWith("StorageWidgetReceiver") ->
                            StorageGlanceWidget().update(context, glanceId)
                        providerClassName.endsWith("NetworkWidgetReceiver") ->
                            NetworkGlanceWidget().update(context, glanceId)
                        providerClassName.endsWith("CountdownTimerWidgetReceiver") ->
                            CountdownTimerGlanceWidget().update(context, glanceId)
                        providerClassName.endsWith("UniversalWidgetReceiver") ->
                            UniversalConfigurableGlanceWidget().update(context, glanceId)
                        else ->
                            UniversalConfigurableGlanceWidget().update(context, glanceId)
                    }
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to apply widget configuration for id=$appWidgetId provider=$providerClassName", e)
                Result.failure(e)
            }
        }
    }
}

@Composable
fun ConfigureScreen(
    initialConfig: WidgetConfig,
    modifier: Modifier = Modifier,
    showToolSelector: Boolean = true,
    showClockOptions: Boolean = false,
    errorMessage: String? = null,
    isSaving: Boolean = false,
    onSave: (WidgetConfig) -> Unit,
    onReset: () -> Unit,
    onCancel: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    var selectedTool by remember { mutableStateOf(initialConfig.selectedTool) }
    var selectedTheme by remember { mutableStateOf(initialConfig.theme) }
    var selectedAccent by remember { mutableStateOf(initialConfig.accentColor) }
    var selectedLayout by remember { mutableStateOf(initialConfig.layoutMode) }
    var showDate by remember { mutableStateOf(initialConfig.showDate) }
    var showSeconds by remember { mutableStateOf(initialConfig.showSeconds) }
    var use24Hour by remember { mutableStateOf(initialConfig.use24Hour) }
    var customTitle by remember { mutableStateOf(initialConfig.title) }

    val tools = listOf(
        "calculator" to "CALCULATOR",
        "stopwatch" to "STOPWATCH",
        "timer" to "TIMER",
        "battery" to "BATTERY",
        "storage" to "STORAGE",
        "network" to "NETWORK",
        "notes" to "NOTES",
        "todo" to "TASKS"
    )

    val themes = listOf(
        "system" to "SYSTEM",
        "dark" to "DARK",
        "light" to "LIGHT"
    )

    val layouts = listOf(
        "auto" to "AUTO",
        "compact" to "COMPACT",
        "expanded" to "EXPANDED"
    )

    val accents = listOf(
        "red" to "NOTHING RED",
        "white" to "MONOCHROME",
        "gray" to "MINIMAL GRAY"
    )

    Column(modifier = modifier.fillMaxSize()) {
        AeroTopBar(
            title = "Widget Setup",
            subtitle = "INSTANCE CONFIGURATION",
            onBackClick = onCancel
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            if (!errorMessage.isNullOrBlank()) {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = palette.accent,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.accent
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            if (showToolSelector) {
                SectionLabel("PRIMARY TOOL")
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    tools.chunked(2).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { (key, label) ->
                                SelectableChip(
                                    label = label,
                                    selected = selectedTool == key,
                                    onClick = { selectedTool = key },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                AeroDivider()
                Spacer(modifier = Modifier.height(18.dp))
            }

            SectionLabel("APPEARANCE MODE")
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                themes.forEach { (key, label) ->
                    SelectableChip(
                        label = label,
                        selected = selectedTheme == key,
                        onClick = { selectedTheme = key },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            AeroDivider()
            Spacer(modifier = Modifier.height(18.dp))

            SectionLabel("LAYOUT DENSITY")
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                layouts.forEach { (key, label) ->
                    SelectableChip(
                        label = label,
                        selected = selectedLayout == key,
                        onClick = { selectedLayout = key },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (showClockOptions) {
                Spacer(modifier = Modifier.height(18.dp))
                AeroDivider()
                Spacer(modifier = Modifier.height(18.dp))

                SectionLabel("DISPLAY PREFERENCES")
                Spacer(modifier = Modifier.height(8.dp))
                AeroCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ToggleOptionRow("Show Date", showDate) { showDate = it }
                        AeroDivider()
                        ToggleOptionRow("Show Seconds", showSeconds) { showSeconds = it }
                        AeroDivider()
                        ToggleOptionRow("Force 24-Hour Time", use24Hour) { use24Hour = it }
                    }
                }
            }

            if (!showClockOptions) {
                Spacer(modifier = Modifier.height(18.dp))
                AeroDivider()
                Spacer(modifier = Modifier.height(18.dp))

                SectionLabel("ACCENT HIGHLIGHT")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    accents.forEach { (key, label) ->
                        SelectableChip(
                            label = label,
                            selected = selectedAccent == key,
                            onClick = { selectedAccent = key },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            AeroDivider()
            Spacer(modifier = Modifier.height(18.dp))

            SectionLabel("HEADER LABEL (OPTIONAL)")
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = customTitle,
                onValueChange = { customTitle = it },
                placeholder = { Text("e.g. FOCUS // LAB", color = palette.textSecondary) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(8.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                Column {
                    Text(
                        text = "LIVE PREVIEW",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.accent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val displayTitle = if (customTitle.isNotBlank()) customTitle.uppercase()
                    else if (showClockOptions) "AEROKIT // CLOCK"
                    else "AEROKIT // ${selectedTool.uppercase()}"
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Mode: ${selectedTheme.uppercase()} · Layout: ${selectedLayout.uppercase()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            AeroPrimaryButton(
                onClick = {
                    onSave(
                        WidgetConfig(
                            theme = selectedTheme,
                            accentColor = selectedAccent,
                            selectedTool = selectedTool,
                            title = customTitle,
                            layoutMode = selectedLayout,
                            showDate = showDate,
                            showSeconds = showSeconds,
                            use24Hour = use24Hour
                        )
                    )
                },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isSaving) "APPLYING..." else "APPLY CONFIGURATION")
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onReset,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "RESET TO DEFAULTS",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.textSecondary
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val palette = AeroThemeTokens.palette
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = AeroMonoFontFamily,
            fontWeight = FontWeight.Bold
        ),
        color = palette.textSecondary
    )
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) palette.surfaceSecondary else palette.surface)
            .border(
                width = 1.dp,
                color = if (selected) palette.accent else palette.divider,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AeroMonoFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) palette.accent else palette.textPrimary
        )
    }
}

@Composable
private fun ToggleOptionRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textPrimary
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
