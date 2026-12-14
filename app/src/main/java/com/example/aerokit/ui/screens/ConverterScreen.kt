package com.example.aerokit.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aerokit.data.ConverterCategory
import com.example.aerokit.data.RateSource
import com.example.aerokit.data.UnitConverterEngine
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import com.example.aerokit.ui.theme.QuickThemeSwitcherButton
import com.example.aerokit.ui.theme.LiquidGlassSearchBar
import com.example.aerokit.ui.theme.liquidGlassSheetContainerColor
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
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var copiedFeedback by remember { mutableStateOf(false) }
    var swapRotation by remember { mutableFloatStateOf(0f) }
    val animatedSwapAngle by animateFloatAsState(
        targetValue = swapRotation,
        animationSpec = spring(),
        label = "swap_rotation"
    )

    var pickingFrom by remember { mutableStateOf<Boolean?>(null) }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Liquid Glass Header Pill
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            cornerRadius = 22.dp,
            elevated = true,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onBackClick != null) {
                    AeroActionIcon(
                        vector = AeroVectors.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("converter_back_button"),
                        onClick = onBackClick
                    )
                }
                AeroToolIcon(
                    tool = activeToolIcon,
                    size = 40.dp,
                    cornerRadius = 13.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.category == ConverterCategory.CURRENCY) {
                            "Currency converter"
                        } else {
                            "Unit converter"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Length, weight, temperature & live currency rates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                QuickThemeSwitcherButton(
                    testTag = "converter_theme_switcher_button"
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Frosted Category Tabs
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(5.dp)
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

            // Main Converter Glass Card
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 26.dp,
                    elevated = true,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = state.inputAmount,
                            onValueChange = { viewModel.updateInput(it) },
                            label = { Text("Amount (${fromOption?.subtitle ?: state.fromCode})") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("converter_amount_input"),
                            shape = RoundedCornerShape(16.dp),
                            singleLine = true,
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
                                        Text("Clear", style = MaterialTheme.typography.labelMedium)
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
                                LiquidGlassChip(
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            UnitSelectorCard(
                                label = "From",
                                code = fromOption?.title ?: state.fromCode,
                                name = fromOption?.subtitle ?: "",
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("converter_from_selector"),
                                onClick = { pickingFrom = true }
                            )

                            FilledIconButton(
                                onClick = {
                                    swapRotation += 180f
                                    viewModel.swapUnits()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("converter_swap_button"),
                                shape = CircleShape
                            ) {
                                AeroActionIcon(
                                    vector = AeroVectors.SwapVert,
                                    contentDescription = "Swap units",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.rotate(animatedSwapAngle)
                                )
                            }

                            UnitSelectorCard(
                                label = "To",
                                code = toOption?.title ?: state.toCode,
                                name = toOption?.subtitle ?: "",
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("converter_to_selector"),
                                onClick = { pickingFrom = false }
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Tinted Glass Result Box
                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp,
                            tintColor = MaterialTheme.colorScheme.primary,
                            contentPadding = PaddingValues(18.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "CONVERTED RESULT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${state.resultText} ${toOption?.code ?: state.toCode}",
                                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("converter_result_text")
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = state.unitRateSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                AeroActionIcon(
                                    vector = if (copiedFeedback) AeroVectors.Check else AeroVectors.ContentCopy,
                                    contentDescription = "Copy conversion result",
                                    tint = MaterialTheme.colorScheme.primary,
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

            // Live Currency Rate Status Card
            if (state.category == ConverterCategory.CURRENCY) {
                item {
                    val snapshot = state.currencySnapshot
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(18.dp)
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
                                        RateSource.LIVE -> Color(0xFF099268)
                                        RateSource.CACHED -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.tertiary
                                    }
                                    Text(
                                        text = sourceText,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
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
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (state.isLoadingRates) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp
                                    )
                                } else {
                                    FilledTonalButton(
                                        onClick = { viewModel.refreshCurrencyRates(silent = false) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("converter_refresh_rates")
                                    ) {
                                        AeroActionIcon(
                                            vector = AeroVectors.Refresh,
                                            contentDescription = null,
                                            size = 16.dp,
                                            tint = MaterialTheme.colorScheme.primary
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
                                    color = MaterialTheme.colorScheme.error,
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
    LiquidGlassCard(
        modifier = modifier.minimumInteractiveComponentSize(),
        cornerRadius = 18.dp,
        onClick = onClick,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = code,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = liquidGlassSheetContainerColor()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(12.dp))
            LiquidGlassSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search code or name..."
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(filtered, key = { it.code }) { option ->
                    val isSelected = option.code == selectedCode
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        selected = isSelected,
                        tintColor = if (isSelected) MaterialTheme.colorScheme.primary else null,
                        onClick = { onSelect(option) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                AeroActionIcon(
                                    vector = AeroVectors.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary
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
fun TabButton(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent
            )
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
