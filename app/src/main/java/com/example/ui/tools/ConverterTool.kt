package com.example.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToolRegistry
import com.example.data.logic.ConverterCategory
import com.example.data.logic.CurrencyRatesSnapshot
import com.example.data.logic.UnitConverterLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConverterTool(vm: AeroViewModel, toolId: String, initialTab: String?) {
    val c = AeroTheme.colors
    val scope = rememberCoroutineScope()
    val tool = remember(toolId) { ToolRegistry.toolById(toolId) ?: ToolRegistry.toolById("length_converter")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var tab by remember(toolId) { mutableStateOf(ConverterCategory.fromId(initialTab ?: tool.initialTab)) }
    var amount by remember { mutableStateOf("1") }
    var fromCode by remember(tab) {
        mutableStateOf(
            when (tab) {
                ConverterCategory.WEIGHT -> "kg"
                ConverterCategory.TEMPERATURE -> "C"
                ConverterCategory.CURRENCY -> "USD"
                ConverterCategory.LENGTH -> "km"
            },
        )
    }
    var toCode by remember(tab) {
        mutableStateOf(
            when (tab) {
                ConverterCategory.WEIGHT -> "lb"
                ConverterCategory.TEMPERATURE -> "F"
                ConverterCategory.CURRENCY -> "EUR"
                ConverterCategory.LENGTH -> "mi"
            },
        )
    }

    var ratesSnap by remember { mutableStateOf<CurrencyRatesSnapshot?>(null) }
    var cacheLoaded by remember { mutableStateOf(false) }
    var loadingRates by remember { mutableStateOf(false) }
    var rateError by remember { mutableStateOf<String?>(null) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    fun refreshRates() {
        if (loadingRates) return
        loadingRates = true
        rateError = null
        scope.launch {
            UnitConverterLogic.fetchLiveRates("USD").onSuccess { snap ->
                ratesSnap = snap
                withContext(Dispatchers.IO) {
                    runCatching {
                        vm.storage.saveCurrencyCacheRaw(vm.storage.json.encodeToString(snap.copy(source = "Cached Rates")))
                    }
                }
            }.onFailure {
                rateError = "Unable to reach live FX APIs. Using reference rates if no cache exists."
                if (ratesSnap == null) {
                    ratesSnap = CurrencyRatesSnapshot("USD", UnitConverterLogic.USD_BASELINE_RATES, 0L, "Offline Reference Rates")
                }
            }
            loadingRates = false
        }
    }

    LaunchedEffect(tab) {
        if (tab == ConverterCategory.CURRENCY) {
            if (!cacheLoaded) {
                ratesSnap = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = vm.storage.loadCurrencyCacheRaw() ?: return@runCatching null
                        vm.storage.json.decodeFromString<CurrencyRatesSnapshot>(raw)
                    }.getOrNull()
                }
                cacheLoaded = true
            }
            if (ratesSnap == null || ratesSnap?.source == "Offline Reference Rates") {
                refreshRates()
            }
        }
    }

    val numericAmount = amount.trim().toDoubleOrNull() ?: if (amount.isBlank()) 0.0 else Double.NaN
    val computed = remember(numericAmount, tab, fromCode, toCode, ratesSnap) {
        if (!numericAmount.isFinite()) return@remember null
        if (tab != ConverterCategory.CURRENCY) {
            val v = UnitConverterLogic.convertUnit(tab, numericAmount, fromCode, toCode)
            val rate = UnitConverterLogic.convertUnit(tab, 1.0, fromCode, toCode)
            v to "1 $fromCode = ${UnitConverterLogic.formatValue(rate, 6)} $toCode"
        } else {
            val rates = ratesSnap?.rates ?: UnitConverterLogic.USD_BASELINE_RATES
            val f = rates[fromCode] ?: UnitConverterLogic.USD_BASELINE_RATES[fromCode] ?: return@remember null
            val t = rates[toCode] ?: UnitConverterLogic.USD_BASELINE_RATES[toCode] ?: return@remember null
            val cross = t / f
            (numericAmount * cross) to "1 $fromCode = ${UnitConverterLogic.formatValue(cross, 4)} $toCode"
        }
    }

    val options = remember(tab) {
        if (tab == ConverterCategory.CURRENCY) {
            UnitConverterLogic.SUPPORTED_CURRENCIES.map { it.code to "${it.code} — ${it.name} (${it.symbol})" }
        } else {
            UnitConverterLogic.unitsFor(tab).map { it.code to "${it.name} (${it.symbol})" }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(
            title = tool.name,
            subtitle = tab.label,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            ConverterCategory.entries.forEach { cat ->
                AeroChip(cat.label, tab == cat, { tab = cat })
            }
        }

        AeroCard {
            if (tab == ConverterCategory.CURRENCY) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                ) {
                    Text("LIVE EXCHANGE RATES", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp, letterSpacing = 0.6.sp)
                    AeroButton(
                        text = if (loadingRates) "Updating…" else "Refresh",
                        icon = Icons.Outlined.Refresh,
                        variant = AeroButtonVariant.SECONDARY,
                        compact = true,
                        enabled = !loadingRates,
                        onClick = { refreshRates() },
                    )
                }
            }
            AeroTextField(value = amount, onValueChange = { amount = it }, label = "Amount", mono = true)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AeroDropdownField(
                    label = "From",
                    selectedCode = fromCode,
                    options = options,
                    onSelect = { fromCode = it },
                    modifier = Modifier.weight(1f),
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surface2)
                        .border(1.dp, c.divider, RoundedCornerShape(12.dp))
                        .clickable {
                            val tmp = fromCode; fromCode = toCode; toCode = tmp
                            vm.haptic(8L)
                        },
                ) {
                    Icon(Icons.Outlined.SwapHoriz, contentDescription = "Swap units", tint = c.ink, modifier = Modifier.size(18.dp))
                }
                AeroDropdownField(
                    label = "To",
                    selectedCode = toCode,
                    options = options,
                    onSelect = { toCode = it },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        AeroCard {
            Text("CONVERTED RESULT", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp, letterSpacing = 0.8.sp)
            Spacer(Modifier.height(6.dp))
            val resultStr = computed?.let { UnitConverterLogic.formatValue(it.first, if (tab == ConverterCategory.CURRENCY) 4 else 6) } ?: "—"
            Row(verticalAlignment = Alignment.Bottom) {
                Text(resultStr, color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 38.sp)
                Spacer(Modifier.width(8.dp))
                Text(toCode, color = c.muted, fontFamily = AeroMono, fontSize = 16.sp, modifier = Modifier.padding(bottom = 6.dp))
            }
            computed?.let {
                Spacer(Modifier.height(4.dp))
                Text(it.second, color = c.muted, fontFamily = AeroMono, fontSize = 12.sp)
            }
            if (tab == ConverterCategory.CURRENCY) {
                ratesSnap?.let { snap ->
                    Spacer(Modifier.height(8.dp))
                    val timeTxt = if (snap.updatedAtMillis > 0L) {
                        " · " + timeFormatter.format(Date(snap.updatedAtMillis))
                    } else ""
                    Text("Source: ${snap.source}$timeTxt", color = c.muted, fontFamily = AeroSans, fontSize = 12.sp)
                }
                rateError?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = c.warn, fontFamily = AeroSans, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            CopyButton(text = if (resultStr != "—") "$resultStr $toCode" else "", onCopy = { vm.copyText(it) }, label = "Copy Result")
        }
    }
}

@Composable
internal fun AeroDropdownField(
    label: String,
    selectedCode: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.find { it.first == selectedCode }?.first ?: selectedCode

    Column(modifier = modifier) {
        Text(label.uppercase(), color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp, letterSpacing = 0.8.sp)
        Spacer(Modifier.height(6.dp))
        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.bg)
                    .border(1.dp, c.divider, RoundedCornerShape(12.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(selectedLabel, color = c.ink, fontFamily = AeroMono, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Select $label", tint = c.muted, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = c.surface,
                modifier = Modifier.heightIn(max = 320.dp),
            ) {
                options.forEach { (code, fullLabel) ->
                    DropdownMenuItem(
                        text = { Text(fullLabel, color = if (code == selectedCode) c.accent else c.ink, fontFamily = AeroSans, fontSize = 13.sp) },
                        onClick = {
                            onSelect(code)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}
