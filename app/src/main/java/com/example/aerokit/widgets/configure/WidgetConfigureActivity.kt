package com.example.aerokit.widgets.configure

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroVectors
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.example.aerokit.data.WidgetConfig
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.theme.AeroKitTheme
import com.example.aerokit.ui.theme.LiquidGlassBackdrop
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import com.example.aerokit.widgets.glance.UniversalConfigurableGlanceWidget
import kotlinx.coroutines.launch

class WidgetConfigureActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Set result CANCELED by default so if user backs out, launcher cancels placement
        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val existingConfig = WidgetDataRepository.getWidgetConfig(this, appWidgetId)

        setContent {
            AeroKitTheme {
                LiquidGlassBackdrop {
                    ConfigureScreen(
                        initialConfig = existingConfig,
                        modifier = Modifier.systemBarsPadding(),
                        onSave = { config ->
                            WidgetDataRepository.saveWidgetConfig(this@WidgetConfigureActivity, appWidgetId, config)

                            val coroutineScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)
                            coroutineScope.launch {
                                try {
                                    val glanceId = GlanceAppWidgetManager(this@WidgetConfigureActivity).getGlanceIdBy(appWidgetId)
                                    UniversalConfigurableGlanceWidget().update(this@WidgetConfigureActivity, glanceId)
                                } catch (_: Exception) {}

                                val resultValue = Intent().apply {
                                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                }
                                setResult(Activity.RESULT_OK, resultValue)
                                finish()
                            }
                        },
                        onCancel = {
                            finish()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ConfigureScreen(
    initialConfig: WidgetConfig,
    modifier: Modifier = Modifier,
    onSave: (WidgetConfig) -> Unit,
    onCancel: () -> Unit
) {
    var selectedTool by remember { mutableStateOf(initialConfig.selectedTool) }
    var selectedTheme by remember { mutableStateOf(initialConfig.theme) }
    var selectedAccent by remember { mutableStateOf(initialConfig.accentColor) }
    var customTitle by remember { mutableStateOf(initialConfig.title) }

    val tools = listOf(
        "calculator" to "Calculator",
        "todo" to "Tasks & To-Do",
        "notes" to "Quick Notes",
        "battery" to "Battery & Device",
        "weather" to "Weather",
        "devtools" to "Developer Tools"
    )

    val themes = listOf(
        "system" to "System",
        "dark" to "Dark",
        "light" to "Light"
    )

    val colors = listOf(
        "blue" to Color(0xFF2F7FF5),
        "purple" to Color(0xFFAB47BC),
        "green" to Color(0xFF66BB6A),
        "orange" to Color(0xFFFFA726)
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text(
            text = "Configure AeroKit Widget",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            text = "Customize your home screen widget appearance and default tool.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Tool Selection
        Text(
            text = "Select Primary Tool",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tools.chunked(2).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (key, label) ->
                        LiquidGlassChip(
                            label = label,
                            selected = selectedTool == key,
                            onClick = { selectedTool = key },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Theme Selection
        Text(
            text = "Appearance Theme",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            themes.forEach { (key, label) ->
                LiquidGlassChip(
                    label = label,
                    selected = selectedTheme == key,
                    onClick = { selectedTheme = key },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Accent Color Selection
        Text(
            text = "Accent Color",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            colors.forEach { (key, color) ->
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(color)
                        .clickable { selectedAccent = key }
                        .border(
                            width = if (selectedAccent == key) 3.dp else 0.dp,
                            color = MaterialTheme.colorScheme.onSurface,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selectedAccent == key) {
                        AeroActionIcon(vector = AeroVectors.Check, contentDescription = "Selected", tint = Color.White)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Custom Title
        OutlinedTextField(
            value = customTitle,
            onValueChange = { customTitle = it },
            label = { Text("Custom Widget Title (Optional)") },
            placeholder = { Text("e.g. My AeroKit Focus") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Live Preview Box
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            elevated = true,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column {
                Text(
                    text = "Live Preview",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Spacer(modifier = Modifier.height(8.dp))
                val accentCol = colors.firstOrNull { it.first == selectedAccent }?.second ?: Color(0xFF2F7FF5)
                val displayTitle = if (customTitle.isNotBlank()) customTitle else tools.firstOrNull { it.first == selectedTool }?.second ?: "AeroKit Tool"
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = accentCol
                )
                Text(
                    text = "Interactive launcher widget configured for your home screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        // Buttons
        Button(
            onClick = {
                onSave(
                    WidgetConfig(
                        theme = selectedTheme,
                        accentColor = selectedAccent,
                        selectedTool = selectedTool,
                        title = customTitle
                    )
                )
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Apply & Place Widget")
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Cancel")
        }
    }
}
