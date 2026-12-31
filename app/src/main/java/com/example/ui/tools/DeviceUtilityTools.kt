package com.example.ui.tools

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.net.toUri
import android.os.CancellationSignal
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

@Composable
fun RootCheckerTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("root_checker")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var isScanning by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<RootCheckReport?>(null) }

    fun runScan() {
        if (isScanning) return
        isScanning = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { RootCheckerEngine.runChecks(ctx) }
            report = result
            isScanning = false
        }
    }

    StandardToolScreen(maxContentWidth = 600.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
            bottomSpacing = 0.dp,
        )

        val currentReport = report
        when {
            isScanning -> {
                AeroCard(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(c.surface2),
                        ) {
                            CircularProgressIndicator(
                                color = c.accent,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        Text(
                            text = "Checking Device…",
                            color = c.ink,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Running safe read-only checks for known root indicators.",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            currentReport == null -> {
                AeroCard(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 30.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(c.accent.copy(alpha = 0.12f)),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = "Root security check",
                                tint = c.accent,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = "Root Status Check",
                            color = c.ink,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Tap below to check if your device is rooted.",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 13.5.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp,
                        )
                        Spacer(Modifier.height(22.dp))
                        AeroButton(
                            text = "Check Root Status",
                            icon = Icons.Outlined.Shield,
                            variant = AeroButtonVariant.ACCENT,
                            enabled = !isScanning,
                            onClick = { runScan() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("root_check_button"),
                        )
                    }
                }

                RootInfoBanner(
                    text = "Some OEMs may restrict detection. Results may not be 100% accurate. This check does not request root access.",
                    icon = Icons.Outlined.Info,
                )
            }

            else -> {
                val statusColor = if (currentReport.isRooted) c.accent else c.ok
                val statusIcon = if (currentReport.isRooted) Icons.Outlined.GppMaybe else Icons.Outlined.VerifiedUser
                val statusTitle = if (currentReport.isRooted) "ROOT DETECTED" else "NOT ROOTED"
                val statusDesc = if (currentReport.isRooted) {
                    "Indicators of root access were detected on this device."
                } else {
                    "No root access detected on this device."
                }
                val summaryLine = buildString {
                    append("${currentReport.foundCount} found")
                    append(" · ${currentReport.notFoundCount} not found")
                    if (currentReport.inconclusiveCount > 0) {
                        append(" · ${currentReport.inconclusiveCount} inconclusive")
                    }
                }

                AeroCard(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 26.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(statusColor.copy(alpha = 0.14f)),
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = statusTitle,
                                tint = statusColor,
                                modifier = Modifier.size(38.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = statusTitle,
                            color = statusColor,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = statusDesc,
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 13.5.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp,
                        )
                        Spacer(Modifier.height(12.dp))
                        AeroMeterConditionBadge(
                            label = summaryLine,
                            dotColor = statusColor,
                        )
                    }
                }

                AeroCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                    AeroSectionHeader("Detection Methods", count = "${currentReport.checks.size}")
                    Spacer(Modifier.height(10.dp))
                    currentReport.checks.forEachIndexed { idx, item ->
                        RootCheckRow(item)
                        if (idx < currentReport.checks.lastIndex) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = c.divider,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }
                    }
                }

                AeroButton(
                    text = "Check Again",
                    icon = Icons.Outlined.Refresh,
                    variant = AeroButtonVariant.ACCENT,
                    enabled = !isScanning,
                    onClick = { runScan() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("root_check_again_button"),
                )

                RootInfoBanner(
                    text = "Root detection is heuristic and read-only. Passing checks does not guarantee a device is unmodified, and no data leaves this device.",
                    icon = Icons.Outlined.PrivacyTip,
                )
            }
        }
    }
}

@Composable
private fun RootCheckRow(item: RootCheckItem) {
    val c = AeroTheme.colors
    val (statusIcon, statusColor) = when (item.status) {
        RootCheckStatus.FOUND -> Icons.Outlined.WarningAmber to c.accent
        RootCheckStatus.NOT_FOUND -> Icons.Outlined.CheckCircle to c.ok
        RootCheckStatus.INCONCLUSIVE -> Icons.AutoMirrored.Outlined.HelpOutline to c.muted
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = statusIcon,
            contentDescription = item.status.label,
            tint = statusColor,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                color = c.ink,
                fontFamily = AeroSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.detail,
                color = c.muted,
                fontFamily = AeroSans,
                fontSize = 11.5.sp,
                lineHeight = 15.5.sp,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(statusColor.copy(alpha = 0.12f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Text(
                text = item.status.label.uppercase(),
                color = statusColor,
                fontFamily = AeroMono,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 0.5.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RootInfoBanner(
    text: String,
    icon: ImageVector,
) {
    val c = AeroTheme.colors
    AeroCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = c.muted,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp),
            )
            Text(
                text = text,
                color = c.muted,
                fontFamily = AeroSans,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private data class LocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val provider: String?,
    val altitudeMeters: Double?,
    val timestampMs: Long,
    val isApproximateOnly: Boolean,
)

private sealed interface LocationUiState {
    data object Idle : LocationUiState
    data class Loading(val statusText: String) : LocationUiState
    data class Success(val snapshot: LocationSnapshot) : LocationUiState
    data class Error(
        val title: String,
        val message: String,
        val actionLabel: String,
        val actionType: LocationErrorAction,
    ) : LocationUiState
}

private enum class LocationErrorAction {
    REQUEST_PERMISSION,
    OPEN_APP_SETTINGS,
    OPEN_LOCATION_SETTINGS,
    RETRY,
}

@Composable
fun LocationDetectorTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tool = remember { ToolRegistry.toolById("location_detector")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var uiState by remember { mutableStateOf<LocationUiState>(LocationUiState.Idle) }
    var activeSignal by remember { mutableStateOf<CancellationSignal?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            activeSignal?.cancel()
            activeSignal = null
        }
    }

    fun hasFinePermission(): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun hasCoarsePermission(): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", ctx.packageName, null),
        )
        runCatching { ctx.startActivity(intent) }
            .onFailure { vm.showToast("Unable to open app settings", ToastTone.ERROR) }
    }

    fun openLocationSettings() {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        runCatching { ctx.startActivity(intent) }
            .onFailure { vm.showToast("Unable to open location settings", ToastTone.ERROR) }
    }

    fun startDetection() {
        if (uiState is LocationUiState.Loading) return
        val fine = hasFinePermission()
        val coarse = hasCoarsePermission()
        if (!fine && !coarse) {
            uiState = LocationUiState.Error(
                title = "Location Permission Required",
                message = "Allow location access to detect your current coordinates.",
                actionLabel = "Grant Permission",
                actionType = LocationErrorAction.REQUEST_PERMISSION,
            )
            return
        }

        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            uiState = LocationUiState.Error(
                title = "Location Unavailable",
                message = "Location services are not available on this device.",
                actionLabel = "Try Again",
                actionType = LocationErrorAction.RETRY,
            )
            return
        }

        if (!LocationManagerCompat.isLocationEnabled(lm)) {
            uiState = LocationUiState.Error(
                title = "Location Services Disabled",
                message = "Turn on device Location (GPS) to detect your current position.",
                actionLabel = "Open Location Settings",
                actionType = LocationErrorAction.OPEN_LOCATION_SETTINGS,
            )
            return
        }

        val provider = pickBestEnabledProvider(lm, fine)
        if (provider == null) {
            uiState = LocationUiState.Error(
                title = "No Provider Available",
                message = "No enabled GPS or network location provider was found.",
                actionLabel = "Open Location Settings",
                actionType = LocationErrorAction.OPEN_LOCATION_SETTINGS,
            )
            return
        }

        val signal = CancellationSignal()
        activeSignal?.cancel()
        activeSignal = signal
        uiState = LocationUiState.Loading(
            if (fine && provider == LocationManager.GPS_PROVIDER) {
                "Waiting for GPS signal…"
            } else {
                "Fetching ${LocationFormatter.formatProvider(provider)} location…"
            },
        )

        scope.launch {
            val location = requestFreshLocation(ctx, lm, provider, fine, signal)
            activeSignal = null
            if (location != null) {
                uiState = LocationUiState.Success(
                    LocationSnapshot(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
                        provider = location.provider ?: provider,
                        altitudeMeters = if (location.hasAltitude()) location.altitude else null,
                        timestampMs = if (location.time > 0L) location.time else System.currentTimeMillis(),
                        isApproximateOnly = !fine,
                    ),
                )
            } else {
                uiState = LocationUiState.Error(
                    title = "Detection Timed Out",
                    message = "Unable to obtain a fresh location fix. Move near a window or try again.",
                    actionLabel = "Try Again",
                    actionType = LocationErrorAction.RETRY,
                )
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val fineGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            startDetection()
        } else {
            val activity = ctx as? Activity
            val canRationale = activity != null && (
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION) ||
                    ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            uiState = if (canRationale) {
                LocationUiState.Error(
                    title = "Permission Denied",
                    message = "Location permission is needed to detect your coordinates. Your location is never uploaded.",
                    actionLabel = "Grant Permission",
                    actionType = LocationErrorAction.REQUEST_PERMISSION,
                )
            } else {
                LocationUiState.Error(
                    title = "Permission Disabled",
                    message = "Enable location access in App Settings to use Location Detector.",
                    actionLabel = "Open App Settings",
                    actionType = LocationErrorAction.OPEN_APP_SETTINGS,
                )
            }
        }
    }

    fun requestPermissionsOrDetect() {
        if (hasFinePermission() || hasCoarsePermission()) {
            startDetection()
        } else {
            permLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    fun openInMaps(snapshot: LocationSnapshot) {
        val uri = LocationFormatter.buildGeoUri(snapshot.latitude, snapshot.longitude).toUri()
        val intent = Intent(Intent.ACTION_VIEW, uri)
        try {
            ctx.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            vm.showToast("No map app installed", ToastTone.ERROR)
        } catch (_: Exception) {
            vm.showToast("Unable to open maps app", ToastTone.ERROR)
        }
    }

    StandardToolScreen(maxContentWidth = 600.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
            bottomSpacing = 0.dp,
        )

        // Introduction Card
        AeroCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(c.accent.copy(alpha = 0.12f)),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Location Detector",
                        color = c.ink,
                        fontFamily = AeroDot,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                    Text(
                        text = "Get your current GPS coordinates.",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        when (val state = uiState) {
            LocationUiState.Idle -> {
                AeroCard(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 30.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(c.surface2),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MyLocation,
                                contentDescription = "No location data",
                                tint = c.muted,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "No Location Data",
                            color = c.ink,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tap 'Get Location' to detect your current position.",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 13.5.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp,
                        )
                    }
                }
                AeroButton(
                    text = "Get Location",
                    icon = Icons.Outlined.MyLocation,
                    variant = AeroButtonVariant.ACCENT,
                    onClick = { requestPermissionsOrDetect() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("get_location_button"),
                )
            }

            is LocationUiState.Loading -> {
                AeroCard(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 30.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(c.surface2),
                        ) {
                            CircularProgressIndicator(
                                color = c.accent,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Text(
                            text = "Detecting Location…",
                            color = c.ink,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                        )
                        Text(
                            text = state.statusText,
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                AeroButton(
                    text = "Cancel",
                    icon = Icons.Outlined.Close,
                    variant = AeroButtonVariant.SECONDARY,
                    onClick = {
                        activeSignal?.cancel()
                        activeSignal = null
                        uiState = LocationUiState.Idle
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            is LocationUiState.Error -> {
                AeroCard(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 26.dp)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(c.warn.copy(alpha = 0.14f)),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOff,
                                contentDescription = state.title,
                                tint = c.warn,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = state.title,
                            color = c.ink,
                            fontFamily = AeroDot,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = state.message,
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp,
                        )
                    }
                }
                AeroButton(
                    text = state.actionLabel,
                    icon = Icons.Outlined.Refresh,
                    variant = AeroButtonVariant.ACCENT,
                    onClick = {
                        when (state.actionType) {
                            LocationErrorAction.REQUEST_PERMISSION -> permLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                            LocationErrorAction.OPEN_APP_SETTINGS -> openAppSettings()
                            LocationErrorAction.OPEN_LOCATION_SETTINGS -> openLocationSettings()
                            LocationErrorAction.RETRY -> requestPermissionsOrDetect()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("location_error_action_button"),
                )
            }

            is LocationUiState.Success -> {
                val snap = state.snapshot
                if (snap.isApproximateOnly) {
                    RootInfoBanner(
                        text = "Approximate location only. Grant precise location permission for GPS-level accuracy.",
                        icon = Icons.Outlined.Info,
                    )
                }

                AeroCard(contentPadding = PaddingValues(18.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        LocationCoordBlock("LATITUDE", LocationFormatter.formatLatitude(snap.latitude), c.ink)
                        HorizontalDivider(thickness = 1.dp, color = c.divider)
                        LocationCoordBlock("LONGITUDE", LocationFormatter.formatLongitude(snap.longitude), c.ink)
                        HorizontalDivider(thickness = 1.dp, color = c.divider)
                        LocationDetailRow("Accuracy", LocationFormatter.formatAccuracy(snap.accuracyMeters))
                        LocationDetailRow("Provider", LocationFormatter.formatProvider(snap.provider))
                        LocationDetailRow("Altitude", LocationFormatter.formatAltitude(snap.altitudeMeters))
                        LocationDetailRow("Last Update", LocationFormatter.formatTimestamp(snap.timestampMs))
                    }
                }

                AeroButton(
                    text = "Refresh Location",
                    icon = Icons.Outlined.Refresh,
                    variant = AeroButtonVariant.ACCENT,
                    onClick = { requestPermissionsOrDetect() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("refresh_location_button"),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AeroButton(
                        text = "Copy",
                        icon = Icons.Outlined.ContentCopy,
                        variant = AeroButtonVariant.SECONDARY,
                        onClick = {
                            val text = LocationFormatter.buildShareText(
                                latitude = snap.latitude,
                                longitude = snap.longitude,
                                accuracyMeters = snap.accuracyMeters,
                                provider = snap.provider,
                                altitudeMeters = snap.altitudeMeters,
                                timestampMs = snap.timestampMs,
                            )
                            vm.copyText(text, "Location copied to clipboard")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("location_copy_button"),
                    )
                    AeroButton(
                        text = "Open Map",
                        icon = Icons.Outlined.Map,
                        variant = AeroButtonVariant.SECONDARY,
                        onClick = { openInMaps(snap) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("location_open_map_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun LocationCoordBlock(
    label: String,
    value: String,
    valueColor: Color,
) {
    val c = AeroTheme.colors
    Column {
        Text(
            text = label,
            color = c.muted,
            fontFamily = AeroMono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            color = valueColor,
            fontFamily = AeroDot,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
private fun LocationDetailRow(
    label: String,
    value: String,
) {
    val c = AeroTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            color = c.muted,
            fontFamily = AeroSans,
            fontSize = 13.sp,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            color = c.ink,
            fontFamily = AeroMono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

private fun pickBestEnabledProvider(lm: LocationManager, hasFine: Boolean): String? {
    val candidates = buildList {
        if (hasFine && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(LocationManager.FUSED_PROVIDER)
        }
        if (hasFine) add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
    }
    return candidates.firstOrNull { provider ->
        runCatching { lm.isProviderEnabled(provider) }.getOrDefault(false)
    }
}

@SuppressLint("MissingPermission")
private suspend fun requestFreshLocation(
    context: Context,
    lm: LocationManager,
    primaryProvider: String,
    hasFine: Boolean,
    signal: CancellationSignal,
): Location? = withTimeoutOrNull(15_000L) {
    val fallbackProviders = buildList {
        add(primaryProvider)
        if (hasFine && primaryProvider != LocationManager.NETWORK_PROVIDER &&
            runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
        ) {
            add(LocationManager.NETWORK_PROVIDER)
        }
    }

    for (provider in fallbackProviders) {
        val loc = getSingleLocationFromProvider(context, lm, provider, signal)
        if (loc != null) return@withTimeoutOrNull loc
        if (signal.isCanceled) return@withTimeoutOrNull null
    }
    null
}

@SuppressLint("MissingPermission")
private suspend fun getSingleLocationFromProvider(
    context: Context,
    lm: LocationManager,
    provider: String,
    signal: CancellationSignal,
): Location? = withTimeoutOrNull(10_000L) {
    suspendCancellableCoroutine { cont ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                LocationManagerCompat.getCurrentLocation(
                    lm,
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context),
                ) { location ->
                    if (cont.isActive) cont.resume(location)
                }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
            cont.invokeOnCancellation { signal.cancel() }
        } else {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runCatching { lm.removeUpdates(this) }
                    if (cont.isActive) cont.resume(location)
                }
                override fun onProviderDisabled(provider: String) {
                    runCatching { lm.removeUpdates(this) }
                    if (cont.isActive) cont.resume(null)
                }
            }
            runCatching {
                lm.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
            cont.invokeOnCancellation {
                runCatching { lm.removeUpdates(listener) }
            }
        }
    }
}
