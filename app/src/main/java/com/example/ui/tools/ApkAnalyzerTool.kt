package com.example.ui.tools

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AeroMimeTypes
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.formatBytes
import com.example.data.logic.ApkAnalyzerLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile

private data class ApkAnalysisResult(
    val fileName: String,
    val fileSizeBytes: Long,
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int?,
    val targetSdk: Int?,
    val abis: List<String>,
    val permissions: List<String>,
    val certFingerprintsSha256: List<String>,
    val certSubjectHint: String?,
    val iconBitmap: Bitmap?,
    val isCurrentlyInstalled: Boolean,
    val installedVersionName: String?,
    val zipEntryCount: Int,
)

@Composable
fun ApkAnalyzerTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("apk_analyzer")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<ApkAnalysisResult?>(null) }
    var showAllPermissions by remember { mutableStateOf(false) }

    fun analyzeUri(uri: Uri) {
        scope.launch {
            isLoading = true
            errorMessage = null
            showAllPermissions = false
            val outcome = withContext(Dispatchers.IO) {
                runCatching { parseApkFromUri(context, uri) }
            }
            outcome.onSuccess {
                result = it
                vm.haptic(12L)
            }.onFailure { err ->
                result = null
                errorMessage = err.message ?: "Unable to read this file as a valid Android APK."
                vm.showToast("Invalid or unreadable APK", ToastTone.ERROR)
            }
            isLoading = false
        }
    }

    val apkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) analyzeUri(uri)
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
            text = "Read-only inspection. AeroKit copies the selected APK into temporary cache to parse metadata and immediately deletes the copy. APKs are never installed or executed.",
            icon = Icons.Outlined.Security,
        )

        if (result == null) {
            ImageUploadArea(
                title = "Select an APK file to inspect",
                subtitle = "Analyze package metadata, permissions, ABIs & SHA-256 signature",
                isLoading = isLoading,
                loadingText = "Analyzing APK package…",
                icon = Icons.Outlined.Android,
                iconContentDescription = "Select APK file",
                testTag = "apk_picker_area",
                onClick = { apkPicker.launch(arrayOf(AeroMimeTypes.APK, AeroMimeTypes.ANY)) },
            )
        } else {
            val info = result!!
            SelectedFileBar(
                name = info.fileName,
                meta = "${info.packageName} · ${formatBytes(info.fileSizeBytes)}",
                icon = Icons.Outlined.Android,
                onReplace = { apkPicker.launch(arrayOf(AeroMimeTypes.APK, AeroMimeTypes.ANY)) },
                onRemove = {
                    result = null
                    errorMessage = null
                },
                replaceContentDescription = "Select another APK",
                removeContentDescription = "Clear APK analysis",
                replaceTag = "apk_replace_button",
                removeTag = "apk_clear_button",
            )
        }

        if (errorMessage != null) {
            AeroCard {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = "APK error",
                        tint = c.accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Could not inspect APK",
                            color = c.ink,
                            fontFamily = AeroSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        )
                        Text(
                            text = errorMessage!!,
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 12.5.sp,
                        )
                    }
                }
            }
        }

        if (result != null) {
            val info = result!!
            AeroCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.surface2)
                            .border(1.dp, c.divider, RoundedCornerShape(14.dp)),
                    ) {
                        val iconBmp = info.iconBitmap
                        if (iconBmp != null) {
                            Image(
                                bitmap = iconBmp.asImageBitmap(),
                                contentDescription = "${info.appName} icon",
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Android,
                                contentDescription = "Default APK icon",
                                tint = c.muted,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = info.appName,
                            color = c.ink,
                            fontFamily = AeroSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = info.packageName,
                            color = c.muted,
                            fontFamily = AeroMono,
                            fontSize = 11.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (info.isCurrentlyInstalled) {
                                "Installed on device (${info.installedVersionName ?: "unknown"})"
                            } else {
                                "Not installed on this device"
                            },
                            color = if (info.isCurrentlyInstalled) c.accent else c.muted,
                            fontFamily = AeroMono,
                            fontSize = 10.5.sp,
                        )
                    }
                }
            }

            AeroCard {
                AeroSectionHeader(title = "Package Metadata")
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ApkCopyRow("Package Name", info.packageName) { vm.copyText(it, "Package name copied") }
                    ApkCopyRow("Version Name", info.versionName) { vm.copyText(it, "Version name copied") }
                    ApkCopyRow("Version Code", info.versionCode.toString()) { vm.copyText(it, "Version code copied") }
                    ApkCopyRow(
                        "Min SDK",
                        info.minSdk?.let { "$it · ${ApkAnalyzerLogic.sdkLevelName(it)}" } ?: "Not reported",
                    ) { vm.copyText(it, "Min SDK copied") }
                    ApkCopyRow(
                        "Target SDK",
                        info.targetSdk?.let { "$it · ${ApkAnalyzerLogic.sdkLevelName(it)}" } ?: "Not reported",
                    ) { vm.copyText(it, "Target SDK copied") }
                    ApkCopyRow("File Size", "${formatBytes(info.fileSizeBytes)} (${info.fileSizeBytes} bytes)") {
                        vm.copyText(it, "File size copied")
                    }
                    ApkCopyRow("Archive Entries", "${info.zipEntryCount} entries") {
                        vm.copyText(it, "Entry count copied")
                    }
                    ApkCopyRow(
                        "Native ABIs",
                        if (info.abis.isEmpty()) "None / architecture-independent (pure DEX)" else info.abis.joinToString(", "),
                    ) { vm.copyText(it, "ABIs copied") }
                }
            }

            AeroCard {
                AeroSectionHeader(
                    title = "Signing Certificate",
                    count = if (info.certFingerprintsSha256.isEmpty()) null else "${info.certFingerprintsSha256.size}",
                )
                Spacer(Modifier.height(10.dp))
                if (info.certFingerprintsSha256.isEmpty()) {
                    Text(
                        text = "No signing certificate could be extracted. The APK may be unsigned or use an unsupported signature scheme.",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 12.5.sp,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!info.certSubjectHint.isNullOrBlank()) {
                            Text(
                                text = info.certSubjectHint,
                                color = c.muted,
                                fontFamily = AeroMono,
                                fontSize = 11.sp,
                            )
                        }
                        info.certFingerprintsSha256.forEachIndexed { idx, fp ->
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.surface2)
                                    .padding(12.dp),
                            ) {
                                Text(
                                    text = "SHA-256 #${idx + 1}",
                                    color = c.muted,
                                    fontFamily = AeroMono,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.7.sp,
                                )
                                Text(
                                    text = fp,
                                    color = c.ink,
                                    fontFamily = AeroMono,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                )
                                CopyButton(
                                    text = fp,
                                    label = "Copy SHA-256",
                                    onCopy = { vm.copyText(it, "SHA-256 fingerprint copied") },
                                    modifier = Modifier.testTag("apk_copy_cert_$idx"),
                                )
                            }
                        }
                    }
                }
            }

            AeroCard {
                AeroSectionHeader(
                    title = "Requested Permissions",
                    count = info.permissions.size.toString(),
                    trailing = if (info.permissions.isNotEmpty()) {
                        {
                            CopyButton(
                                text = info.permissions.joinToString("\n"),
                                label = "Copy All",
                                onCopy = { vm.copyText(it, "Permissions copied") },
                                modifier = Modifier.testTag("apk_copy_permissions_button"),
                            )
                        }
                    } else null,
                )
                Spacer(Modifier.height(10.dp))
                if (info.permissions.isEmpty()) {
                    Text(
                        text = "No permissions declared in AndroidManifest.xml.",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 12.5.sp,
                    )
                } else {
                    val visiblePerms = if (showAllPermissions || info.permissions.size <= 12) {
                        info.permissions
                    } else {
                        info.permissions.take(12)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        visiblePerms.forEach { perm ->
                            Text(
                                text = perm,
                                color = c.ink,
                                fontFamily = AeroMono,
                                fontSize = 11.5.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(c.surface2)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }
                    if (info.permissions.size > 12) {
                        Spacer(Modifier.height(10.dp))
                        AeroButton(
                            text = if (showAllPermissions) "Show fewer" else "Show all ${info.permissions.size} permissions",
                            variant = AeroButtonVariant.SECONDARY,
                            compact = true,
                            onClick = { showAllPermissions = !showAllPermissions },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("apk_toggle_permissions_button"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ApkCopyRow(
    label: String,
    value: String,
    onCopy: (String) -> Unit,
) {
    val c = AeroTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(c.surface2)
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label.uppercase(),
                color = c.muted,
                fontFamily = AeroMono,
                fontSize = 9.5.sp,
                letterSpacing = 0.6.sp,
            )
            Text(
                text = value,
                color = c.ink,
                fontFamily = AeroMono,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        IconButton(onClick = { onCopy(value) }) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = "Copy $label",
                tint = c.muted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Suppress("DEPRECATION")
private fun parseApkFromUri(context: Context, uri: Uri): ApkAnalysisResult {
    var displayName = "selected.apk"
    var reportedSize = -1L
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) displayName = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) reportedSize = cursor.getLong(sizeIdx)
                }
            }
    }

    val tempFile = File.createTempFile("aerokit_apk_", ".apk", context.cacheDir)
    try {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Unable to open the selected file stream.")
        stream.use { input ->
            tempFile.outputStream().use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        }
        val actualSize = if (tempFile.length() > 0L) tempFile.length() else reportedSize.coerceAtLeast(0L)
        if (actualSize < 22L) {
            throw IllegalArgumentException("The selected file is too small to be a valid APK archive.")
        }

        val abis: List<String>
        val zipCount: Int
        try {
            ZipFile(tempFile).use { zip ->
                var hasManifest = false
                val names = mutableListOf<String>()
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    names.add(entry.name)
                    if (entry.name == "AndroidManifest.xml") hasManifest = true
                }
                zipCount = names.size
                abis = ApkAnalyzerLogic.extractAbisFromZipEntries(names.asSequence())
                if (!hasManifest) {
                    throw IllegalArgumentException("Archive does not contain AndroidManifest.xml. This is not a valid APK.")
                }
            }
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException("Corrupted or unsupported APK/ZIP archive: ${e.localizedMessage ?: "parse error"}")
        }

        val pm = context.packageManager
        val flags = PackageManager.GET_PERMISSIONS or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES
            else PackageManager.GET_SIGNATURES

        val pkgInfo: PackageInfo = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(tempFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            pm.getPackageArchiveInfo(tempFile.absolutePath, flags)
        }) ?: throw IllegalArgumentException("Android PackageManager could not parse this APK manifest.")

        val appInfo = pkgInfo.applicationInfo
        val appName: String
        val iconBitmap: Bitmap?
        if (appInfo != null) {
            appInfo.sourceDir = tempFile.absolutePath
            appInfo.publicSourceDir = tempFile.absolutePath
            appName = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkgInfo.packageName)
            iconBitmap = runCatching {
                pm.getApplicationIcon(appInfo).toBitmap(width = 128, height = 128)
            }.getOrNull()
        } else {
            appName = pkgInfo.packageName
            iconBitmap = null
        }

        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            pkgInfo.versionCode.toLong()
        }
        val minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo?.minSdkVersion else null
        val targetSdk = appInfo?.targetSdkVersion
        val permissions = pkgInfo.requestedPermissions?.sorted().orEmpty()

        val sigBytesList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo
            val sigs = if (signingInfo == null) {
                emptyArray()
            } else if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners ?: emptyArray()
            } else {
                signingInfo.signingCertificateHistory ?: emptyArray()
            }
            sigs.map { it.toByteArray() }
        } else {
            pkgInfo.signatures?.map { it.toByteArray() }.orEmpty()
        }
        val fingerprints = sigBytesList.map { ApkAnalyzerLogic.formatSha256Fingerprint(it) }.distinct()
        val certSubjectHint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val scheme = when {
                pkgInfo.signingInfo?.hasMultipleSigners() == true -> "Multiple signers detected"
                fingerprints.isNotEmpty() -> "Verified signing certificate block"
                else -> null
            }
            scheme
        } else null

        val installedPkg = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkgInfo.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                pm.getPackageInfo(pkgInfo.packageName, 0)
            }
        }.getOrNull()

        return ApkAnalysisResult(
            fileName = displayName,
            fileSizeBytes = actualSize,
            appName = appName,
            packageName = pkgInfo.packageName,
            versionName = pkgInfo.versionName ?: "Not set",
            versionCode = versionCode,
            minSdk = minSdk,
            targetSdk = targetSdk,
            abis = abis,
            permissions = permissions,
            certFingerprintsSha256 = fingerprints,
            certSubjectHint = certSubjectHint,
            iconBitmap = iconBitmap,
            isCurrentlyInstalled = installedPkg != null,
            installedVersionName = installedPkg?.versionName,
            zipEntryCount = zipCount,
        )
    } finally {
        runCatching { tempFile.delete() }
    }
}
