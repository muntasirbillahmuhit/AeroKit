package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.automirrored.outlined.MergeType
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.ToolRegistry
import com.example.ui.theme.AeroTheme

fun categoryIcon(categoryId: String): ImageVector = when (categoryId) {
    ToolRegistry.CATEGORY_CALCULATOR -> Icons.Outlined.Calculate
    ToolRegistry.CATEGORY_CONVERTER -> Icons.Outlined.SwapHoriz
    ToolRegistry.CATEGORY_TEXT -> Icons.Outlined.TextFields
    ToolRegistry.CATEGORY_IMAGE -> Icons.Outlined.Image
    ToolRegistry.CATEGORY_PDF -> Icons.Outlined.PictureAsPdf
    ToolRegistry.CATEGORY_NETWORK -> Icons.Outlined.Wifi
    ToolRegistry.CATEGORY_PRODUCTIVITY -> Icons.Outlined.Schedule
    ToolRegistry.CATEGORY_SENSORS -> Icons.Outlined.Explore
    ToolRegistry.CATEGORY_DEVELOPER -> Icons.Outlined.Code
    ToolRegistry.CATEGORY_SYSTEM -> Icons.Outlined.Memory
    else -> Icons.Outlined.Build
}

fun toolIcon(toolId: String): ImageVector = when (toolId) {
    // Calculators
    "basic_calculator" -> Icons.Outlined.Calculate
    "scientific_calculator" -> Icons.Outlined.Functions
    "percentage_calculator" -> Icons.Outlined.Percent
    "age_calculator" -> Icons.Outlined.Cake
    "bmi_calculator" -> Icons.Outlined.MonitorWeight
    "unit_price_calculator" -> Icons.Outlined.ShoppingCart
    "date_difference_calculator" -> Icons.Outlined.DateRange
    // Converters
    "length_converter" -> Icons.Outlined.Straighten
    "weight_converter" -> Icons.Outlined.Scale
    "temperature_converter" -> Icons.Outlined.Thermostat
    "currency_converter" -> Icons.Outlined.CurrencyExchange
    // Text
    "word_counter" -> Icons.Outlined.FormatListNumbered
    "case_converter" -> Icons.Outlined.TextFields
    "text_cleaner" -> Icons.Outlined.CleaningServices
    "quick_notes" -> Icons.AutoMirrored.Outlined.StickyNote2
    "text_to_speech" -> Icons.AutoMirrored.Outlined.VolumeUp
    "text_repeater" -> Icons.Outlined.Repeat
    "text_encryption" -> Icons.Outlined.Lock
    "translator" -> Icons.Outlined.Translate
    "text_integrity_checker" -> Icons.Outlined.VerifiedUser
    "text_diff_checker" -> Icons.Outlined.Difference
    "ocr_text_extractor" -> Icons.Outlined.DocumentScanner
    // Image
    "image_compressor" -> Icons.Outlined.Compress
    "image_resizer" -> Icons.Outlined.AspectRatio
    "image_cropper" -> Icons.Outlined.Crop
    "color_picker" -> Icons.Outlined.Palette
    "image_converter" -> Icons.Outlined.Transform
    "metadata_cleaner" -> Icons.Outlined.CleaningServices
    "exif_viewer" -> Icons.Outlined.PhotoCamera
    "image_color_extractor" -> Icons.Outlined.ColorLens
    "image_blur" -> Icons.Outlined.BlurOn
    "contrast_checker" -> Icons.Outlined.Contrast
    // PDF
    "merge_pdf" -> Icons.AutoMirrored.Outlined.MergeType
    "split_pdf" -> Icons.Outlined.ContentCut
    "images_to_pdf" -> Icons.Outlined.PhotoLibrary
    "rotate_pdf" -> Icons.AutoMirrored.Outlined.RotateRight
    "document_scanner" -> Icons.Outlined.DocumentScanner
    "pdf_compressor" -> Icons.Outlined.Archive
    // Network
    "wifi_analyzer" -> Icons.Outlined.Wifi
    "speed_test" -> Icons.Outlined.Speed
    "ping_test" -> Icons.Outlined.NetworkPing
    "dns_lookup" -> Icons.Outlined.Dns
    "ip_info" -> Icons.Outlined.Public
    "network_report" -> Icons.Outlined.Description
    "subnet_calculator" -> Icons.Outlined.Lan
    "http_header_inspector" -> Icons.Outlined.Http
    "connection_monitor" -> Icons.Outlined.CellTower
    "mac_address_lookup" -> Icons.Outlined.Router
    "tls_checker" -> Icons.Outlined.Https
    // Productivity
    "clock" -> Icons.Outlined.Schedule
    "weather" -> Icons.Outlined.Cloud
    "stopwatch" -> Icons.Outlined.Timer
    "countdown_timer" -> Icons.Outlined.HourglassEmpty
    "calendar" -> Icons.Outlined.CalendarMonth
    "daily_tasks" -> Icons.Outlined.CheckBox
    "voice_recorder" -> Icons.Outlined.Mic
    "video_to_audio" -> Icons.Outlined.Audiotrack
    "timezone_converter" -> Icons.Outlined.Public
    "audio_tag_editor" -> Icons.Outlined.LibraryMusic
    "video_thumbnail_extractor" -> Icons.Outlined.VideoLibrary
    // Sensors
    "compass" -> Icons.Outlined.Explore
    "bubble_level" -> Icons.Outlined.Balance
    "sound_meter" -> Icons.Outlined.Mic
    "light_meter" -> Icons.Outlined.LightMode
    "magnetometer" -> Icons.Outlined.Sensors
    "altimeter" -> Icons.Outlined.Terrain
    "flashlight" -> Icons.Outlined.FlashlightOn
    "tone_generator" -> Icons.Outlined.GraphicEq
    "step_tracker" -> Icons.AutoMirrored.Outlined.DirectionsWalk
    "proximity_tester" -> Icons.Outlined.Radar
    "compass_calibrator" -> Icons.Outlined.ScreenRotation
    "gps_satellite_monitor" -> Icons.Outlined.SatelliteAlt
    // Developer
    "json_formatter" -> Icons.Outlined.DataObject
    "qr_generator" -> Icons.Outlined.QrCode2
    "qr_scanner" -> Icons.Outlined.QrCodeScanner
    "password_generator" -> Icons.Outlined.Key
    "uuid_generator" -> Icons.Outlined.Fingerprint
    "timestamp_converter" -> Icons.Outlined.AccessTime
    "base64_encoder" -> Icons.Outlined.Code
    "haptic_tester" -> Icons.Outlined.Vibration
    "file_hash" -> Icons.Outlined.Tag
    "qr_safety_checker" -> Icons.Outlined.GppMaybe
    "totp_generator" -> Icons.Outlined.Password
    "random_number_generator" -> Icons.Outlined.Casino
    "wifi_qr_generator" -> Icons.Outlined.WifiPassword
    // System
    "device_info" -> Icons.Outlined.Smartphone
    "battery_monitor" -> Icons.Outlined.BatteryChargingFull
    "storage_analyzer" -> Icons.Outlined.Storage
    "clear_cache" -> Icons.Outlined.DeleteSweep
    "sensor_tester" -> Icons.Outlined.Troubleshoot
    "root_checker" -> Icons.Outlined.Shield
    "location_detector" -> Icons.Outlined.MyLocation
    "apk_analyzer" -> Icons.Outlined.Android
    "app_manager" -> Icons.Outlined.Apps
    "file_inspector" -> Icons.Outlined.FindInPage
    "refresh_rate_monitor" -> Icons.Outlined.MonitorHeart
    "camera_tester" -> Icons.Outlined.CameraAlt
    "multi_touch_tester" -> Icons.Outlined.TouchApp
    "usb_otg_detector" -> Icons.Outlined.Usb
    "secure_deletion_guide" -> Icons.Outlined.DeleteForever
    else -> Icons.Outlined.Build
}

@Composable
fun AeroToolIconBox(
    toolId: String,
    selected: Boolean = false,
    boxSize: Dp = 36.dp,
) {
    val c = AeroTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(boxSize)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) c.accent.copy(alpha = 0.12f) else c.surface2)
            .border(
                width = 1.dp,
                color = if (selected) c.accent.copy(alpha = 0.45f) else c.divider,
                shape = RoundedCornerShape(10.dp),
            ),
    ) {
        Icon(
            imageVector = toolIcon(toolId),
            contentDescription = null,
            tint = if (selected) c.accent else c.ink,
            modifier = Modifier.size(18.dp),
        )
    }
}
