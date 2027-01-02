package com.example.ui.tools

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToolRegistry
import com.example.data.logic.ContrastCheckerLogic
import com.example.data.logic.DateDifferenceLogic
import com.example.data.logic.TextDiffLogic
import com.example.data.logic.UnitPriceLogic
import com.example.data.logic.UnitPriceLogic.PriceUnit
import com.example.data.logic.UnitPriceLogic.ProductInput
import com.example.data.logic.UnitPriceLogic.UnitCategory
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import java.util.Calendar

@Composable
fun UnitPriceCalculatorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("unit_price_calculator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val c = AeroTheme.colors

    var category by remember { mutableStateOf(UnitCategory.WEIGHT) }
    val unitsForCat = remember(category) { PriceUnit.entries.filter { it.category == category } }

    var priceA by remember { mutableStateOf("4.50") }
    var qtyA by remember { mutableStateOf("500") }
    var unitA by remember { mutableStateOf(PriceUnit.GRAM) }

    var priceB by remember { mutableStateOf("8.20") }
    var qtyB by remember { mutableStateOf("1") }
    var unitB by remember { mutableStateOf(PriceUnit.KILOGRAM) }

    LaunchedEffect(category) {
        val list = PriceUnit.entries.filter { it.category == category }
        unitA = list.first()
        unitB = list.getOrElse(1) { list.first() }
    }

    val outcome = remember(priceA, qtyA, unitA, priceB, qtyB, unitB) {
        val pa = priceA.toDoubleOrNull()
        val qa = qtyA.toDoubleOrNull()
        val pb = priceB.toDoubleOrNull()
        val qb = qtyB.toDoubleOrNull()
        if (pa == null || qa == null || pb == null || qb == null) {
            Result.failure(IllegalArgumentException("Enter valid numeric prices and quantities."))
        } else {
            UnitPriceLogic.compareProducts(
                listOf(
                    ProductInput("Product A", pa, qa, unitA),
                    ProductInput("Product B", pb, qb, unitB),
                ),
            )
        }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        AeroCard {
            val cats = UnitCategory.entries
            SegmentedOptionBar(
                options = cats.map { it.label },
                selectedIndex = cats.indexOf(category),
                onSelect = { category = cats[it] },
            )
        }

        AeroCard {
            AeroSectionHeader(title = "Product A")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroTextField(priceA, { priceA = it }, label = "Price", mono = true, modifier = Modifier.weight(1f))
                AeroTextField(qtyA, { qtyA = it }, label = "Quantity", mono = true, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                unitsForCat.forEach { u ->
                    AeroChip(label = u.label, selected = unitA == u, onClick = { unitA = u })
                }
            }
        }

        AeroCard {
            AeroSectionHeader(title = "Product B")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroTextField(priceB, { priceB = it }, label = "Price", mono = true, modifier = Modifier.weight(1f))
                AeroTextField(qtyB, { qtyB = it }, label = "Quantity", mono = true, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                unitsForCat.forEach { u ->
                    AeroChip(label = u.label, selected = unitB == u, onClick = { unitB = u })
                }
            }
        }

        outcome.onFailure { err ->
            AeroCard { Text(err.message ?: "Invalid input", color = c.accent, fontFamily = AeroSans, fontSize = 13.sp) }
        }.onSuccess { list ->
            AeroCard {
                AeroSectionHeader(title = "Comparison Result")
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    list.forEach { item ->
                        ImageMetricTile(
                            label = item.name + if (item.isBestValue) " · BEST" else "",
                            value = "%.2f / %s".format(item.pricePerBaseUnit, item.baseUnitLabel),
                            valueColor = if (item.isBestValue) c.accent else c.ink,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                val pricier = list.firstOrNull { !it.isBestValue }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (pricier == null) "Both products offer the exact same unit price."
                    else "${pricier.name} costs %.1f%% more per %s.".format(pricier.percentMoreExpensive, pricier.baseUnitLabel),
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 12.5.sp,
                )
            }
        }
    }
}

@Composable
fun DateDifferenceTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("date_difference_calculator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = AeroTheme.colors

    val today = remember {
        val cal = Calendar.getInstance()
        DateDifferenceLogic.SimpleDate(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }
    var startDate by remember { mutableStateOf(today) }
    var endDate by remember { mutableStateOf(today.plusDays(100)) }
    val diff = remember(startDate, endDate) { DateDifferenceLogic.calculate(startDate, endDate) }

    fun pickDate(current: DateDifferenceLogic.SimpleDate, onSelected: (DateDifferenceLogic.SimpleDate) -> Unit) {
        DatePickerDialog(
            context,
            { _, y, m, d -> onSelected(DateDifferenceLogic.SimpleDate(y, m + 1, d)) },
            current.year,
            current.month - 1,
            current.day,
        ).show()
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        AeroCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroButton(
                    text = "Start: $startDate",
                    icon = Icons.Outlined.DateRange,
                    variant = AeroButtonVariant.SECONDARY,
                    compact = true,
                    onClick = { pickDate(startDate) { startDate = it } },
                    modifier = Modifier.weight(1f),
                )
                AeroButton(
                    text = "End: $endDate",
                    icon = Icons.Outlined.DateRange,
                    variant = AeroButtonVariant.SECONDARY,
                    compact = true,
                    onClick = { pickDate(endDate) { endDate = it } },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        AeroCard {
            AeroSectionHeader(
                title = if (diff.isPast) "Past Span" else "Elapsed / Future Span",
                count = if (diff.includesLeapDay) "Includes Leap Day" else null,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${diff.years}y  ${diff.months}m  ${diff.days}d",
                color = c.accent,
                fontFamily = AeroDot,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ImageMetricTile("Total Days", "${diff.totalDays}", modifier = Modifier.weight(1f))
                ImageMetricTile("Weeks", "${diff.totalWeeks}w ${diff.remainingDaysAfterWeeks}d", modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ImageMetricTile("Total Months", "${diff.totalMonthsApprox}", modifier = Modifier.weight(1f))
                ImageMetricTile("Direction", if (diff.isPast) "Before Start" else "After Start", modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun TextDiffCheckerTool(vm: AeroViewModel, initialTab: String? = null) {
    val tool = remember { ToolRegistry.toolById("text_diff_checker")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val c = AeroTheme.colors

    var activeTab by remember(initialTab) { mutableIntStateOf(if (initialTab == "integrity") 1 else 0) }
    var left by remember { mutableStateOf("") }
    var right by remember { mutableStateOf("") }
    val summary = remember(left, right) {
        if (left.isEmpty() && right.isEmpty()) null else TextDiffLogic.diffLines(left, right)
    }
    val integrityReport = remember(left, right) {
        if (left.isEmpty() && right.isEmpty()) null else com.example.data.logic.TextIntegrityLogic.compareTexts(left, right)
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        SegmentedOptionBar(
            options = listOf("Line Diff", "Integrity Check"),
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            modifier = Modifier.testTag("text_diff_mode_tabs"),
        )

        AeroCard {
            AeroTextField(
                value = left,
                onValueChange = { left = it },
                label = if (activeTab == 0) "Original Text" else "Text A",
                placeholder = if (activeTab == 0) "Paste original text…" else "Paste original text…",
                singleLine = false,
                minLines = 3,
                mono = true,
                modifier = Modifier.testTag("text_integrity_a"),
            )
            Spacer(Modifier.height(10.dp))
            AeroTextField(
                value = right,
                onValueChange = { right = it },
                label = if (activeTab == 0) "Modified Text" else "Text B",
                placeholder = if (activeTab == 0) "Paste modified text…" else "Paste text to verify…",
                singleLine = false,
                minLines = 3,
                mono = true,
                modifier = Modifier.testTag("text_integrity_b"),
            )
            Spacer(Modifier.height(10.dp))
            AeroButton(
                text = "Clear Both",
                variant = AeroButtonVariant.SECONDARY,
                compact = true,
                onClick = { left = ""; right = "" },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (activeTab == 0 && summary != null) {
            AeroCard {
                AeroSectionHeader(
                    title = "Line Diff",
                    count = "+${summary.addedCount} / −${summary.removedCount}",
                    trailing = {
                        CopyButton(
                            text = summary.lines.joinToString("\n") { line ->
                                val prefix = when (line.kind) {
                                    TextDiffLogic.DiffKind.ADDED -> "+ "
                                    TextDiffLogic.DiffKind.REMOVED -> "- "
                                    TextDiffLogic.DiffKind.UNCHANGED -> "  "
                                }
                                prefix + line.text
                            },
                            label = "Copy Diff",
                            onCopy = { vm.copyText(it, "Diff copied") },
                        )
                    },
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    summary.lines.forEach { line ->
                        val (bg, prefix, fg) = when (line.kind) {
                            TextDiffLogic.DiffKind.ADDED -> Triple(c.ink.copy(alpha = 0.08f), "+", c.ink)
                            TextDiffLogic.DiffKind.REMOVED -> Triple(c.accent.copy(alpha = 0.12f), "−", c.accent)
                            TextDiffLogic.DiffKind.UNCHANGED -> Triple(Color.Transparent, " ", c.muted)
                        }
                        Text(
                            text = "$prefix  ${line.text}",
                            color = fg,
                            fontFamily = AeroMono,
                            fontSize = 11.5.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(bg)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        } else if (activeTab == 1 && integrityReport != null) {
            val tint = if (integrityReport.isMatch) c.ink else c.accent
            AeroCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (integrityReport.isMatch) "EXACT MATCH" else "MISMATCH",
                        color = tint,
                        fontFamily = AeroMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 0.8.sp,
                    )
                    CopyButton(
                        text = integrityReport.toReportText(),
                        label = "Copy Report",
                        onCopy = { vm.copyText(it, "Integrity report copied") },
                    )
                }
                Spacer(Modifier.height(10.dp))
                ImageMetricTile("Text A SHA-256 (${integrityReport.charsA} chars)", integrityReport.hashA, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                ImageMetricTile("Text B SHA-256 (${integrityReport.charsB} chars)", integrityReport.hashB, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun ContrastCheckerTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("contrast_checker")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val c = AeroTheme.colors

    var inputMode by remember { mutableStateOf(0) } // 0 = HEX, 1 = RGB
    var fgHex by remember { mutableStateOf("#111111") }
    var bgHex by remember { mutableStateOf("#FFFFFF") }
    var fgR by remember { mutableStateOf("17") }
    var fgG by remember { mutableStateOf("17") }
    var fgB by remember { mutableStateOf("17") }
    var bgR by remember { mutableStateOf("255") }
    var bgG by remember { mutableStateOf("255") }
    var bgB by remember { mutableStateOf("255") }

    fun parseRgb(r: String, g: String, b: String): ContrastCheckerLogic.RgbColor? {
        val rv = r.trim().toIntOrNull()?.takeIf { it in 0..255 } ?: return null
        val gv = g.trim().toIntOrNull()?.takeIf { it in 0..255 } ?: return null
        val bv = b.trim().toIntOrNull()?.takeIf { it in 0..255 } ?: return null
        return ContrastCheckerLogic.RgbColor(rv, gv, bv)
    }

    val fg = remember(inputMode, fgHex, fgR, fgG, fgB) {
        if (inputMode == 0) ContrastCheckerLogic.parseHex(fgHex) else parseRgb(fgR, fgG, fgB)
    }
    val bg = remember(inputMode, bgHex, bgR, bgG, bgB) {
        if (inputMode == 0) ContrastCheckerLogic.parseHex(bgHex) else parseRgb(bgR, bgG, bgB)
    }
    val result = remember(fg, bg) { if (fg != null && bg != null) ContrastCheckerLogic.evaluate(fg, bg) else null }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        AeroCard {
            SegmentedOptionBar(
                options = listOf("HEX", "RGB"),
                selectedIndex = inputMode,
                onSelect = { newMode ->
                    if (newMode != inputMode) {
                        if (newMode == 1) {
                            fg?.let { fgR = it.r.toString(); fgG = it.g.toString(); fgB = it.b.toString() }
                            bg?.let { bgR = it.r.toString(); bgG = it.g.toString(); bgB = it.b.toString() }
                        } else {
                            fg?.let { fgHex = it.toHex() }
                            bg?.let { bgHex = it.toHex() }
                        }
                        inputMode = newMode
                    }
                },
            )
            Spacer(Modifier.height(10.dp))
            if (inputMode == 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AeroTextField(fgHex, { fgHex = it }, label = "Foreground HEX", placeholder = "#111111", mono = true, modifier = Modifier.weight(1f).testTag("contrast_fg_input"))
                    AeroTextField(bgHex, { bgHex = it }, label = "Background HEX", placeholder = "#FFFFFF", mono = true, modifier = Modifier.weight(1f).testTag("contrast_bg_input"))
                }
            } else {
                Text("Foreground RGB (0–255)", color = c.muted, fontFamily = AeroSans, fontSize = 11.5.sp)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AeroTextField(fgR, { fgR = it }, label = "R", mono = true, modifier = Modifier.weight(1f))
                    AeroTextField(fgG, { fgG = it }, label = "G", mono = true, modifier = Modifier.weight(1f))
                    AeroTextField(fgB, { fgB = it }, label = "B", mono = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Text("Background RGB (0–255)", color = c.muted, fontFamily = AeroSans, fontSize = 11.5.sp)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AeroTextField(bgR, { bgR = it }, label = "R", mono = true, modifier = Modifier.weight(1f))
                    AeroTextField(bgG, { bgG = it }, label = "G", mono = true, modifier = Modifier.weight(1f))
                    AeroTextField(bgB, { bgB = it }, label = "B", mono = true, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(10.dp))
            AeroButton(
                text = "Swap Colors",
                variant = AeroButtonVariant.SECONDARY,
                compact = true,
                onClick = {
                    val tmpHex = fgHex; fgHex = bgHex; bgHex = tmpHex
                    val tr = fgR; fgR = bgR; bgR = tr
                    val tg = fgG; fgG = bgG; bgG = tg
                    val tb = fgB; fgB = bgB; bgB = tb
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (fg != null && bg != null && result != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(bg.r, bg.g, bg.b))
                    .border(1.dp, c.divider, RoundedCornerShape(16.dp))
                    .padding(vertical = 26.dp, horizontal = 20.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Sample Contrast Text",
                        color = Color(fg.r, fg.g, fg.b),
                        fontFamily = AeroSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${fg.toHex()} / RGB(${fg.r},${fg.g},${fg.b}) on ${bg.toHex()}",
                        color = Color(fg.r, fg.g, fg.b),
                        fontFamily = AeroMono,
                        fontSize = 11.sp,
                    )
                }
            }

            AeroCard {
                Text(
                    text = "%.2f : 1".format(result.ratio),
                    color = c.ink,
                    fontFamily = AeroDot,
                    fontWeight = FontWeight.Bold,
                    fontSize = 32.sp,
                    modifier = Modifier.testTag("contrast_ratio_label"),
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("AA Normal", if (result.aaNormalPass) "PASS" else "FAIL", valueColor = if (result.aaNormalPass) c.ink else c.accent, modifier = Modifier.weight(1f))
                    ImageMetricTile("AAA Normal", if (result.aaaNormalPass) "PASS" else "FAIL", valueColor = if (result.aaaNormalPass) c.ink else c.accent, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("AA Large", if (result.aaLargePass) "PASS" else "FAIL", valueColor = if (result.aaLargePass) c.ink else c.accent, modifier = Modifier.weight(1f))
                    ImageMetricTile("AAA Large", if (result.aaaLargePass) "PASS" else "FAIL", valueColor = if (result.aaaLargePass) c.ink else c.accent, modifier = Modifier.weight(1f))
                }
            }
        } else {
            AeroCard {
                Text(
                    text = if (inputMode == 0) "Enter valid 3- or 6-digit HEX colors (e.g. #111111)."
                    else "Enter valid integer RGB values between 0 and 255.",
                    color = c.accent,
                    fontFamily = AeroSans,
                    fontSize = 13.sp,
                )
            }
        }
    }
}
