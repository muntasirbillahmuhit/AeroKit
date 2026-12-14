package com.example.aerokit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroTopBar
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroSansFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import kotlinx.coroutines.delay

@Composable
fun ToolScreenScaffold(
    title: String,
    subtitle: String,
    tool: AeroTool,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    toolId: String? = null,
    content: LazyListScope.() -> Unit
) {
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
