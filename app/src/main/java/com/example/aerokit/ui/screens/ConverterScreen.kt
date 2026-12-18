package com.example.aerokit.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aerokit.data.ConverterCategory
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.RateSource
import com.example.aerokit.data.UnitConverterEngine
import com.example.aerokit.ui.components.AeroBottomSheet
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroSearchBar
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroTopBar
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroInstrumentGreenDark
import com.example.aerokit.ui.theme.AeroInstrumentGreenLight
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroDarkTheme
import com.example.aerokit.ui.theme.LocalAeroReducedMotion
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class SelectorOption(
    val code: String,
    val title: String,
    val subtitle: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConverterScreen(
    initialTab: String? = null,
    onBackClick: (() -> Unit)? = null,
    viewModel: ConverterViewModel = viewModel()
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val darkTheme = LocalAeroDarkTheme.current
    val reducedMotion = LocalAeroReducedMotion.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var copiedFeedback by remember { mutableStateOf(false) }
    var swapRotation by remember { mutableFloatStateOf(0f) }
    val animatedSwapAngle by animateFloatAsState(
        targetValue = swapRotation,
        animationSpec = if (reducedMotion) snap() else spring(),
        label = "swap_rotation"
    )

    var pickingFrom by remember { mutableStateOf<Boolean?>(null) }

    val toolId = remember(state.category) {
        when (state.category) {
            ConverterCategory.LENGTH -> "length_converter"
            ConverterCategory.WEIGHT -> "weight_converter"
            ConverterCategory.TEMPERATURE -> "temperature_converter"
            ConverterCategory.CURRENCY -> "currency_converter"
        }
    }
    LaunchedEffect(context) {
        FavoritesRepository.ensureLoaded(context)
    }
    val favoriteIds by FavoritesRepository.favoriteIdsFlow.collectAsStateWithLifecycle()

    LaunchedEffect(initialTab) {
        when (initialTab?.lowercase()) {
            "currency" -> viewModel.selectCategory(ConverterCategory.CURRENCY)
            "temperature", "temp" -> viewModel.selectCategory(ConverterCategory.TEMPERATURE)
            "weight" -> viewModel.selectCategory(ConverterCategory.WEIGHT)
            "length" -> viewModel.selectCategory(ConverterCategory.LENGTH)
        }
    }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            kotlinx.coroutines.delay(1500L)
            copiedFeedback = false
        }
    }

    val options = remember(state.category) {
        if (state.category == ConverterCategory.CURRENCY) {
            viewModel.getSupportedCurrencies().map {
                SelectorOption(code = it.code, title = "${it.code} · ${it.symbol}", subtitle = it.name)
            }
        } else {
            UnitConverterEngine.unitsFor(state.category).map {
                SelectorOption(code = it.code, title = it.symbol, subtitle = it.name)
            }
        }
    }

    val fromOption = options.firstOrNull { it.code == state.fromCode }
    val toOption = options.firstOrNull { it.code == state.toCode }

    if (pickingFrom != null) {
        UnitOrCurrencyPickerSheet(
            title = if (pickingFrom == true) "Convert From" else "Convert To",
            options = options,
            selectedCode = if (pickingFrom == true) state.fromCode else state.toCode,
            onSelect = { selected ->
                if (pickingFrom == true) {
                    viewModel.selectFromCode(selected.code)
                } else {
                    viewModel.selectToCode(selected.code)
                }
                pickingFrom = null
            },
            onDismiss = { pickingFrom = null }
        )
    }

    val activeToolIcon = when (state.category) {
        ConverterCategory.CURRENCY -> AeroTool.CURRENCY_CONVERTER
        ConverterCategory.TEMPERATURE -> AeroTool.TEMPERATURE_CONVERTER
        else -> AeroTool.UNIT_CONVERTER
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AeroTopBar(
            title = if (state.category == ConverterCategory.CURRENCY) {
                "Currency Converter"
            } else {
                "Unit Converter"
            },
            subtitle = "LENGTH · WEIGHT · TEMP · FX",
            tool = activeToolIcon,
            onBackClick = onBackClick,
            isFavorite = favoriteIds.contains(toolId),
            onToggleFavorite = { FavoritesRepository.toggleFavorite(context, toolId) },
            actions = {
                PinWidgetTopBarAction(tool = activeToolIcon)
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 14.dp,
                    contentPadding = PaddingValues(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ConverterCategory.entries.forEach { cat ->
                            TabButton(
                                title = cat.label,
                                selected = state.category == cat,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("converter_tab_${cat.id}")
                            ) {
                                viewModel.selectCategory(cat)
                            }
                        }
                    }
                }
            }

            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = state.inputAmount,
                            onValueChange = { viewModel.updateInput(it) },
                            label = { Text("Amount (${fromOption?.subtitle ?: state.fromCode})") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("converter_amount_input"),
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (state.category == ConverterCategory.TEMPERATURE) {
                                    KeyboardType.Number
                                } else {
                                    KeyboardType.Decimal
                                }
                            ),
                            trailingIcon = {
                                if (state.inputAmount.isNotEmpty()) {
                                    TextButton(onClick = { viewModel.updateInput("") }) {
                                        Text(
                                            "Clear",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.accent
                                        )
                                    }
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        val presets = if (state.category == ConverterCategory.TEMPERATURE) {
                            listOf("0", "25", "100", "-40")
                        } else {
                            listOf("1", "10", "100", "1000")
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presets.forEach { preset ->
                                AeroChip(
                                    label = preset,
                                    selected = state.inputAmount == preset,
                                    onClick = { viewModel.updateInput(preset) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UnitSelectorCard(
                                label = "FROM",
                                code = fromOption?.title ?: state.fromCode,
                                name = fromOption?.subtitle ?: "",
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("converter_from_selector"),
                                onClick = { pickingFrom = true }
                            )

                            IconButton(
                                onClick = {
                                    AeroHaptics.click(context)
                                    swapRotation += 180f
                                    viewModel.swapUnits()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(palette.textPrimary)
                                    .testTag("converter_swap_button")
                            ) {
                                Icon(
                                    imageVector = AeroVectors.SwapVert,
                                    contentDescription = "Swap units",
                                    tint = if (darkTheme) Color(0xFF101010) else Color.White,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .rotate(animatedSwapAngle)
                                )
                            }

                            UnitSelectorCard(
                                label = "TO",
                                code = toOption?.title ?: state.toCode,
                                name = toOption?.subtitle ?: "",
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("converter_to_selector"),
                                onClick = { pickingFrom = false }
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        AeroCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 14.dp,
                            backgroundColor = palette.surfaceSecondary,
                            borderColor = palette.divider,
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "CONVERTED RESULT",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = AeroMonoFontFamily,
                                            letterSpacing = 1.sp
                                        ),
                                        color = palette.accent
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${state.resultText} ${toOption?.code ?: state.toCode}",
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = AeroMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = palette.textPrimary,
                                        modifier = Modifier.testTag("converter_result_text")
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = state.unitRateSummary,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = AeroMonoFontFamily),
                                        color = palette.textSecondary
                                    )
                                }

                                AeroActionIcon(
                                    vector = if (copiedFeedback) AeroVectors.Check else AeroVectors.ContentCopy,
                                    contentDescription = "Copy conversion result",
                                    tint = if (copiedFeedback) palette.accent else palette.textPrimary,
                                    onClick = {
                                        clipboard.setText(AnnotatedString(state.resultText))
                                        copiedFeedback = true
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (state.category == ConverterCategory.CURRENCY) {
                item {
                    val snapshot = state.currencySnapshot
                    AeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val sourceText = snapshot?.source?.label ?: "Exchange Rates"
                                    val badgeColor = when (snapshot?.source) {
                                        RateSource.LIVE -> if (darkTheme) AeroInstrumentGreenDark else AeroInstrumentGreenLight
                                        RateSource.CACHED -> palette.textPrimary
                                        else -> palette.textSecondary
                                    }
                                    Text(
                                        text = sourceText,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = badgeColor
                                    )
                                    val formattedDate = remember(snapshot?.updatedAtMillis) {
                                        val ts = snapshot?.updatedAtMillis ?: 0L
                                        if (ts > 0L) {
                                            "Updated " + SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(ts))
                                        } else {
                                            "Tap refresh to fetch live market rates"
                                        }
                                    }
                                    Text(
                                        text = formattedDate,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = AeroMonoFontFamily),
                                        color = palette.textSecondary
                                    )
                                }

                                if (state.isLoadingRates) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp,
                                        color = palette.accent
                                    )
                                } else {
                                    AeroSecondaryButton(
                                        onClick = { viewModel.refreshCurrencyRates(silent = false) },
                                        modifier = Modifier.testTag("converter_refresh_rates")
                                    ) {
                                        Icon(
                                            imageVector = AeroVectors.Refresh,
                                            contentDescription = null,
                                            tint = palette.textPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Refresh")
                                    }
                                }
                            }

                            AnimatedVisibility(visible = state.rateError != null) {
                                Text(
                                    text = state.rateError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.accent,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitSelectorCard(
    label: String,
    code: String,
    name: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    AeroCard(
        modifier = modifier.minimumInteractiveComponentSize(),
        cornerRadius = 14.dp,
        backgroundColor = palette.surfaceSecondary,
        onClick = onClick,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontSize = 10.sp
                ),
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = code,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnitOrCurrencyPickerSheet(
    title: String,
    options: List<SelectorOption>,
    selectedCode: String,
    onSelect: (SelectorOption) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, options) {
        if (query.isBlank()) {
            options
        } else {
            options.filter {
                it.code.contains(query, ignoreCase = true) ||
                    it.title.contains(query, ignoreCase = true) ||
                    it.subtitle.contains(query, ignoreCase = true)
            }
        }
    }

    AeroBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            AeroSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search code or name..."
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(filtered, key = { it.code }) { option ->
                    val isSelected = option.code == selectedCode
                    val pickerContext = LocalContext.current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clickable {
                                AeroHaptics.tick(pickerContext)
                                onSelect(option)
                            }
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.title,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isSelected) palette.accent else palette.textPrimary
                            )
                            Text(
                                text = option.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = AeroVectors.Check,
                                contentDescription = "Selected",
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    AeroDivider()
                }
            }
        }
    }
}

@Composable
fun TabButton(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val darkTheme = LocalAeroDarkTheme.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) palette.textPrimary else Color.Transparent)
            .clickable {
                AeroHaptics.tick(context)
                onClick()
            }
            .minimumInteractiveComponentSize()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) {
                if (darkTheme) Color(0xFF101010) else Color.White
            } else {
                palette.textSecondary
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
