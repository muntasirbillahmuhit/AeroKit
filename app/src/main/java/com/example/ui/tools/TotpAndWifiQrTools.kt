package com.example.ui.tools

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AeroMimeTypes
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.logic.BarcodeSymbology
import com.example.data.logic.DeveloperLogic
import com.example.data.logic.TotpLogic
import com.example.data.logic.TotpLogic.HashAlgorithm
import com.example.data.logic.TotpLogic.TotpConfig
import com.example.data.logic.WifiQrLogic
import com.example.data.logic.WifiQrLogic.SecurityType
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import com.google.zxing.BarcodeFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
private data class StoredTotpAccount(
    val id: String,
    val label: String,
    val issuer: String,
    val secretBase32: String,
    val algorithm: String = "SHA1",
    val digits: Int = 6,
    val periodSeconds: Int = 30,
) {
    fun toConfig(): TotpConfig = TotpConfig(
        label = label,
        issuer = issuer,
        secretBase32 = secretBase32,
        algorithm = when (algorithm) {
            "SHA256" -> HashAlgorithm.SHA256
            "SHA512" -> HashAlgorithm.SHA512
            else -> HashAlgorithm.SHA1
        },
        digits = digits,
        periodSeconds = periodSeconds,
    )
}

private const val TOTP_PREFS = "aerokit_totp_vault"
private const val TOTP_KEY = "accounts_json"

private fun loadTotpAccounts(context: Context): List<StoredTotpAccount> = runCatching {
    val raw = context.getSharedPreferences(TOTP_PREFS, Context.MODE_PRIVATE).getString(TOTP_KEY, null) ?: return emptyList()
    Json.decodeFromString(ListSerializer(StoredTotpAccount.serializer()), raw)
}.getOrDefault(emptyList())

private fun saveTotpAccounts(context: Context, list: List<StoredTotpAccount>) {
    val encoded = Json.encodeToString(ListSerializer(StoredTotpAccount.serializer()), list)
    context.getSharedPreferences(TOTP_PREFS, Context.MODE_PRIVATE).edit().putString(TOTP_KEY, encoded).apply()
}

@Composable
fun TotpGeneratorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("totp_generator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = AeroTheme.colors

    var accounts by remember { mutableStateOf(loadTotpAccounts(context)) }
    var epochSeconds by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }

    var inputMode by remember { mutableIntStateOf(0) } // 0=Manual, 1=URI
    var issuer by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var uriInput by remember { mutableStateOf("") }
    var algo by remember { mutableStateOf(HashAlgorithm.SHA1) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<StoredTotpAccount?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            epochSeconds = System.currentTimeMillis() / 1000L
            delay(1000L)
        }
    }

    fun addAccount() {
        errorMsg = null
        val config = if (inputMode == 1) {
            TotpLogic.parseOtpAuthUri(uriInput).getOrElse {
                errorMsg = it.message
                return
            }
        } else {
            val check = TotpLogic.decodeBase32(secret)
            if (check.isFailure) {
                errorMsg = check.exceptionOrNull()?.message
                return
            }
            TotpConfig(
                label = label.trim().ifBlank { "Account" },
                issuer = issuer.trim().ifBlank { "Local" },
                secretBase32 = secret.trim().uppercase(),
                algorithm = algo,
            )
        }
        val stored = StoredTotpAccount(
            id = "totp_${System.nanoTime()}",
            label = config.label,
            issuer = config.issuer,
            secretBase32 = config.secretBase32,
            algorithm = config.algorithm.name,
            digits = config.digits,
            periodSeconds = config.periodSeconds,
        )
        val next = accounts + stored
        accounts = next
        saveTotpAccounts(context, next)
        issuer = ""
        label = ""
        secret = ""
        uriInput = ""
        vm.haptic(12L)
        vm.showToast("Account saved locally", ToastTone.OK)
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        ToolInfoBanner(
            text = "All TOTP codes are computed strictly on-device. Secret keys are never logged or transmitted.",
            icon = Icons.Outlined.Password,
        )

        if (accounts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                accounts.forEach { acc ->
                    val cfg = remember(acc) { acc.toConfig() }
                    val codeRes = TotpLogic.generateCode(cfg, epochSeconds).getOrNull()
                    AeroCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(acc.issuer, color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                                Text("${acc.label} · ${cfg.algorithm.label}", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp)
                            }
                            IconButton(onClick = { pendingDelete = acc }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete ${acc.label}", tint = c.muted)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        if (codeRes != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = codeRes.code.chunked(3).joinToString(" "),
                                    color = c.accent,
                                    fontFamily = AeroDot,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 28.sp,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                )
                                CopyButton(text = codeRes.code, label = "Copy", onCopy = { vm.copyText(it, "Code copied") })
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { codeRes.remainingSeconds.toFloat() / codeRes.periodSeconds.toFloat() },
                                color = if (codeRes.remainingSeconds <= 5) c.accent else c.ink,
                                trackColor = c.surface2,
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            )
                            Spacer(Modifier.height(3.dp))
                            Text("Refreshes in ${codeRes.remainingSeconds}s", color = c.muted, fontFamily = AeroMono, fontSize = 10.sp)
                        }
                    }
                }
            }
        }

        AeroCard {
            AeroSectionHeader(title = "Add TOTP Account")
            Spacer(Modifier.height(10.dp))
            SegmentedOptionBar(
                options = listOf("Manual Key", "otpauth:// URI"),
                selectedIndex = inputMode,
                onSelect = { inputMode = it; errorMsg = null },
            )
            Spacer(Modifier.height(10.dp))
            if (inputMode == 0) {
                AeroTextField(issuer, { issuer = it }, label = "Issuer", placeholder = "GitHub")
                Spacer(Modifier.height(8.dp))
                AeroTextField(label, { label = it }, label = "Account", placeholder = "user@example.com")
                Spacer(Modifier.height(8.dp))
                AeroTextField(secret, { secret = it }, label = "Base32 Secret", placeholder = "JBSWY3DPEHPK3PXP", mono = true)
                Spacer(Modifier.height(8.dp))
                val algos = HashAlgorithm.entries
                SegmentedOptionBar(
                    options = algos.map { it.label },
                    selectedIndex = algos.indexOf(algo),
                    onSelect = { algo = algos[it] },
                )
            } else {
                AeroTextField(
                    uriInput,
                    { uriInput = it },
                    label = "Authenticator URI",
                    placeholder = "otpauth://totp/Issuer:user?secret=...",
                    mono = true,
                    singleLine = false,
                    minLines = 3,
                )
            }
            if (errorMsg != null) {
                Spacer(Modifier.height(8.dp))
                Text(errorMsg!!, color = c.accent, fontFamily = AeroSans, fontSize = 12.sp)
            }
            Spacer(Modifier.height(10.dp))
            AeroButton(
                text = "Save Account",
                icon = Icons.Outlined.Add,
                variant = AeroButtonVariant.ACCENT,
                onClick = { addAccount() },
                modifier = Modifier.fillMaxWidth().testTag("totp_add_button"),
            )
        }
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = c.surface,
            title = { Text("Delete TOTP Account?", color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    "Removing '${toDelete.issuer} (${toDelete.label})' permanently deletes its secret key from AeroKit. Make sure you have another 2FA backup before deleting.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val next = accounts.filterNot { it.id == toDelete.id }
                        accounts = next
                        saveTotpAccounts(context, next)
                        pendingDelete = null
                    },
                ) {
                    Text("Delete", color = c.accent, fontFamily = AeroMono)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = c.ink, fontFamily = AeroMono)
                }
            },
        )
    }
}

@Composable
fun WifiQrGeneratorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("wifi_qr_generator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var ssid by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var security by remember { mutableStateOf(SecurityType.WPA) }
    var hidden by remember { mutableStateOf(false) }

    val payloadRes = remember(ssid, password, security, hidden) {
        if (ssid.isBlank()) null else WifiQrLogic.buildPayload(ssid, password, security, hidden)
    }
    val qrBitmap by remember(payloadRes) {
        mutableStateOf(
            payloadRes?.getOrNull()?.let { payload ->
                DeveloperLogic.renderBarcodeBitmap(
                    BarcodeSymbology("qrcode", "QR Code", BarcodeFormat.QR_CODE, "", "", true),
                    payload,
                ).getOrNull()
            },
        )
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(AeroMimeTypes.PNG)) { uri ->
        val bmp = qrBitmap ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: error("Cannot open destination")
                }.isSuccess
            }
            if (ok) vm.showToast("Saved Wi-Fi QR PNG", ToastTone.OK)
            else vm.showToast("Failed to save PNG", ToastTone.ERROR)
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

        ToolInfoBanner(
            text = "Wi-Fi credentials stay strictly local on your device and are never logged or transmitted.",
            icon = Icons.Outlined.WifiPassword,
        )

        AeroCard {
            AeroTextField(ssid, { ssid = it }, label = "Network Name (SSID)", placeholder = "MyHomeWiFi", modifier = Modifier.testTag("wifi_qr_ssid"))
            Spacer(Modifier.height(10.dp))
            val types = SecurityType.entries
            SegmentedOptionBar(
                options = listOf("WPA/WPA2/3", "WEP", "Open"),
                selectedIndex = types.indexOf(security),
                onSelect = { security = types[it] },
            )
            if (security != SecurityType.NONE) {
                Spacer(Modifier.height(10.dp))
                AeroTextField(password, { password = it }, label = "Password", placeholder = "Network password…", mono = true)
            }
            Spacer(Modifier.height(6.dp))
            ToggleSwitchRow("Hidden Network", hidden, { hidden = it })
        }

        payloadRes?.onFailure { err ->
            AeroCard { Text(err.message ?: "Invalid Wi-Fi configuration", color = c.accent, fontFamily = AeroSans, fontSize = 13.sp) }
        }

        val bmp = qrBitmap
        if (bmp != null) {
            AeroCard {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .border(1.dp, c.divider, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Wi-Fi QR code",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(220.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    AeroButton(
                        text = "Export PNG",
                        icon = Icons.Outlined.Download,
                        variant = AeroButtonVariant.ACCENT,
                        onClick = { saveLauncher.launch("aerokit_wifi_qr.png") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
