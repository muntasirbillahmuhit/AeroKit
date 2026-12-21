package com.example.aerokit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroDialog
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroTopBar
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroCategory
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroSansFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.widgets.helper.AeroWidgetManager
import kotlinx.coroutines.delay

@Composable
fun PinWidgetTopBarAction(
    tool: AeroTool?,
    modifier: Modifier = Modifier
) {
    val providerClass = remember(tool) { AeroWidgetManager.getWidgetProviderForTool(tool) }
    if (providerClass == null) return

    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    var showGuidanceDialog by remember { mutableStateOf(false) }

    IconButton(
        onClick = {
            val requested = AeroWidgetManager.requestPinWidget(context, providerClass)
            if (!requested) {
                showGuidanceDialog = true
            }
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("add_widget_to_home_button")
    ) {
        Icon(
            imageVector = AeroVectors.Widgets,
            contentDescription = "Add to Home Screen",
            tint = palette.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }

    if (showGuidanceDialog) {
        AeroDialog(onDismissRequest = { showGuidanceDialog = false }) {
            Text(
                text = "ADD TO HOME SCREEN",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Your launcher does not support automatic widget pinning. Add it manually in 3 steps:\n\n1. Long-press an empty space on your Home Screen.\n2. Tap Widgets.\n3. Find AeroKit and drag the widget to your screen.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(16.dp))
            AeroPrimaryButton(
                onClick = { showGuidanceDialog = false },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("widget_guidance_close_button")
            ) {
                Text("GOT IT")
            }
        }
    }
}

/**
 * Keeps the screen awake while this composable is in composition and [enabled] is true,
 * restoring the view's previous keepScreenOn flag on dispose.
 */
@Composable
fun KeepScreenOnEffect(enabled: Boolean = true) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val previous = view.keepScreenOn
        view.keepScreenOn = true
        onDispose {
            view.keepScreenOn = previous
        }
    }
}

@Composable
fun ToolScreenScaffold(
    title: String,
    subtitle: String,
    tool: AeroTool,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    toolId: String? = null,
    keepScreenOn: Boolean = tool.category == AeroCategory.SENSORS,
    topBarActions: (@Composable RowScope.() -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    KeepScreenOnEffect(enabled = keepScreenOn)
    val context = LocalContext.current
    val resolvedToolId = remember(toolId, title, tool) {
        toolId
            ?: ToolRegistry.tools.firstOrNull { it.name.equals(title, ignoreCase = true) }?.id
            ?: ToolRegistry.tools.firstOrNull { it.icon == tool }?.id
    }

    LaunchedEffect(context) {
        FavoritesRepository.ensureLoaded(context)
    }
    val favoriteIds by FavoritesRepository.favoriteIdsFlow.collectAsStateWithLifecycle()
    val isFavorite = resolvedToolId != null && favoriteIds.contains(resolvedToolId)

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        AeroTopBar(
            title = title,
            subtitle = subtitle,
            tool = tool,
            onBackClick = onBackClick,
            isFavorite = if (resolvedToolId != null) isFavorite else null,
            onToggleFavorite = if (resolvedToolId != null) {
                { FavoritesRepository.toggleFavorite(context, resolvedToolId) }
            } else {
                null
            },
            actions = {
                topBarActions?.invoke(this)
                PinWidgetTopBarAction(tool = tool)
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun CopyableOutputCard(
    label: String,
    output: String,
    modifier: Modifier = Modifier,
    monospace: Boolean = false
) {
    val palette = AeroThemeTokens.palette
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500L)
            copied = false
        }
    }

    AeroCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    ),
                    color = palette.textSecondary
                )
                AeroActionIcon(
                    vector = if (copied) AeroVectors.Check else AeroVectors.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = if (copied) palette.accent else palette.textPrimary,
                    onClick = {
                        clipboard.setText(AnnotatedString(output))
                        copied = true
                    }
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = output.ifEmpty { "—" },
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = if (monospace) AeroMonoFontFamily else AeroSansFontFamily
                ),
                color = palette.textPrimary
            )
        }
    }
}

@Composable
fun AeroStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlightAccent: Boolean = false
) {
    val palette = AeroThemeTokens.palette
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceSecondary)
            .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontSize = 10.sp
                ),
                color = palette.textSecondary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (highlightAccent) palette.accent else palette.textPrimary
            )
        }
    }
}

@Composable
fun AeroInfoNoticeCard(
    text: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false
) {
    val palette = AeroThemeTokens.palette
    AeroCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 14.dp,
        backgroundColor = if (isError) palette.accent.copy(alpha = 0.10f) else palette.surfaceSecondary,
        borderColor = if (isError) palette.accent else palette.divider,
        contentPadding = PaddingValues(14.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (isError) palette.accent else palette.textSecondary
        )
    }
}
