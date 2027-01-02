package com.example.ui.tools

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AeroMimeTypes
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.formatBytes
import com.example.data.logic.FileHashLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FileHashTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("file_hash")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = AeroTheme.colors

    var fileName by remember { mutableStateOf<String?>(null) }
    var fileSize by remember { mutableLongStateOf(-1L) }
    var digests by remember { mutableStateOf<FileHashLogic.HashDigests?>(null) }
    var isHashing by remember { mutableStateOf(false) }
    var progressFraction by remember { mutableFloatStateOf(-1f) }
    var bytesRead by remember { mutableLongStateOf(0L) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    var compareAgainstFile by remember { mutableStateOf("") }
    var manualHashA by remember { mutableStateOf("") }
    var manualHashB by remember { mutableStateOf("") }

    fun hashUri(uri: Uri) {
        activeJob?.cancel()
        activeJob = scope.launch {
            isHashing = true
            errorMessage = null
            digests = null
            progressFraction = -1f
            bytesRead = 0L

            var resolvedName = "Selected file"
            var resolvedSize = -1L
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx >= 0 && !cursor.isNull(nameIdx)) resolvedName = cursor.getString(nameIdx)
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) resolvedSize = cursor.getLong(sizeIdx)
                        }
                    }
                }
            }
            fileName = resolvedName
            fileSize = resolvedSize

            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Unable to open the selected file for reading.")
                    stream.use { input ->
                        FileHashLogic.computeHashes(
                            input = input,
                            expectedTotalBytes = resolvedSize,
                            isCancelled = { !isActive },
                            onProgress = { read, fraction ->
                                bytesRead = read
                                progressFraction = fraction
                            },
                        )
                    }
                }
            }

            outcome.onSuccess {
                digests = it
                if (fileSize <= 0L) fileSize = it.bytesProcessed
                vm.haptic(12L)
            }.onFailure { err ->
                if (err !is InterruptedException) {
                    errorMessage = err.message ?: "Failed to read file bytes."
                    vm.showToast("Hash calculation failed", ToastTone.ERROR)
                }
            }
            isHashing = false
            activeJob = null
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) hashUri(uri)
    }

    DisposableEffect(Unit) {
        onDispose { activeJob?.cancel() }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        if (fileName == null) {
            ImageUploadArea(
                title = "Select any file to hash",
                subtitle = "Streams MD5, SHA-1 & SHA-256 locally in 64 KB chunks",
                isLoading = isHashing,
                loadingText = "Computing checksums…",
                icon = Icons.Outlined.Tag,
                iconContentDescription = "Select file for hashing",
                testTag = "hash_file_picker",
                onClick = { filePicker.launch(arrayOf(AeroMimeTypes.ANY)) },
            )
        } else {
            SelectedFileBar(
                name = fileName!!,
                meta = if (fileSize > 0L) formatBytes(fileSize) else "Size unknown",
                icon = Icons.Outlined.Tag,
                onReplace = { filePicker.launch(arrayOf(AeroMimeTypes.ANY)) },
                onRemove = {
                    activeJob?.cancel()
                    fileName = null
                    fileSize = -1L
                    digests = null
                    errorMessage = null
                    compareAgainstFile = ""
                },
                replaceContentDescription = "Choose another file",
                removeContentDescription = "Clear selected file",
                replaceTag = "hash_replace_button",
                removeTag = "hash_clear_button",
            )
        }

        if (isHashing) {
            AeroCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "STREAMING CHECKSUMS",
                        color = c.ink,
                        fontFamily = AeroMono,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp,
                    )
                    Text(
                        text = formatBytes(bytesRead),
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (progressFraction in 0f..1f) {
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        color = c.accent,
                        trackColor = c.surface2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                } else {
                    LinearProgressIndicator(
                        color = c.accent,
                        trackColor = c.surface2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                }
                Spacer(Modifier.height(10.dp))
                AeroButton(
                    text = "Cancel",
                    icon = Icons.Outlined.Close,
                    variant = AeroButtonVariant.SECONDARY,
                    compact = true,
                    onClick = { activeJob?.cancel() },
                    modifier = Modifier.testTag("hash_cancel_button"),
                )
            }
        }

        if (errorMessage != null) {
            AeroCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = "Error", tint = c.accent, modifier = Modifier.size(20.dp))
                    Text(
                        text = errorMessage!!,
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        val currentDigests = digests
        if (currentDigests != null) {
            AeroCard {
                AeroSectionHeader(
                    title = "Computed Checksums",
                    count = formatBytes(currentDigests.bytesProcessed),
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HashValueBlock("MD5", currentDigests.md5) { vm.copyText(it, "MD5 copied") }
                    HashValueBlock("SHA-1", currentDigests.sha1) { vm.copyText(it, "SHA-1 copied") }
                    HashValueBlock("SHA-256", currentDigests.sha256) { vm.copyText(it, "SHA-256 copied") }
                }
            }

            AeroCard {
                AeroSectionHeader(title = "Verify File Hash")
                Spacer(Modifier.height(8.dp))
                AeroTextField(
                    value = compareAgainstFile,
                    onValueChange = { compareAgainstFile = it },
                    placeholder = "Paste expected MD5, SHA-1, or SHA-256…",
                    mono = true,
                    minLines = 2,
                    singleLine = false,
                    modifier = Modifier.testTag("hash_verify_input"),
                )
                val check = FileHashLogic.compareHashAgainstDigests(compareAgainstFile, currentDigests)
                if (check.status != FileHashLogic.HashComparisonStatus.EMPTY) {
                    Spacer(Modifier.height(10.dp))
                    HashStatusBanner(
                        status = check.status,
                        detail = when (check.status) {
                            FileHashLogic.HashComparisonStatus.MATCH -> "Exact match with computed ${check.matchedAlgorithm} checksum."
                            FileHashLogic.HashComparisonStatus.MISMATCH -> "Does not match MD5, SHA-1, or SHA-256 of this file."
                            FileHashLogic.HashComparisonStatus.INVALID -> "Contains non-hexadecimal characters. Paste a valid hex digest."
                            FileHashLogic.HashComparisonStatus.EMPTY -> ""
                        },
                    )
                }
            }
        }

        AeroCard {
            AeroSectionHeader(title = "Compare Two Hashes")
            Spacer(Modifier.height(10.dp))
            AeroTextField(
                value = manualHashA,
                onValueChange = { manualHashA = it },
                label = "Hash A",
                placeholder = "Paste first checksum…",
                mono = true,
                modifier = Modifier.testTag("hash_compare_a"),
            )
            Spacer(Modifier.height(10.dp))
            AeroTextField(
                value = manualHashB,
                onValueChange = { manualHashB = it },
                label = "Hash B",
                placeholder = "Paste second checksum…",
                mono = true,
                modifier = Modifier.testTag("hash_compare_b"),
            )
            val pairStatus = FileHashLogic.compareTwoHashes(manualHashA, manualHashB)
            if (pairStatus != FileHashLogic.HashComparisonStatus.EMPTY) {
                Spacer(Modifier.height(10.dp))
                HashStatusBanner(
                    status = pairStatus,
                    detail = when (pairStatus) {
                        FileHashLogic.HashComparisonStatus.MATCH -> "Both hashes match (case-insensitive, spaces/colons ignored)."
                        FileHashLogic.HashComparisonStatus.MISMATCH -> "Hashes do not match."
                        FileHashLogic.HashComparisonStatus.INVALID -> "One or both values contain invalid hexadecimal characters."
                        FileHashLogic.HashComparisonStatus.EMPTY -> ""
                    },
                )
            }
        }
    }
}

@Composable
private fun HashValueBlock(
    algorithm: String,
    value: String,
    onCopy: (String) -> Unit,
) {
    val c = AeroTheme.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.surface2)
            .padding(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = algorithm,
                color = c.muted,
                fontFamily = AeroMono,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.5.sp,
                letterSpacing = 0.8.sp,
            )
            CopyButton(
                text = value,
                label = "Copy",
                onCopy = onCopy,
                modifier = Modifier.testTag("hash_copy_${algorithm.lowercase().replace("-", "")}"),
            )
        }
        Text(
            text = value,
            color = c.ink,
            fontFamily = AeroMono,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun HashStatusBanner(
    status: FileHashLogic.HashComparisonStatus,
    detail: String,
) {
    val c = AeroTheme.colors
    val isMatch = status == FileHashLogic.HashComparisonStatus.MATCH
    val tint = if (isMatch) c.ink else c.accent
    val title = when (status) {
        FileHashLogic.HashComparisonStatus.MATCH -> "MATCH"
        FileHashLogic.HashComparisonStatus.MISMATCH -> "MISMATCH"
        FileHashLogic.HashComparisonStatus.INVALID -> "INVALID HASH"
        FileHashLogic.HashComparisonStatus.EMPTY -> ""
    }
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isMatch) c.surface2 else c.accent.copy(alpha = 0.10f))
            .border(1.dp, if (isMatch) c.ink.copy(alpha = 0.35f) else c.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(12.dp)
            .testTag("hash_compare_result"),
    ) {
        Icon(
            imageVector = if (isMatch) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            contentDescription = title,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = tint,
                fontFamily = AeroMono,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp,
            )
            Text(
                text = detail,
                color = c.muted,
                fontFamily = AeroSans,
                fontSize = 12.5.sp,
            )
        }
    }
}
