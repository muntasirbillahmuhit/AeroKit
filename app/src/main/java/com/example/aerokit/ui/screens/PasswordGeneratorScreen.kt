package com.example.aerokit.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.data.GeneratedPasswordResult
import com.example.aerokit.data.PasswordConfig
import com.example.aerokit.data.PasswordGeneratorEngine
import com.example.aerokit.data.PasswordStrengthLevel
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSlider
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun PasswordGeneratorScreen(onBackClick: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val palette = AeroThemeTokens.palette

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

    val strengthColor = when (generated.strength.level) {
        PasswordStrengthLevel.WEAK -> palette.accent
        PasswordStrengthLevel.FAIR -> palette.instrumentWarn
        PasswordStrengthLevel.GOOD -> palette.textPrimary
        PasswordStrengthLevel.STRONG,
        PasswordStrengthLevel.VERY_STRONG -> palette.instrumentOk
    }
    val animatedStrengthProgress by animateFloatAsState(
        targetValue = generated.strength.progress,
        animationSpec = tween(250),
        label = "strength_progress"
    )

    val digitColor = palette.accent
    val symbolColor = palette.textSecondary
    val letterColor = palette.textPrimary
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
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                borderColor = if (generated.strength.level == PasswordStrengthLevel.WEAK) palette.accent else palette.divider,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "GENERATED PASSWORD",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.textSecondary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.surfaceSecondary)
                                .border(1.dp, strengthColor, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${generated.strength.level.label.uppercase()} · ${generated.strength.entropyBits.roundToInt()} BITS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = strengthColor,
                                modifier = Modifier.testTag("password_strength_badge")
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceSecondary)
                            .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = styledPassword,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.testTag("password_output_text")
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.divider)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedStrengthProgress)
                                .clip(RoundedCornerShape(4.dp))
                                .background(strengthColor)
                        )
                    }

                    Text(
                        text = buildString {
                            append("POOL ${generated.strength.poolSize} · ")
                            append("${generated.strength.upperCount} UPPER · ")
                            append("${generated.strength.lowerCount} LOWER · ")
                            append("${generated.strength.digitCount} DIGITS · ")
                            append("${generated.strength.symbolCount} SYMBOLS")
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.textSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AeroPrimaryButton(
                            onClick = { seed++ },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("password_generate_button")
                        ) {
                            Text("Generate New")
                        }
                        AeroSecondaryButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(generated.password))
                                copiedPrimary = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("password_copy_button")
                        ) {
                            Text(if (copiedPrimary) "Copied" else "Copy")
                        }
                    }
                }
            }
        }

        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PASSWORD LENGTH",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.textSecondary
                        )
                        Text(
                            text = "$length characters",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier.testTag("password_length_label")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AeroSecondaryButton(
                            onClick = {
                                if (length > PasswordGeneratorEngine.MIN_LENGTH) length--
                            },
                            enabled = length > PasswordGeneratorEngine.MIN_LENGTH,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("password_length_minus")
                        ) {
                            Text("−", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }

                        AeroSlider(
                            value = length.toFloat(),
                            onValueChange = { length = it.roundToInt() },
                            valueRange = PasswordGeneratorEngine.MIN_LENGTH.toFloat()..PasswordGeneratorEngine.MAX_LENGTH.toFloat(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("password_length_slider")
                        )

                        AeroSecondaryButton(
                            onClick = {
                                if (length < PasswordGeneratorEngine.MAX_LENGTH) length++
                            },
                            enabled = length < PasswordGeneratorEngine.MAX_LENGTH,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("password_length_plus")
                        ) {
                            Text("+", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(lengthPresets) { preset ->
                            AeroChip(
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

        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CHARACTER SETS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = palette.textSecondary
                    )

                    if (setGuardHint) {
                        Text(
                            text = "At least one character set must remain enabled.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.accent
                        )
                    }

                    PasswordOptionSwitch(
                        title = "Uppercase letters",
                        subtitle = "A–Z",
                        checked = useUpper,
                        testTag = "password_toggle_uppercase",
                        onCheckedChange = { next -> tryToggleCategory(useUpper, { useUpper = it }, next) }
                    )
                    AeroDivider()
                    PasswordOptionSwitch(
                        title = "Lowercase letters",
                        subtitle = "a–z",
                        checked = useLower,
                        testTag = "password_toggle_lowercase",
                        onCheckedChange = { next -> tryToggleCategory(useLower, { useLower = it }, next) }
                    )
                    AeroDivider()
                    PasswordOptionSwitch(
                        title = "Digits",
                        subtitle = "0–9",
                        checked = useDigits,
                        testTag = "password_toggle_digits",
                        onCheckedChange = { next -> tryToggleCategory(useDigits, { useDigits = it }, next) }
                    )
                    AeroDivider()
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
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = AeroMonoFontFamily),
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
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.textPrimary,
                                    unfocusedBorderColor = palette.divider,
                                    focusedContainerColor = palette.surfaceSecondary,
                                    unfocusedContainerColor = palette.surfaceSecondary
                                )
                            )
                            Text(
                                text = "Letters and numbers are automatically ignored here; defaults apply if left empty.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }

                    AeroDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Text(
                        text = "SECURITY RULES",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = palette.textSecondary
                    )

                    PasswordOptionSwitch(
                        title = "Exclude ambiguous characters",
                        subtitle = "Avoid 0, O, o, 1, l, I",
                        checked = excludeAmbiguous,
                        testTag = "password_toggle_ambiguous",
                        onCheckedChange = { excludeAmbiguous = it }
                    )
                    AeroDivider()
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

        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "BATCH OPTIONS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.textSecondary
                        )
                        AeroSecondaryButton(
                            onClick = {
                                batchPasswords = PasswordGeneratorEngine.generateBatch(config, 5)
                                copiedBatchIndex = null
                            },
                            modifier = Modifier.testTag("password_batch_button")
                        ) {
                            Text(if (batchPasswords.isEmpty()) "Generate 5" else "Refresh 5")
                        }
                    }

                    if (batchPasswords.isEmpty()) {
                        Text(
                            text = "Generate five extra passwords at once using your current length and character rules.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    } else {
                        batchPasswords.forEachIndexed { idx, item ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.surfaceSecondary)
                                    .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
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
                                            fontFamily = AeroMonoFontFamily
                                        ),
                                        color = palette.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    AeroActionIcon(
                                        vector = if (copiedBatchIndex == idx) AeroVectors.Check else AeroVectors.ContentCopy,
                                        contentDescription = "Copy password option ${idx + 1}",
                                        tint = if (copiedBatchIndex == idx) palette.accent else palette.textPrimary,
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
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = {
                AeroHaptics.tick(context)
                onCheckedChange(it)
            },
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.surfaceSecondary
            )
        )
    }
}
