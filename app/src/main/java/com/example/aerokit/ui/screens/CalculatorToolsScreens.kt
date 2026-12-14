package com.example.aerokit.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.data.UnitConverterEngine
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import java.util.Calendar
import java.util.Locale

private val BASIC_CALC_OPERATORS = setOf("÷", "×", "-", "+", "%")

@Composable
fun BasicCalculatorScreen(onBackClick: () -> Unit) {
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
        subtitle = "Fast everyday arithmetic",
        tool = AeroTool.CALCULATOR,
        onBackClick = onBackClick
    ) {
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                elevated = true,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = expression.ifEmpty { "0" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = result,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 38.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowKeys ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowKeys.forEach { key ->
                            val isOperator = key in BASIC_CALC_OPERATORS
                            val isEquals = key == "="
                            val isClear = key == "C" || key == "⌫"
                            val containerColor = when {
                                isEquals -> MaterialTheme.colorScheme.primary
                                isOperator -> MaterialTheme.colorScheme.primaryContainer
                                isClear -> MaterialTheme.colorScheme.secondaryContainer
                                else -> MaterialTheme.colorScheme.surface
                            }
                            val contentColor = when {
                                isEquals -> MaterialTheme.colorScheme.onPrimary
                                isOperator -> MaterialTheme.colorScheme.onPrimaryContainer
                                isClear -> MaterialTheme.colorScheme.onSecondaryContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            }

                            Button(
                                onClick = { onKey(key) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(62.dp),
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = containerColor,
                                    contentColor = contentColor
                                ),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp)
                            ) {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "RECENT CALCULATIONS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        history.forEach { entry ->
                            Text(
                                text = entry,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
        subtitle = "Percentages, ratios, and changes",
        tool = AeroTool.PERCENTAGE,
        onBackClick = onBackClick
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("X% of Y", "X / Y %", "% Change").forEachIndexed { idx, label ->
                    LiquidGlassChip(
                        label = label,
                        selected = mode == idx,
                        onClick = { mode = idx },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                elevated = true,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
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
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true
                    )
                }
            }
        }

        item {
            CopyableOutputCard(
                label = answerLabel,
                output = "$answerValue\n$summary"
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
        dob.timeInMillis // validates lenient=false date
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

        val totalDays = ((now.timeInMillis - dob.timeInMillis) / (24L * 60L * 60L * 1000L)).coerceAtLeast(0L)

        val nextBirthday = Calendar.getInstance().apply {
            set(now.get(Calendar.YEAR), birthMonthOneBased - 1, birthDay, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(now)) add(Calendar.YEAR, 1)
        }
        val daysToNext = ((nextBirthday.timeInMillis - now.timeInMillis) / (24L * 60L * 60L * 1000L)).toInt()

        AgeBreakdown(years, months, days, totalDays, daysToNext)
    } catch (_: Exception) {
        null
    }
}

@Composable
fun AgeCalculatorScreen(onBackClick: () -> Unit) {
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
        subtitle = "Exact age & birthday countdown",
        tool = AeroTool.AGE_CALCULATOR,
        onBackClick = onBackClick
    ) {
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                elevated = true,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "DATE OF BIRTH",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = dayStr,
                            onValueChange = { if (it.length <= 2) dayStr = it.filter(Char::isDigit) },
                            label = { Text("Day") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = monthStr,
                            onValueChange = { if (it.length <= 2) monthStr = it.filter(Char::isDigit) },
                            label = { Text("Month") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = yearStr,
                            onValueChange = { if (it.length <= 4) yearStr = it.filter(Char::isDigit) },
                            label = { Text("Year") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1.3f),
                            shape = RoundedCornerShape(14.dp),
                            singleLine = true
                        )
                    }
                }
            }
        }

        item {
            if (breakdown == null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = "Enter a valid past date (Day 1–31, Month 1–12, Year 1900–current).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    elevated = true,
                    tintColor = MaterialTheme.colorScheme.primary,
                    contentPadding = PaddingValues(22.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "EXACT AGE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${breakdown.years} years, ${breakdown.months} months, ${breakdown.days} days",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Total days lived", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = String.format(Locale.US, "%,d days", breakdown.totalDays),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Next birthday", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = if (breakdown.daysUntilNextBirthday == 0) "Today!" else "${breakdown.daysUntilNextBirthday} days",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
