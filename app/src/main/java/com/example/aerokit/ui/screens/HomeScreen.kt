package com.example.aerokit.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aerokit.ui.icons.AeroCategory
import com.example.aerokit.ui.icons.AeroCategoryIcon
import com.example.aerokit.ui.icons.AeroIconContainer
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import java.util.Calendar

data class CategoryItem(
    val category: AeroCategory,
    val desc: String,
    val count: String
)

data class QuickToolItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val tool: AeroTool,
    val route: String
)

@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when {
        hour < 12 -> "Good morning"
        hour < 18 -> "Good afternoon"
        else -> "Good evening"
    }

    var showWidgetGuideSheet by remember { mutableStateOf(false) }

    val quickTools = remember {
        listOf(
            QuickToolItem("calc", "Scientific Calc", "fx-991CW", AeroTool.SCIENTIFIC_CALCULATOR, "calculator"),
            QuickToolItem("conv", "Unit Converter", "Length, mass, temp", AeroTool.UNIT_CONVERTER, "converter?tab=length"),
            QuickToolItem("currency", "Currency Rates", "Live exchange", AeroTool.CURRENCY_CONVERTER, "converter?tab=currency"),
            QuickToolItem("todo", "Tasks & Focus", "Pomodoro & timer", AeroTool.STOPWATCH, "productivity"),
            QuickToolItem("net", "Network Status", "Speed & IP", AeroTool.NETWORK_TOOLS, "network"),
            QuickToolItem("dev", "Developer Tools", "JSON, UUID, QR", AeroTool.DEVELOPER_TOOLS, "developer")
        )
    }

    val categories = remember {
        listOf(
            CategoryItem(AeroCategory.CALCULATOR, "Everyday calculations", "8 tools"),
            CategoryItem(AeroCategory.CONVERTER, "Convert units & currency", "10 tools"),
            CategoryItem(AeroCategory.TEXT, "Edit and transform text", "8 tools"),
            CategoryItem(AeroCategory.IMAGE, "Edit and optimize images", "7 tools"),
            CategoryItem(AeroCategory.PDF, "Manage PDF documents", "7 tools"),
            CategoryItem(AeroCategory.NETWORK, "Check your connection", "4 tools"),
            CategoryItem(AeroCategory.PRODUCTIVITY, "Time and focus tools", "6 tools"),
            CategoryItem(AeroCategory.DEVELOPER, "Utilities for developers", "8 tools")
        )
    }

    if (showWidgetGuideSheet) {
        HomeScreenWidgetGuideSheet(
            onDismiss = { showWidgetGuideSheet = false },
            context = context
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "What would you like to do today?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF2F7FF5), Color(0xFF6650ED), Color(0xFF9A7DFF))
                        )
                    )
                    .padding(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Your ultimate toolbox",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Fast · Simple · Powerful · Offline-ready",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFE9EAFF)
                        )
                    }
                    AeroIconContainer(
                        size = 58.dp,
                        cornerRadius = 18.dp,
                        backgroundColor = Color.White.copy(alpha = 0.18f),
                        strokeColor = Color.White.copy(alpha = 0.3f)
                    ) {
                        Icon(
                            imageVector = AeroVectors.Toolbox,
                            contentDescription = "AeroKit Toolbox",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }

        // Native Android Home Screen Widgets Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { showWidgetGuideSheet = true }
                    .testTag("home_widgets_card"),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                tonalElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AeroToolIcon(
                        tool = AeroTool.WIDGETS,
                        size = 48.dp,
                        cornerRadius = 15.dp
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Native Android Widgets",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Add interactive widgets directly to your Home Screen",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = { showWidgetGuideSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Add", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Featured Tools Section
        item {
            Text(
                text = "Featured Tools",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (chunk in quickTools.chunked(2)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        for (tool in chunk) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onNavigate(tool.route) }
                                    .testTag("featured_${tool.id}"),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                shadowElevation = 1.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AeroToolIcon(
                                        tool = tool.tool,
                                        size = 40.dp,
                                        cornerRadius = 12.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = tool.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = tool.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Categories Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Categories",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                TextButton(onClick = { onNavigate("explore") }) {
                    Text("Explore →", color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Categories Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (chunk in categories.chunked(2)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        for (cat in chunk) {
                            CategoryCard(category = cat, modifier = Modifier.weight(1f)) {
                                val route = if (cat.category == AeroCategory.TEXT) "developer" else cat.category.id
                                onNavigate(route)
                            }
                        }
                        if (chunk.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryCard(
    category: CategoryItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("category_${category.category.id}"),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            AeroCategoryIcon(
                category = category.category,
                size = 44.dp,
                cornerRadius = 14.dp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = category.category.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = category.count,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreenWidgetGuideSheet(
    onDismiss: () -> Unit,
    context: Context
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AeroToolIcon(
                    tool = AeroTool.WIDGETS,
                    size = 44.dp,
                    cornerRadius = 14.dp
                )
                Text(
                    text = "Android Home Screen Widgets",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "AeroKit tools live directly on your device's home screen as native widgets. You can place, resize, and interact with them anytime.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "How to add widgets:",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("1. Go to your Android Home Screen.", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("2. Long-press any empty area or the AeroKit icon.", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("3. Tap 'Widgets' from the popup menu.", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("4. Select 'AeroKit' and drag your desired widget to your screen.", style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("5. Resize the widget to 1x1, 2x1, 2x2, or 4x2 as supported.", style = MaterialTheme.typography.bodySmall)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Got it")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
