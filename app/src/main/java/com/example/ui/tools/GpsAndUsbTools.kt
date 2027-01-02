package com.example.ui.tools

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SatelliteAlt
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Usb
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
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class SatelliteEntry(
    val svid: Int,
    val constellation: String,
    val cn0DbHz: Float,
    val usedInFix: Boolean,
    val elevationDeg: Float,
    val azimuthDeg: Float,
)

@SuppressLint("MissingPermission")
@Composable
fun GpsSatelliteMonitorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("gps_satellite_monitor")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val c = AeroTheme.colors

    val locationManager = remember(context) { context.getSystemService(LocationManager::class.java) }
    var hasPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var monitoring by remember { mutableStateOf(false) }
    var satellites by remember { mutableStateOf<List<SatelliteEntry>>(emptyList()) }
    var lastLocation by remember { mutableStateOf<Location?>(null) }
    var isResumed by remember { mutableStateOf(true) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPerm = granted
        if (granted) monitoring = true
        else vm.showToast("Precise location permission is needed for GNSS status", ToastTone.ERROR)
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            isResumed = when (event) {
                Lifecycle.Event.ON_RESUME -> true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> false
                else -> isResumed
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    DisposableEffect(locationManager, hasPerm, monitoring, isResumed) {
        if (locationManager == null || !hasPerm || !monitoring || !isResumed) {
            return@DisposableEffect onDispose {}
        }
        val locListener = LocationListener { loc -> lastLocation = loc }
        val gnssCallback = object : GnssStatus.Callback() {
            override fun onSatelliteStatusChanged(status: GnssStatus) {
                val list = ArrayList<SatelliteEntry>(status.satelliteCount)
                for (i in 0 until status.satelliteCount) {
                    val cType = when (status.getConstellationType(i)) {
                        GnssStatus.CONSTELLATION_GPS -> "GPS"
                        GnssStatus.CONSTELLATION_GLONASS -> "GLONASS"
                        GnssStatus.CONSTELLATION_GALILEO -> "Galileo"
                        GnssStatus.CONSTELLATION_BEIDOU -> "BeiDou"
                        GnssStatus.CONSTELLATION_QZSS -> "QZSS"
                        GnssStatus.CONSTELLATION_SBAS -> "SBAS"
                        GnssStatus.CONSTELLATION_IRNSS -> "NavIC"
                        else -> "GNSS"
                    }
                    list.add(
                        SatelliteEntry(
                            svid = status.getSvid(i),
                            constellation = cType,
                            cn0DbHz = status.getCn0DbHz(i),
                            usedInFix = status.usedInFix(i),
                            elevationDeg = status.getElevationDegrees(i),
                            azimuthDeg = status.getAzimuthDegrees(i),
                        ),
                    )
                }
                satellites = list.sortedWith(compareByDescending<SatelliteEntry> { it.usedInFix }.thenByDescending { it.cn0DbHz })
            }
        }
        runCatching {
            locationManager.registerGnssStatusCallback(gnssCallback, Handler(Looper.getMainLooper()))
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1500L, 0f, locListener, Looper.getMainLooper())
            }
        }
        onDispose {
            runCatching { locationManager.unregisterGnssStatusCallback(gnssCallback) }
            runCatching { locationManager.removeUpdates(locListener) }
        }
    }

    val usedCount = satellites.count { it.usedInFix }
    val gpsEnabled = remember(locationManager, monitoring) {
        runCatching { locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true }.getOrDefault(false)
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
            text = "Foreground-only GNSS monitor. Location updates stop immediately when you tap Stop or leave this screen. No background location access is requested.",
            icon = Icons.Outlined.SatelliteAlt,
        )

        AeroCard {
            AeroButton(
                text = if (monitoring) "Stop GNSS Monitor" else "Start GNSS Monitor",
                icon = if (monitoring) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                variant = if (monitoring) AeroButtonVariant.SECONDARY else AeroButtonVariant.ACCENT,
                onClick = {
                    if (monitoring) monitoring = false
                    else if (hasPerm) monitoring = true
                    else permLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gnss_toggle_button"),
            )
            if (monitoring && !gpsEnabled) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Device GPS/Location provider appears disabled. Enable Location in system settings to receive satellite fixes.",
                    color = c.accent,
                    fontFamily = AeroSans,
                    fontSize = 12.sp,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ImageMetricTile("Visible", "${satellites.size}", modifier = Modifier.weight(1f))
            ImageMetricTile("In Fix", "$usedCount", valueColor = if (usedCount > 0) c.accent else c.ink, modifier = Modifier.weight(1f))
            ImageMetricTile(
                "Accuracy",
                lastLocation?.let { "±%.1f m".format(it.accuracy) } ?: "—",
                modifier = Modifier.weight(1f),
            )
        }

        val loc = lastLocation
        if (loc != null) {
            AeroCard {
                AeroSectionHeader(title = "Current Fix")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ImageMetricTile("Latitude", "%.5f".format(loc.latitude), modifier = Modifier.weight(1f))
                    ImageMetricTile("Longitude", "%.5f".format(loc.longitude), modifier = Modifier.weight(1f))
                }
            }
        }

        AeroCard {
            AeroSectionHeader(title = "Satellites", count = "${satellites.size}")
            Spacer(Modifier.height(8.dp))
            if (satellites.isEmpty()) {
                Text(
                    text = if (monitoring) "Listening for satellites… Move outdoors or near a window for a clear sky view." else "Tap Start GNSS Monitor to inspect live satellite constellations.",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 12.5.sp,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    satellites.take(24).forEach { sat ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.surface2)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "${sat.constellation} #${sat.svid}" + if (sat.usedInFix) " · FIX" else "",
                                    color = if (sat.usedInFix) c.accent else c.ink,
                                    fontFamily = AeroMono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                )
                                Text(
                                    text = "%.1f dB-Hz".format(sat.cn0DbHz),
                                    color = c.ink,
                                    fontFamily = AeroMono,
                                    fontSize = 11.5.sp,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { (sat.cn0DbHz / 50f).coerceIn(0f, 1f) },
                                color = if (sat.usedInFix) c.accent else c.muted,
                                trackColor = c.divider,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class UsbDeviceSummary(
    val deviceName: String,
    val manufacturer: String,
    val product: String,
    val vendorIdHex: String,
    val productIdHex: String,
    val interfaceCount: Int,
    val deviceClass: Int,
)

@Composable
fun UsbOtgDetectorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("usb_otg_detector")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = AeroTheme.colors

    val usbManager = remember(context) { context.getSystemService(UsbManager::class.java) }
    val hasUsbHostFeature = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
    }

    var devices by remember { mutableStateOf<List<UsbDeviceSummary>>(emptyList()) }
    var eventLog by remember { mutableStateOf<List<String>>(emptyList()) }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    fun refreshDevices() {
        devices = usbManager?.deviceList?.values?.map { it.toSummary() }?.sortedBy { it.deviceName }.orEmpty()
    }

    DisposableEffect(context, usbManager) {
        refreshDevices()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                val dev = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
                }
                val label = dev?.let { it.productName ?: it.deviceName } ?: "USB device"
                val stamp = timeFmt.format(Date())
                val status = if (action == UsbManager.ACTION_USB_DEVICE_ATTACHED) "ATTACHED" else "DETACHED"
                eventLog = (listOf("$stamp · $status: $label") + eventLog).take(20)
                refreshDevices()
            }
        }
        val filter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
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
            text = "Read-only USB host inspection. AeroKit never requests USB device access permission or reads contents of connected drives.",
            icon = Icons.Outlined.Usb,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            ImageMetricTile("USB Host", if (hasUsbHostFeature) "Supported" else "No Feature", modifier = Modifier.weight(1f))
            ImageMetricTile("Connected", "${devices.size}", modifier = Modifier.weight(1f))
        }

        AeroButton(
            text = "Refresh Devices",
            icon = Icons.Outlined.Refresh,
            variant = AeroButtonVariant.SECONDARY,
            onClick = { refreshDevices() },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("usb_refresh_button"),
        )

        if (devices.isEmpty()) {
            AeroEmptyState(
                icon = Icons.Outlined.Usb,
                title = "No USB devices connected",
                message = "Plug in a USB OTG peripheral (flash drive, keyboard, hub) to inspect its IDs and interfaces.",
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                devices.forEach { dev ->
                    AeroCard {
                        Text(
                            text = dev.product.ifBlank { dev.deviceName },
                            color = c.ink,
                            fontFamily = AeroSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                        )
                        if (dev.manufacturer.isNotBlank()) {
                            Text(text = dev.manufacturer, color = c.muted, fontFamily = AeroSans, fontSize = 12.5.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ImageMetricTile("Vendor ID", dev.vendorIdHex, modifier = Modifier.weight(1f))
                            ImageMetricTile("Product ID", dev.productIdHex, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ImageMetricTile("Interfaces", "${dev.interfaceCount}", modifier = Modifier.weight(1f))
                            ImageMetricTile("Class Code", "0x%02X".format(dev.deviceClass), modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (eventLog.isNotEmpty()) {
            AeroCard {
                AeroSectionHeader(title = "Connection Events", count = "${eventLog.size}")
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    eventLog.forEach { line ->
                        Text(
                            text = line,
                            color = c.ink,
                            fontFamily = AeroMono,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}

private fun UsbDevice.toSummary(): UsbDeviceSummary = UsbDeviceSummary(
    deviceName = deviceName,
    manufacturer = runCatching { manufacturerName.orEmpty() }.getOrDefault(""),
    product = runCatching { productName.orEmpty() }.getOrDefault(""),
    vendorIdHex = "0x%04X".format(vendorId),
    productIdHex = "0x%04X".format(productId),
    interfaceCount = interfaceCount,
    deviceClass = deviceClass,
)
