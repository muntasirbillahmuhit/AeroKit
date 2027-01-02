package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Attribution
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.state.AeroViewModel
import com.example.ui.components.AeroButton
import com.example.ui.components.AeroButtonVariant
import com.example.ui.components.AeroCard
import com.example.ui.components.AeroSectionHeader
import com.example.ui.components.pressScale
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme

private enum class AboutInfoDialog(val title: String) {
    SECURE_DELETION("Secure Deletion Guide"),
    WHATS_NEW("What's New"),
    LICENSES("Open-source Licenses"),
    CREDITS("Third-party Credits"),
    VERSION("Version Information"),
}

private data class AboutFeatureCardData(
    val icon: ImageVector,
    val title: String,
    val description: String,
)

private data class AboutMoreRowData(
    val icon: ImageVector,
    val title: String,
    val testTag: String,
    val dialog: AboutInfoDialog,
)

private val OPEN_SOURCE_LICENSES = listOf(
    "AndroidX Core, Lifecycle & Activity" to "Apache 2.0",
    "Jetpack Compose & Material 3" to "Apache 2.0",
    "AndroidX CameraX" to "Apache 2.0",
    "AndroidX WebKit" to "Apache 2.0",
    "Kotlinx Serialization JSON" to "Apache 2.0",
    "ZXing Core (QR & Barcode)" to "Apache 2.0",
)

@Composable
internal fun AboutAeroKitContent(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    var activeDialog by remember { mutableStateOf<AboutInfoDialog?>(null) }

    val infoCards = remember {
        listOf(
            AboutFeatureCardData(
                icon = Icons.Outlined.Lock,
                title = "Privacy & Security",
                description = "Notes, tasks, favorites, usage history, recent searches, and preferences stay on your device in private app storage with no accounts or built-in tracking.",
            ),
            AboutFeatureCardData(
                icon = Icons.Outlined.Public,
                title = "API & Connectivity",
                description = "Public APIs for currency exchange rates, weather forecasts, DNS-over-HTTPS, IP lookup, translation, and network speed probes are contacted only when you run those tools.",
            ),
            AboutFeatureCardData(
                icon = Icons.Outlined.Memory,
                title = "Hardware Integration",
                description = "Motion and environment sensors, camera QR scanning, flashlight LED, microphone dB metering, audio recording, haptics, and battery telemetry use native Android APIs.",
            ),
        )
    }

    val moreRows = remember {
        listOf(
            AboutMoreRowData(
                icon = Icons.Outlined.Security,
                title = "Secure Deletion Guide",
                testTag = "about_secure_deletion_row",
                dialog = AboutInfoDialog.SECURE_DELETION,
            ),
            AboutMoreRowData(
                icon = Icons.Outlined.NewReleases,
                title = "What's New",
                testTag = "about_whats_new_row",
                dialog = AboutInfoDialog.WHATS_NEW,
            ),
            AboutMoreRowData(
                icon = Icons.Outlined.Description,
                title = "Open-source Licenses",
                testTag = "about_licenses_row",
                dialog = AboutInfoDialog.LICENSES,
            ),
            AboutMoreRowData(
                icon = Icons.Outlined.Attribution,
                title = "Third-party Credits",
                testTag = "about_credits_row",
                dialog = AboutInfoDialog.CREDITS,
            ),
            AboutMoreRowData(
                icon = Icons.Outlined.Info,
                title = "Version Information",
                testTag = "about_version_row",
                dialog = AboutInfoDialog.VERSION,
            ),
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 680.dp),
    ) {
        // 1. App Identity + 2. About the App
        AeroCard(contentPadding = PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.aerokit_logo),
                    contentDescription = "AeroKit logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, c.divider, RoundedCornerShape(16.dp)),
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "AeroKit",
                            color = c.ink,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            lineHeight = 30.sp,
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(c.accent),
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Android Edition",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AboutMetaBadge(text = "v${BuildConfig.VERSION_NAME}", accent = true)
                        AboutMetaBadge(text = "${ToolRegistry.TOOLS.size} Utilities", accent = false)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = c.divider)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "AeroKit is a local-first Android utility toolbox designed for everyday speed and clarity. It brings together calculators, converters, text tools, image and PDF utilities, network diagnostics, timers, hardware sensors, developer helpers, and system tools in one clean workspace.",
                color = c.muted,
                fontFamily = AeroSans,
                fontSize = 13.5.sp,
                lineHeight = 21.sp,
            )
        }

        // 3. App Information (three separate cards)
        Spacer(Modifier.height(2.dp))
        AeroSectionHeader("App Information")
        infoCards.forEach { card ->
            AeroCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(c.accent.copy(alpha = 0.12f)),
                    ) {
                        Icon(
                            imageVector = card.icon,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = card.title,
                            color = c.ink,
                            fontFamily = AeroSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = card.description,
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                        )
                    }
                }
            }
        }

        // 4. Developer Information
        Spacer(Modifier.height(2.dp))
        AeroSectionHeader("Developer Information")
        AeroCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(c.accent.copy(alpha = 0.12f)),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = DeveloperInfo.NAME,
                        color = c.ink,
                        fontFamily = AeroSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = DeveloperInfo.ROLE,
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 11.sp,
                        letterSpacing = 0.3.sp,
                    )
                }
            }
        }

        // Separate GitHub Profile row (strictly icon + "GitHub Profile" + external-link icon only)
        val githubShape = RoundedCornerShape(16.dp)
        val githubInteraction = remember { MutableInteractionSource() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .pressScale(githubInteraction, pressedScale = 0.985f)
                .clip(githubShape)
                .background(c.surface)
                .border(1.dp, c.divider, githubShape)
                .clickable(
                    interactionSource = githubInteraction,
                    indication = ripple(),
                    onClickLabel = "Open GitHub Profile",
                    onClick = {
                        runCatching {
                            ctx.startActivity(DeveloperInfo.createGitHubIntent())
                        }.onFailure {
                            vm.showToast("No browser or GitHub app available to open link", ToastTone.ERROR)
                        }
                    },
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("developer_github_row"),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_github),
                contentDescription = null,
                tint = c.ink,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = "GitHub Profile",
                color = c.ink,
                fontFamily = AeroSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = "Open in external app",
                tint = c.muted,
                modifier = Modifier.size(18.dp),
            )
        }

        // 5. More Information
        Spacer(Modifier.height(2.dp))
        AeroSectionHeader("More Information")
        AeroCard(contentPadding = PaddingValues(0.dp)) {
            moreRows.forEachIndexed { idx, row ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable { activeDialog = row.dialog }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag(row.testTag),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.surface2)
                            .border(1.dp, c.divider, RoundedCornerShape(10.dp)),
                    ) {
                        Icon(
                            imageVector = row.icon,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = row.title,
                        color = c.ink,
                        fontFamily = AeroSans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = c.muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (idx < moreRows.lastIndex) HorizontalDivider(color = c.divider)
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    activeDialog?.let { dialog ->
        AboutDetailDialog(
            dialog = dialog,
            onDismiss = { activeDialog = null },
        )
    }
}

@Composable
private fun AboutMetaBadge(
    text: String,
    accent: Boolean,
) {
    val c = AeroTheme.colors
    val shape = RoundedCornerShape(8.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(shape)
            .background(if (accent) c.accent.copy(alpha = 0.12f) else c.surface2)
            .border(1.dp, if (accent) c.accent.copy(alpha = 0.25f) else c.divider, shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            color = if (accent) c.accent else c.ink,
            fontFamily = AeroMono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            letterSpacing = 0.3.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun AboutDetailDialog(
    dialog: AboutInfoDialog,
    onDismiss: () -> Unit,
) {
    val c = AeroTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        titleContentColor = c.ink,
        textContentColor = c.muted,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text(
                text = dialog.title,
                color = c.ink,
                fontFamily = AeroDot,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                when (dialog) {
                    AboutInfoDialog.SECURE_DELETION -> {
                        Text(
                            text = "Educational privacy guide. AeroKit does not perform fake 'file shredding' because user-space overwriting cannot guarantee erasure on flash storage.",
                            color = c.accent,
                            fontFamily = AeroSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                        )
                        val sections = listOf(
                            "Why Overwriting Fails on Flash Storage" to
                                "Modern phones use UFS or eMMC flash memory with wear-leveling and copy-on-write controllers. When an app overwrites a file, the controller often writes new data to a different physical block, leaving old bytes until TRIM or garbage collection runs.",
                            "Android File Deletion Reality" to
                                "Deleting a file through Android's Storage Access Framework or file managers removes its directory entry and frees space for future use, but user-space apps cannot directly address or physically wipe raw flash blocks.",
                            "What Actually Protects Deleted Data" to
                                "1) File-Based Encryption (FBE) keeps stored blocks unreadable without the device hardware keys. 2) Factory Reset performs cryptographic erasure by destroying those keys. 3) Always check cloud Trash and backups separately.",
                            "Recommended Safe Deletion Steps" to
                                "Delete sensitive files normally, empty Trash / Recently Deleted in your gallery or cloud apps, and avoid storing secrets unencrypted. Before selling or recycling a device, perform a full Factory Reset.",
                        )
                        sections.forEachIndexed { idx, (heading, body) ->
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = heading,
                                    color = c.ink,
                                    fontFamily = AeroSans,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                )
                                Text(
                                    text = body,
                                    color = c.muted,
                                    fontFamily = AeroSans,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                )
                            }
                            if (idx < sections.lastIndex) {
                                HorizontalDivider(color = c.divider)
                            }
                        }
                    }

                    AboutInfoDialog.WHATS_NEW -> {
                        val notes = listOf(
                            "Upgraded Text Encryption to PBKDF2-HMAC-SHA256 (600,000 iterations, random salt) with AES-GCM v2 and legacy AES-CBC decryption support.",
                            "Consolidated overlapping utilities into a streamlined 88-tool catalog with automatic redirects for merged tools.",
                            "Removed Clear Cache (including the Accessibility Service and Usage Access permission), Text Repeater, OCR Text Extractor (ML Kit), and moved the Secure Deletion Guide into About.",
                            "Redesigned About AeroKit screen with structured app info, developer details, and license views.",
                            "Modernized Home dashboard with recent searches, intelligent suggestions, and Explore Categories.",
                        )
                        notes.forEach { note ->
                            Row(verticalAlignment = Alignment.Top) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 7.dp)
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(c.accent),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = note,
                                    color = c.muted,
                                    fontFamily = AeroSans,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                )
                            }
                        }
                    }

                    AboutInfoDialog.LICENSES -> {
                        Text(
                            text = "AeroKit uses the following open-source libraries:",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 12.5.sp,
                        )
                        OPEN_SOURCE_LICENSES.forEachIndexed { idx, (library, license) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            ) {
                                Text(
                                    text = library,
                                    color = c.ink,
                                    fontFamily = AeroSans,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = license,
                                    color = c.accent,
                                    fontFamily = AeroMono,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.5.sp,
                                )
                            }
                            if (idx < OPEN_SOURCE_LICENSES.lastIndex) {
                                HorizontalDivider(color = c.divider)
                            }
                        }
                    }

                    AboutInfoDialog.CREDITS -> {
                        Text(
                            text = "Built with Kotlin, Jetpack Compose, Material 3, AndroidX, CameraX, WebKit, Kotlinx Serialization, and ZXing.",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        )
                        Text(
                            text = "On-demand features rely on public web services for live exchange rates, weather forecasts, DNS-over-HTTPS, IP details, translation, and connectivity checks.",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        )
                        Text(
                            text = "GitHub mark is a trademark of GitHub, Inc.",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }

                    AboutInfoDialog.VERSION -> {
                        val rows = listOf(
                            "Version" to BuildConfig.VERSION_NAME,
                            "Edition" to "Android Edition",
                            "Build Code" to "${BuildConfig.VERSION_CODE}",
                            "Package" to BuildConfig.APPLICATION_ID,
                            "Min SDK" to "API 24",
                            "Target SDK" to "API 36",
                            "Utilities" to "${ToolRegistry.TOOLS.size} across ${ToolRegistry.CATEGORIES.size} categories",
                        )
                        rows.forEachIndexed { idx, (label, value) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            ) {
                                Text(
                                    text = label,
                                    color = c.muted,
                                    fontFamily = AeroSans,
                                    fontSize = 12.5.sp,
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = value,
                                    color = c.ink,
                                    fontFamily = AeroMono,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (idx < rows.lastIndex) {
                                HorizontalDivider(color = c.divider)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            AeroButton(
                text = "Close",
                onClick = onDismiss,
                variant = AeroButtonVariant.SECONDARY,
                compact = true,
            )
        },
    )
}
