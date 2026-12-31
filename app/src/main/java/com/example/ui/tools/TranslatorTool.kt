package com.example.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.logic.NetworkApi
import com.example.data.logic.TranslationLanguage
import com.example.data.logic.TranslationResult
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.launch

@Composable
fun TranslatorTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("translator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var sourceLang by remember { mutableStateOf(NetworkApi.TRANSLATION_LANGUAGES.first()) } // Auto Detect
    var targetLang by remember { mutableStateOf(NetworkApi.TARGET_TRANSLATION_LANGUAGES.first()) } // English
    var fromMenuOpen by remember { mutableStateOf(false) }
    var toMenuOpen by remember { mutableStateOf(false) }

    var inputText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<TranslationResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun runTranslate() {
        if (inputText.isBlank()) {
            vm.showToast("Enter text to translate", ToastTone.ERROR)
            return
        }
        isLoading = true
        errorMsg = null
        scope.launch {
            NetworkApi.translateText(inputText, sourceLang.code, targetLang.code)
                .onSuccess {
                    result = it
                    errorMsg = null
                    vm.haptic(10L)
                }
                .onFailure {
                    errorMsg = it.message ?: "Translation failed. Check your connection."
                    vm.showToast(errorMsg!!, ToastTone.ERROR)
                }
            isLoading = false
        }
    }

    StandardToolScreen {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
            bottomSpacing = 2.dp,
        )

        AeroCard(contentPadding = PaddingValues(12.dp)) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                LanguageDropdownBox(
                    label = "From",
                    selected = sourceLang,
                    expanded = fromMenuOpen,
                    onExpandedChange = { fromMenuOpen = it },
                    options = NetworkApi.TRANSLATION_LANGUAGES,
                    onSelect = { sourceLang = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("translator_from_dropdown"),
                )

                val swapInteraction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .pressScale(swapInteraction, pressedScale = 0.9f)
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.surface2)
                        .border(1.dp, c.divider, RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = swapInteraction,
                            indication = ripple(),
                            enabled = sourceLang.code != "auto",
                            onClick = {
                                val oldFrom = sourceLang
                                sourceLang = targetLang
                                targetLang = oldFrom
                                result?.let {
                                    val prevInput = inputText
                                    inputText = it.translatedText
                                    result = it.copy(translatedText = prevInput, detectedSourceCode = null)
                                }
                                vm.haptic(8L)
                            },
                        )
                        .testTag("translator_swap_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SwapHoriz,
                        contentDescription = "Swap languages",
                        tint = if (sourceLang.code != "auto") c.ink else c.muted,
                        modifier = Modifier.size(20.dp),
                    )
                }

                LanguageDropdownBox(
                    label = "To",
                    selected = targetLang,
                    expanded = toMenuOpen,
                    onExpandedChange = { toMenuOpen = it },
                    options = NetworkApi.TARGET_TRANSLATION_LANGUAGES,
                    onSelect = { targetLang = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("translator_to_dropdown"),
                )
            }
        }

        AeroCard {
            AeroTextField(
                value = inputText,
                onValueChange = {
                    inputText = it
                    errorMsg = null
                },
                placeholder = "Enter text to translate",
                singleLine = false,
                minLines = 5,
                modifier = Modifier.testTag("translator_input"),
            )
            if (inputText.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "${inputText.length} chars",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 11.sp,
                    )
                    AeroButton(
                        text = "Clear",
                        variant = AeroButtonVariant.GHOST,
                        compact = true,
                        onClick = {
                            inputText = ""
                            result = null
                            errorMsg = null
                        },
                        modifier = Modifier.testTag("translator_clear_button"),
                    )
                }
            }
        }

        AeroButton(
            text = if (isLoading) "Translating…" else "Translate",
            icon = Icons.Outlined.Translate,
            variant = AeroButtonVariant.ACCENT,
            enabled = !isLoading,
            onClick = { runTranslate() },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("translator_translate_button"),
        )

        when {
            isLoading -> {
                AeroCard(contentPadding = PaddingValues(vertical = 36.dp, horizontal = 16.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CircularProgressIndicator(
                            color = c.accent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Translating…",
                            color = c.muted,
                            fontFamily = AeroMono,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
            !errorMsg.isNullOrBlank() -> {
                AeroCard(
                    modifier = Modifier.border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                            Text(errorMsg!!, color = c.accent, fontFamily = AeroSans, fontSize = 13.sp)
                        }
                        AeroButton(
                            text = "Retry",
                            variant = AeroButtonVariant.SECONDARY,
                            compact = true,
                            onClick = { runTranslate() },
                        )
                    }
                }
            }
            result != null -> {
                val res = result!!
                AeroCard(modifier = Modifier.testTag("translator_result_card")) {
                    val detectedLabel = if (sourceLang.code == "auto" && !res.detectedSourceCode.isNullOrBlank()) {
                        "${NetworkApi.languageNameForCode(res.detectedSourceCode)} → ${targetLang.name}"
                    } else {
                        targetLang.name
                    }
                    AeroSectionHeader(detectedLabel)
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.bg)
                            .border(1.dp, c.divider, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                    ) {
                        Text(
                            text = res.translatedText,
                            color = c.ink,
                            fontFamily = AeroSans,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            modifier = Modifier.testTag("translator_output"),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CopyButton(
                            text = res.translatedText,
                            onCopy = { vm.copyText(it, "Translation copied") },
                            modifier = Modifier.testTag("translator_copy_button"),
                        )
                        AeroButton(
                            text = "Use as Input",
                            variant = AeroButtonVariant.SECONDARY,
                            compact = true,
                            onClick = {
                                inputText = res.translatedText
                            },
                            modifier = Modifier.testTag("translator_use_as_input"),
                        )
                    }
                }
            }
            else -> {
                AeroEmptyState(
                    icon = Icons.Outlined.Translate,
                    title = "Ready to translate",
                    message = "Enter text to translate between languages",
                    modifier = Modifier.testTag("translator_empty_state"),
                )
            }
        }
    }
}

@Composable
private fun LanguageDropdownBox(
    label: String,
    selected: TranslationLanguage,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    options: List<TranslationLanguage>,
    onSelect: (TranslationLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    Column(modifier = modifier) {
        Text(
            text = label.uppercase(),
            color = c.muted,
            fontFamily = AeroMono,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp,
        )
        Spacer(Modifier.height(4.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.bg)
                    .border(1.dp, c.divider, RoundedCornerShape(12.dp))
                    .clickable { onExpandedChange(true) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = selected.name,
                    color = c.ink,
                    fontFamily = AeroSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ArrowDropUp else Icons.Outlined.ArrowDropDown,
                    contentDescription = "Select $label language",
                    tint = c.muted,
                    modifier = Modifier.size(18.dp),
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) },
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.name,
                                fontFamily = AeroSans,
                                fontWeight = if (option == selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (option == selected) c.accent else c.ink,
                            )
                        },
                        onClick = {
                            onSelect(option)
                            onExpandedChange(false)
                        },
                    )
                }
            }
        }
    }
}
