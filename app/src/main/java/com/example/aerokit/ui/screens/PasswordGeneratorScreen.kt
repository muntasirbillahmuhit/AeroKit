package com.example.aerokit.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.aerokit.data.GeneratedPasswordResult
import com.example.aerokit.data.PasswordConfig
import com.example.aerokit.data.PasswordGeneratorEngine
import com.example.aerokit.data.PasswordStrengthLevel
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun PasswordGeneratorScreen(onBackClick: () -> Unit) {
    val clipboard = LocalClipboardManager.current

    var length by rememberSaveable { mutableIntStateOf(16) }
    var useUpper by rememberSaveable { mutableStateOf(true) }
    var useLower by rememberSaveable { mutableStateOf(true) }
    var useDigits by rememberSaveable { mutableStateOf(true) }
    var useSymbols by rememberSaveable { mutableStateOf(true) }
    var excludeAmbiguous by rememberSaveable { mutableStateOf(false) }
    var requireEachSelected by rememberSaveable { mutableStateOf(true) }
    var customSymbols by rememberSaveable { mutableStateOf(PasswordGeneratorEngine.DEFAULT_SYMBOLS) }
    var seed by rememberSaveable { mutableIntStateOf(0) }

    var copiedPrimary by remember { mutableStateOf(false) }
    var copiedBatchIndex by remember { mutableStateOf<Int?>(null) }
    var setGuardHint by remember { mutableStateOf(false) }
    var batchPasswords by remember { mutableStateOf<List<GeneratedPasswordResult>>(emptyList()) }

    val config = remember(
        length,
        useUpper,
        useLower,
        useDigits,
        useSymbols,
        excludeAmbiguous,
        requireEachSelected,
        customSymbols
    ) {
        PasswordConfig(
            length = length,
            includeUppercase = useUpper,
            includeLowercase = useLower,
            includeDigits = useDigits,
            includeSymbols = useSymbols,
            excludeAmbiguous = excludeAmbiguous,
            requireEachSelectedType = requireEachSelected,
            customSymbols = customSymbols
        )
    }

    val generated = remember(config, seed) {
        PasswordGeneratorEngine.generate(config)
    }

    LaunchedEffect(copiedPrimary) {
        if (copiedPrimary) {
            delay(1500L)
            copiedPrimary = false
        }
    }

    LaunchedEffect(copiedBatchIndex) {
        if (copiedBatchIndex != null) {
            delay(1500L)
            copiedBatchIndex = null
        }
    }

    LaunchedEffect(setGuardHint) {
        if (setGuardHint) {
            delay(2200L)
            setGuardHint = false
        }
    }

    fun tryToggleCategory(current: Boolean, apply: (Boolean) -> Unit, nextValue: Boolean) {
        if (!nextValue && current && config.activeCategoryCount <= 1) {
            setGuardHint = true
            return
        }
        setGuardHint = false
        apply(nextValue)
    }

    val strengthColor by animateColorAsState(
        targetValue = when (generated.strength.level) {
            PasswordStrengthLevel.WEAK -> MaterialTheme.colorScheme.error
            PasswordStrengthLevel.FAIR -> MaterialTheme.colorScheme.tertiary
            PasswordStrengthLevel.GOOD -> MaterialTheme.colorScheme.secondary
            PasswordStrengthLevel.STRONG,
            PasswordStrengthLevel.VERY_STRONG -> MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(250),
        label = "strength_color"
    )
    val animatedStrengthProgress by animateFloatAsState(
        targetValue = generated.strength.progress,
        animationSpec = tween(250),
        label = "strength_progress"
    )

    val digitColor = MaterialTheme.colorScheme.primary
    val symbolColor = MaterialTheme.colorScheme.tertiary
    val letterColor = MaterialTheme.colorScheme.onSurface
    val styledPassword = remember(generated.password, digitColor, symbolColor, letterColor) {
        buildAnnotatedString {
            for (ch in generated.password) {
                val color = when {
                    ch.isDigit() -> digitColor
                    !ch.isLetterOrDigit() -> symbolColor
                    else -> letterColor
                }
                withStyle(SpanStyle(color = color)) {
                    append(ch)
                }
            }
        }
    }

    val lengthPresets = remember { listOf(8, 12, 16, 24, 32, 48) }

    ToolScreenScaffold(
        title = "Password Generator",
        subtitle = "Secure length & character set builder",
        tool = AeroTool.PASSWORD_GENERATOR,
        onBackClick = onBackClick
    ) {
        // Hero Generated Password & Strength Card
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                elevated = true,
                tintColor = strengthColor,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "GENERATED PASSWORD",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = strengthColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "${generated.strength.level.label} · ${generated.strength.entropyBits.roundToInt()} bits",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = strengthColor,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("password_strength_badge")
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = styledPassword,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                                .testTag("password_output_text")
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedStrengthProgress)
                                .clip(RoundedCornerShape(999.dp))
                                .background(strengthColor)
                        )
                    }

                    Text(
                        text = buildString {
                            append("Pool ${generated.strength.poolSize} chars · ")
                            append("${generated.strength.upperCount} upper · ")
                            append("${generated.strength.lowerCount} lower · ")
                            append("${generated.strength.digitCount} digits · ")
                            append("${generated.strength.symbolCount} symbols")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { seed++ },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("password_generate_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Generate New")
                        }
                        FilledTonalButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(generated.password))
                                copiedPrimary = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("password_copy_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(if (copiedPrimary) "Copied" else "Copy")
                        }
                    }
                }
            }
        }

        // Length Customization Card
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                elevated = true,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PASSWORD LENGTH",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "$length characters",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("password_length_label")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                if (length > PasswordGeneratorEngine.MIN_LENGTH) length--
                            },
                            enabled = length > PasswordGeneratorEngine.MIN_LENGTH,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("password_length_minus")
                        ) {
                            Text("−", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }

                        Slider(
                            value = length.toFloat(),
                            onValueChange = { length = it.roundToInt() },
                            valueRange = PasswordGeneratorEngine.MIN_LENGTH.toFloat()..PasswordGeneratorEngine.MAX_LENGTH.toFloat(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("password_length_slider")
                        )

                        FilledTonalIconButton(
                            onClick = {
                                if (length < PasswordGeneratorEngine.MAX_LENGTH) length++
                            },
                            enabled = length < PasswordGeneratorEngine.MAX_LENGTH,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("password_length_plus")
                        ) {
                            Text("+", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(lengthPresets) { preset ->
                            LiquidGlassChip(
                                label = "$preset",
                                selected = length == preset,
                                onClick = { length = preset },
                                modifier = Modifier.testTag("password_length_chip_$preset")
                            )
                        }
                    }
                }
            }
        }

        // Character Sets & Security Rules Card
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                elevated = true,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CHARACTER SETS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (setGuardHint) {
                        Text(
                            text = "At least one character set must remain enabled.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    PasswordOptionSwitch(
                        title = "Uppercase letters",
                        subtitle = "A–Z",
                        checked = useUpper,
                        testTag = "password_toggle_uppercase",
                        onCheckedChange = { next -> tryToggleCategory(useUpper, { useUpper = it }, next) }
                    )
                    PasswordOptionSwitch(
                        title = "Lowercase letters",
                        subtitle = "a–z",
                        checked = useLower,
                        testTag = "password_toggle_lowercase",
                        onCheckedChange = { next -> tryToggleCategory(useLower, { useLower = it }, next) }
                    )
                    PasswordOptionSwitch(
                        title = "Digits",
                        subtitle = "0–9",
                        checked = useDigits,
                        testTag = "password_toggle_digits",
                        onCheckedChange = { next -> tryToggleCategory(useDigits, { useDigits = it }, next) }
                    )
                    PasswordOptionSwitch(
                        title = "Special symbols",
                        subtitle = customSymbols.ifBlank { PasswordGeneratorEngine.DEFAULT_SYMBOLS },
                        checked = useSymbols,
                        testTag = "password_toggle_symbols",
                        onCheckedChange = { next -> tryToggleCategory(useSymbols, { useSymbols = it }, next) }
                    )

                    AnimatedVisibility(visible = useSymbols) {
                        Column(
                            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = customSymbols,
                                onValueChange = { customSymbols = it },
                                label = { Text("Allowed symbols") },
                                placeholder = { Text(PasswordGeneratorEngine.DEFAULT_SYMBOLS) },
                                singleLine = true,
                                trailingIcon = {
                                    if (customSymbols != PasswordGeneratorEngine.DEFAULT_SYMBOLS) {
                                        AeroActionIcon(
                                            vector = AeroVectors.Refresh,
                                            contentDescription = "Reset default symbols",
                                            onClick = { customSymbols = PasswordGeneratorEngine.DEFAULT_SYMBOLS }
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("password_custom_symbols_input"),
                                shape = RoundedCornerShape(14.dp)
                            )
                            Text(
                                text = "Letters and numbers are automatically ignored here; defaults apply if left empty.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )

                    Text(
                        text = "SECURITY RULES",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )

                    PasswordOptionSwitch(
                        title = "Exclude ambiguous characters",
                        subtitle = "Avoid 0, O, o, 1, l, I",
                        checked = excludeAmbiguous,
                        testTag = "password_toggle_ambiguous",
                        onCheckedChange = { excludeAmbiguous = it }
                    )
                    PasswordOptionSwitch(
                        title = "Require every selected set",
                        subtitle = "Include at least 1 char from each active set",
                        checked = requireEachSelected,
                        testTag = "password_toggle_require_each",
                        onCheckedChange = { requireEachSelected = it }
                    )
                }
            }
        }

        // Batch Options Card
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "BATCH OPTIONS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        FilledTonalButton(
                            onClick = {
                                batchPasswords = PasswordGeneratorEngine.generateBatch(config, 5)
                                copiedBatchIndex = null
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("password_batch_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (batchPasswords.isEmpty()) "Generate 5" else "Refresh 5")
                        }
                    }

                    if (batchPasswords.isEmpty()) {
                        Text(
                            text = "Generate five extra passwords at once using your current length and character rules.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        batchPasswords.forEachIndexed { idx, item ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.password,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    AeroActionIcon(
                                        vector = if (copiedBatchIndex == idx) AeroVectors.Check else AeroVectors.ContentCopy,
                                        contentDescription = "Copy password option ${idx + 1}",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("password_batch_copy_$idx"),
                                        onClick = {
                                            clipboard.setText(AnnotatedString(item.password))
                                            copiedBatchIndex = idx
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PasswordOptionSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
