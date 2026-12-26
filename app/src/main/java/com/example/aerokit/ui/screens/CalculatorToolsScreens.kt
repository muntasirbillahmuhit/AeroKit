package com.example.aerokit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.data.UnitConverterEngine
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import java.util.Calendar
import java.util.Locale

private val BASIC_CALC_OPERATORS = setOf("÷", "×", "-", "+", "%")

@Composable
fun BasicCalculatorScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    var expression by rememberSaveable { mutableStateOf("") }
    var result by rememberSaveable { mutableStateOf("0") }
    var history by remember { mutableStateOf(listOf<String>()) }

    fun evaluate(expr: String): String {
        if (expr.isBlank()) return "0"
        return try {
            val value = evaluateArithmeticExpression(expr)
            UnitConverterEngine.formatValue(value, maxDecimals = 8)
        } catch (_: Exception) {
            "Error"
        }
    }

    fun onKey(key: String) {
        when (key) {
            "C" -> {
                expression = ""
                result = "0"
            }
            "⌫" -> {
                expression = if (expression.isNotEmpty()) expression.dropLast(1) else ""
                result = if (expression.isBlank()) "0" else evaluate(expression)
            }
            "=" -> {
                val res = evaluate(expression)
                if (res != "Error" && expression.isNotBlank()) {
                    history = (listOf("$expression = $res") + history).take(5)
                    expression = res
                }
                result = res
            }
            "+", "-", "×", "÷", "%" -> {
                if (expression.isNotEmpty() && expression.last() !in listOf('+', '-', '×', '÷', '%')) {
                    expression += key
                } else if (expression.isNotEmpty()) {
                    expression = expression.dropLast(1) + key
                }
            }
            "." -> {
                val lastNumber = expression.split('+', '-', '×', '÷', '%').lastOrNull().orEmpty()
                if (!lastNumber.contains('.')) {
                    expression += if (lastNumber.isEmpty()) "0." else "."
                }
            }
            else -> {
                expression += key
                val live = evaluate(expression)
                if (live != "Error") result = live
            }
        }
    }

    val rows = remember {
        listOf(
            listOf("C", "⌫", "%", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "+"),
            listOf("00", "0", ".", "=")
        )
    }

    ToolScreenScaffold(
        title = "Basic Calculator",
        subtitle = "ARITHMETIC ENGINE",
        tool = AeroTool.CALCULATOR,
        onBackClick = onBackClick,
        toolId = "basic_calculator"
    ) {
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = expression.ifEmpty { "0" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    AeroDivider()
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = result,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 38.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("basic_calc_result")
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { rowKeys ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowKeys.forEach { key ->
                            val isOperator = key in BASIC_CALC_OPERATORS
                            val isEquals = key == "="
                            val isClear = key == "C" || key == "⌫"
                            val containerColor = when {
                                isEquals -> palette.accent
                                isOperator || isClear -> palette.surfaceSecondary
                                else -> palette.surface
                            }
                            val contentColor = when {
                                isEquals -> Color.White
                                key == "C" -> palette.accent
                                else -> palette.textPrimary
                            }

                            Button(
                                onClick = {
                                    if (isOperator || isClear) {
                                        AeroHaptics.tick(context)
                                    } else {
                                        AeroHaptics.click(context)
                                    }
                                    onKey(key)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(60.dp),
                                shape = RoundedCornerShape(14.dp),
                                border = if (isEquals) null else BorderStroke(1.dp, palette.divider),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = containerColor,
                                    contentColor = contentColor
                                ),
                                elevation = ButtonDefaults.buttonElevation(
                                    defaultElevation = 0.dp,
                                    pressedElevation = 0.dp
                                )
                            ) {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "SESSION TAPE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.accent
                        )
                        history.forEach { entry ->
                            Text(
                                text = entry,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun evaluateArithmeticExpression(raw: String): Double {
    val sanitized = raw.replace("×", "*").replace("÷", "/").replace(" ", "")
    var index = 0

    fun skipWhitespace() {
        while (index < sanitized.length && sanitized[index].isWhitespace()) index++
    }

    fun parseNumber(): Double {
        skipWhitespace()
        val start = index
        if (index < sanitized.length && sanitized[index] in listOf('+', '-')) index++
        while (index < sanitized.length && (sanitized[index].isDigit() || sanitized[index] == '.')) index++
        val token = sanitized.substring(start, index)
        var value = token.toDouble()
        if (index < sanitized.length && sanitized[index] == '%') {
            value /= 100.0
            index++
        }
        return value
    }

    fun parseTerm(): Double {
        var value = parseNumber()
        while (index < sanitized.length) {
            val op = sanitized[index]
            if (op == '*' || op == '/') {
                index++
                val rhs = parseNumber()
                value = if (op == '*') value * rhs else {
                    if (rhs == 0.0) throw ArithmeticException("Division by zero")
                    value / rhs
                }
            } else {
                break
            }
        }
        return value
    }

    fun parseExpr(): Double {
        var value = parseTerm()
        while (index < sanitized.length) {
            val op = sanitized[index]
            if (op == '+' || op == '-') {
                index++
                val rhs = parseTerm()
                value = if (op == '+') value + rhs else value - rhs
            } else {
                break
            }
        }
        return value
    }

    val out = parseExpr()
    if (index != sanitized.length) throw IllegalArgumentException("Unexpected trailing char")
    return out
}

@Composable
fun PercentageCalculatorScreen(onBackClick: () -> Unit) {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var valueA by rememberSaveable { mutableStateOf("25") }
    var valueB by rememberSaveable { mutableStateOf("200") }

    val a = valueA.toDoubleOrNull() ?: 0.0
    val b = valueB.toDoubleOrNull() ?: 0.0

    val (answerLabel, answerValue, summary) = when (mode) {
        0 -> {
            val res = (a / 100.0) * b
            Triple(
                "Result",
                UnitConverterEngine.formatValue(res, 4),
                "${valueA.ifBlank { "0" }}% of ${valueB.ifBlank { "0" }} = ${UnitConverterEngine.formatValue(res, 4)}"
            )
        }
        1 -> {
            val res = if (b == 0.0) 0.0 else (a / b) * 100.0
            Triple(
                "Percentage",
                "${UnitConverterEngine.formatValue(res, 4)}%",
                "${valueA.ifBlank { "0" }} is ${UnitConverterEngine.formatValue(res, 4)}% of ${valueB.ifBlank { "0" }}"
            )
        }
        else -> {
            val res = if (a == 0.0) 0.0 else ((b - a) / a) * 100.0
            val sign = if (res >= 0) "+" else ""
            Triple(
                "Percentage Change",
                "$sign${UnitConverterEngine.formatValue(res, 4)}%",
                "From ${valueA.ifBlank { "0" }} to ${valueB.ifBlank { "0" }} is $sign${UnitConverterEngine.formatValue(res, 4)}%"
            )
        }
    }

    ToolScreenScaffold(
        title = "Percentage Calculator",
        subtitle = "RATIOS & CHANGES",
        tool = AeroTool.PERCENTAGE,
        onBackClick = onBackClick,
        toolId = "percentage_calculator"
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("X% of Y", "X / Y %", "% Change").forEachIndexed { idx, label ->
                    AeroChip(
                        label = label,
                        selected = mode == idx,
                        onClick = { mode = idx },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = valueA,
                        onValueChange = { valueA = it },
                        label = {
                            Text(
                                when (mode) {
                                    0 -> "Percentage (%)"
                                    1 -> "Part Value (X)"
                                    else -> "Initial Value"
                                }
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = AeroMonoFontFamily),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = valueB,
                        onValueChange = { valueB = it },
                        label = {
                            Text(
                                when (mode) {
                                    0 -> "Total Value (Y)"
                                    1 -> "Whole Value (Y)"
                                    else -> "Final Value"
                                }
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = AeroMonoFontFamily),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )
                }
            }
        }

        item {
            CopyableOutputCard(
                label = answerLabel,
                output = "$answerValue\n$summary",
                monospace = true
            )
        }
    }
}

data class AgeBreakdown(
    val years: Int,
    val months: Int,
    val days: Int,
    val totalDays: Long,
    val daysUntilNextBirthday: Int
)

internal fun calculateAgeBreakdown(
    birthYear: Int,
    birthMonthOneBased: Int,
    birthDay: Int,
    today: Calendar = Calendar.getInstance()
): AgeBreakdown? {
    val dob = Calendar.getInstance().apply {
        isLenient = false
        set(birthYear, birthMonthOneBased - 1, birthDay, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return try {
        dob.timeInMillis
        val now = (today.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (dob.after(now)) return null

        var years = now.get(Calendar.YEAR) - dob.get(Calendar.YEAR)
        var months = now.get(Calendar.MONTH) - dob.get(Calendar.MONTH)
        var days = now.get(Calendar.DAY_OF_MONTH) - dob.get(Calendar.DAY_OF_MONTH)

        if (days < 0) {
            months -= 1
            val prevMonth = (now.clone() as Calendar).apply {
                add(Calendar.MONTH, -1)
            }
            days += prevMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
        }
        if (months < 0) {
            years -= 1
            months += 12
        }

        val utc = java.util.TimeZone.getTimeZone("UTC")
        val nowUtcMs = Calendar.getInstance(utc).apply {
            clear()
            set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
        val dobUtcMs = Calendar.getInstance(utc).apply {
            clear()
            set(birthYear, birthMonthOneBased - 1, birthDay)
        }.timeInMillis
        val millisPerDay = 24L * 60L * 60L * 1000L
        val totalDays = ((nowUtcMs - dobUtcMs) / millisPerDay).coerceAtLeast(0L)

        val nextBirthday = Calendar.getInstance().apply {
            set(now.get(Calendar.YEAR), birthMonthOneBased - 1, birthDay, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(now)) add(Calendar.YEAR, 1)
        }
        val nextBirthdayUtcMs = Calendar.getInstance(utc).apply {
            clear()
            set(
                nextBirthday.get(Calendar.YEAR),
                nextBirthday.get(Calendar.MONTH),
                nextBirthday.get(Calendar.DAY_OF_MONTH)
            )
        }.timeInMillis
        val daysToNext = ((nextBirthdayUtcMs - nowUtcMs) / millisPerDay).toInt().coerceAtLeast(0)

        AgeBreakdown(years, months, days, totalDays, daysToNext)
    } catch (_: Exception) {
        null
    }
}

@Composable
fun AgeCalculatorScreen(onBackClick: () -> Unit) {
    val palette = AeroThemeTokens.palette
    var yearStr by rememberSaveable { mutableStateOf("1998") }
    var monthStr by rememberSaveable { mutableStateOf("6") }
    var dayStr by rememberSaveable { mutableStateOf("15") }

    val breakdown = remember(yearStr, monthStr, dayStr) {
        val y = yearStr.toIntOrNull()
        val m = monthStr.toIntOrNull()
        val d = dayStr.toIntOrNull()
        if (y != null && m != null && d != null && y in 1900..2100 && m in 1..12 && d in 1..31) {
            calculateAgeBreakdown(y, m, d)
        } else {
            null
        }
    }

    ToolScreenScaffold(
        title = "Age Calculator",
        subtitle = "EXACT AGE & COUNTDOWN",
        tool = AeroTool.AGE_CALCULATOR,
        onBackClick = onBackClick,
        toolId = "age_calculator"
    ) {
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "DATE OF BIRTH",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.sp
                        ),
                        color = palette.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = dayStr,
                            onValueChange = { if (it.length <= 2) dayStr = it.filter(Char::isDigit) },
                            label = { Text("Day") },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = AeroMonoFontFamily),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = monthStr,
                            onValueChange = { if (it.length <= 2) monthStr = it.filter(Char::isDigit) },
                            label = { Text("Month") },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = AeroMonoFontFamily),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = yearStr,
                            onValueChange = { if (it.length <= 4) yearStr = it.filter(Char::isDigit) },
                            label = { Text("Year") },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = AeroMonoFontFamily),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1.3f),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                    }
                }
            }
        }

        item {
            if (breakdown == null) {
                AeroInfoNoticeCard(
                    text = "Enter a valid past date (Day 1–31, Month 1–12, Year 1900–current).",
                    isError = true
                )
            } else {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "EXACT AGE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.accent
                        )
                        Text(
                            text = "${breakdown.years}y · ${breakdown.months}m · ${breakdown.days}d",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.textPrimary
                        )
                        AeroDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AeroStatBox(
                                label = "Total days",
                                value = String.format(Locale.US, "%,d", breakdown.totalDays),
                                modifier = Modifier.weight(1f)
                            )
                            AeroStatBox(
                                label = "Next birthday",
                                value = if (breakdown.daysUntilNextBirthday == 0) "TODAY" else "${breakdown.daysUntilNextBirthday}d",
                                highlightAccent = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
