package com.example.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.logic.EncryptionAlgorithm
import com.example.data.logic.TextToolsLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TextEncryptionTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("text_encryption")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var input by remember { mutableStateOf("") }
    var algorithm by remember { mutableStateOf(EncryptionAlgorithm.AES_256) }
    var algorithmExpanded by remember { mutableStateOf(false) }
    var secretKey by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf("") }
    var outputLabel by remember { mutableStateOf("Result") }
    var isLegacyResult by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    StandardToolScreen {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            bottomSpacing = 2.dp,
        )

        AeroCard {
            AeroTextField(
                value = input,
                onValueChange = {
                    input = it
                    errorMsg = null
                },
                label = "Text to Encrypt/Decrypt",
                placeholder = "Enter plain text or ciphertext…",
                singleLine = false,
                minLines = 5,
                modifier = Modifier.testTag("encryption_input"),
            )
            if (input.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "${input.length} chars",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 11.sp,
                    )
                    AeroButton(
                        text = "Clear",
                        variant = AeroButtonVariant.GHOST,
                        compact = true,
                        onClick = {
                            input = ""
                            errorMsg = null
                        },
                        modifier = Modifier.testTag("encryption_clear_input"),
                    )
                }
            }
        }

        AeroCard {
            Text(
                text = "ALGORITHM",
                color = c.muted,
                fontFamily = AeroMono,
                fontSize = 10.5.sp,
                letterSpacing = 0.8.sp,
            )
            Spacer(Modifier.height(6.dp))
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
                        .clickable(enabled = !isBusy) { algorithmExpanded = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("encryption_algorithm_dropdown"),
                ) {
                    Text(
                        text = algorithm.label,
                        color = c.ink,
                        fontFamily = AeroSans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                    )
                    Icon(
                        imageVector = if (algorithmExpanded) Icons.Outlined.ArrowDropUp else Icons.Outlined.ArrowDropDown,
                        contentDescription = "Choose algorithm",
                        tint = c.muted,
                        modifier = Modifier.size(20.dp),
                    )
                }
                DropdownMenu(
                    expanded = algorithmExpanded,
                    onDismissRequest = { algorithmExpanded = false },
                ) {
                    EncryptionAlgorithm.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.label,
                                    fontFamily = AeroSans,
                                    fontWeight = if (option == algorithm) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (option == algorithm) c.accent else c.ink,
                                )
                            },
                            onClick = {
                                algorithm = option
                                algorithmExpanded = false
                                errorMsg = null
                            },
                        )
                    }
                }
            }

            if (algorithm.requiresKey) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "SECRET PASSPHRASE",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontSize = 10.5.sp,
                    letterSpacing = 0.8.sp,
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = secretKey,
                    onValueChange = {
                        secretKey = it
                        errorMsg = null
                    },
                    placeholder = {
                        Text(
                            text = "Enter passphrase…",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 13.5.sp,
                        )
                    },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showKey) "Hide secret passphrase" else "Show secret passphrase",
                                tint = c.muted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                    textStyle = TextStyle(color = c.ink, fontFamily = AeroMono, fontSize = 13.5.sp),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.divider,
                        focusedContainerColor = c.bg,
                        unfocusedContainerColor = c.bg,
                        cursorColor = c.accent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("encryption_secret_key"),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Derived with PBKDF2-HMAC-SHA256 (${"%,d".format(TextToolsLogic.PBKDF2_ITERATIONS)} iterations) and a random 16-byte salt.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 12.sp,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AeroButton(
                text = if (isBusy) "Working…" else if (algorithm == EncryptionAlgorithm.SHA_256) "Hash" else "Encrypt",
                icon = Icons.Outlined.Lock,
                variant = AeroButtonVariant.ACCENT,
                enabled = !isBusy,
                onClick = {
                    if (isBusy) return@AeroButton
                    val curInput = input
                    val curAlg = algorithm
                    val curKey = secretKey
                    scope.launch {
                        isBusy = true
                        val result = withContext(Dispatchers.Default) {
                            TextToolsLogic.encryptOrHashText(curInput, curAlg, curKey)
                        }
                        isBusy = false
                        result
                            .onSuccess {
                                output = it
                                isLegacyResult = false
                                outputLabel = when (curAlg) {
                                    EncryptionAlgorithm.SHA_256 -> "SHA-256 Hash"
                                    EncryptionAlgorithm.BASE64 -> "Encoded Output"
                                    else -> "Encrypted Output (v2 AES-GCM)"
                                }
                                errorMsg = null
                                vm.haptic(12L)
                            }
                            .onFailure {
                                errorMsg = it.message ?: "Encryption failed."
                                vm.showToast(errorMsg!!, ToastTone.ERROR)
                            }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("encryption_encrypt_button"),
            )
            AeroButton(
                text = if (isBusy) "Working…" else "Decrypt",
                icon = Icons.Outlined.LockOpen,
                variant = AeroButtonVariant.SECONDARY,
                enabled = algorithm.supportsDecrypt && !isBusy,
                onClick = {
                    if (isBusy) return@AeroButton
                    val curInput = input
                    val curAlg = algorithm
                    val curKey = secretKey
                    scope.launch {
                        isBusy = true
                        val result = withContext(Dispatchers.Default) {
                            TextToolsLogic.decryptTextDetailed(curInput, curAlg, curKey)
                        }
                        isBusy = false
                        result
                            .onSuccess { dec ->
                                output = dec.text
                                isLegacyResult = dec.isLegacy
                                outputLabel = when {
                                    curAlg == EncryptionAlgorithm.BASE64 -> "Decoded Output"
                                    dec.isLegacy -> "Decrypted Output · Legacy"
                                    else -> "Decrypted Output"
                                }
                                errorMsg = null
                                vm.haptic(12L)
                            }
                            .onFailure {
                                errorMsg = it.message ?: "Decryption failed. Check passphrase and ciphertext."
                                vm.showToast(errorMsg!!, ToastTone.ERROR)
                            }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("encryption_decrypt_button"),
            )
        }

        if (isBusy && algorithm.requiresKey) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                CircularProgressIndicator(
                    color = c.accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Running PBKDF2-HMAC-SHA256 key derivation…",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 12.sp,
                )
            }
        }

        if (!errorMsg.isNullOrBlank()) {
            AeroCard(
                modifier = Modifier
                    .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                contentPadding = PaddingValues(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = errorMsg!!,
                        color = c.accent,
                        fontFamily = AeroSans,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        if (output.isNotEmpty()) {
            AeroCard {
                AeroSectionHeader(outputLabel)
                if (isLegacyResult) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.accent.copy(alpha = 0.1f))
                            .border(1.dp, c.accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("encryption_legacy_badge"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = "Legacy encryption format",
                            tint = c.accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Legacy AES-CBC format detected (unauthenticated, zero-padded key). Re-encrypt this text to upgrade it to v2 AES-GCM.",
                            color = c.ink,
                            fontFamily = AeroSans,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.bg)
                        .border(1.dp, c.divider, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                ) {
                    Text(
                        text = output,
                        color = c.ink,
                        fontFamily = AeroMono,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.testTag("encryption_output"),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CopyButton(
                        text = output,
                        onCopy = { vm.copyText(it, "Result copied") },
                        modifier = Modifier.testTag("encryption_copy_output"),
                    )
                    AeroButton(
                        text = "Use as Input",
                        variant = AeroButtonVariant.SECONDARY,
                        compact = true,
                        onClick = {
                            input = output
                            errorMsg = null
                        },
                        modifier = Modifier.testTag("encryption_use_as_input"),
                    )
                    AeroButton(
                        text = "Clear",
                        variant = AeroButtonVariant.GHOST,
                        compact = true,
                        onClick = {
                            output = ""
                            isLegacyResult = false
                        },
                        modifier = Modifier.testTag("encryption_clear_output"),
                    )
                }
            }
        }

        AeroCard {
            AeroSectionHeader("Algorithm Info", leadingIcon = Icons.Outlined.Info)
            Spacer(Modifier.height(10.dp))
            AlgorithmBullet("AES-256 / AES-128 (v2): Authenticated AES-GCM encryption with a random 12-byte IV, 128-bit tag, and PBKDF2-HMAC-SHA256 (600,000 iterations, random 16-byte salt).")
            Spacer(Modifier.height(6.dp))
            AlgorithmBullet("Legacy AES-CBC: Older unprefixed ciphertexts can still be decrypted for compatibility and are labelled as legacy.")
            Spacer(Modifier.height(6.dp))
            AlgorithmBullet("Base64: Reversible text encoding for safe transport, not true encryption.")
            Spacer(Modifier.height(6.dp))
            AlgorithmBullet("SHA-256: One-way cryptographic hash. Output cannot be decrypted back to text.")
        }
    }
}

@Composable
private fun AlgorithmBullet(text: String) {
    val c = AeroTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "•",
            color = c.accent,
            fontFamily = AeroMono,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )
        Text(
            text = text,
            color = c.muted,
            fontFamily = AeroSans,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
        )
    }
}
