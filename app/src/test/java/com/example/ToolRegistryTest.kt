package com.example

import com.example.data.ToolRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolRegistryTest {

    @Test
    fun catalog_has88UniqueToolsAcross10Categories() {
        assertEquals(88, ToolRegistry.TOOLS.size)
        assertEquals(10, ToolRegistry.CATEGORIES.size)
        val uniqueIds = ToolRegistry.TOOLS.map { it.id }.toSet()
        assertEquals(ToolRegistry.TOOLS.size, uniqueIds.size)
        ToolRegistry.TOOLS.forEach { tool ->
            assertNotNull("Unknown category ${tool.categoryId} on ${tool.id}", ToolRegistry.categoryById(tool.categoryId))
        }
        assertNotNull(ToolRegistry.toolById("root_checker"))
        assertNotNull(ToolRegistry.toolById("location_detector"))
        assertNotNull(ToolRegistry.toolById("text_to_speech"))
        assertNotNull(ToolRegistry.toolById("text_encryption"))
        assertNotNull(ToolRegistry.toolById("color_picker"))
        assertNull(ToolRegistry.toolById("color_blender"))
        assertNull(ToolRegistry.toolById("pomodoro_timer"))
        assertNotNull(ToolRegistry.toolById("countdown_timer"))
        assertNotNull(ToolRegistry.toolById("voice_recorder"))
        assertNotNull(ToolRegistry.toolById("video_to_audio"))
        assertNotNull(ToolRegistry.toolById("timezone_converter"))
        assertNotNull(ToolRegistry.toolById("bmi_calculator"))
        assertNotNull(ToolRegistry.toolById("tone_generator"))
        assertNotNull(ToolRegistry.toolById("step_tracker"))
        assertNotNull(ToolRegistry.toolById("translator"))
        assertNotNull(ToolRegistry.toolById("apk_analyzer"))
        assertNotNull(ToolRegistry.toolById("file_hash"))
        assertNotNull(ToolRegistry.toolById("image_converter"))
        assertNotNull(ToolRegistry.toolById("document_scanner"))
        assertNotNull(ToolRegistry.toolById("app_manager"))
        assertNotNull(ToolRegistry.toolById("file_inspector"))
        assertNotNull(ToolRegistry.toolById("pdf_compressor"))
        assertNotNull(ToolRegistry.toolById("refresh_rate_monitor"))
        listOf(
            "camera_tester", "multi_touch_tester",
            "gps_satellite_monitor", "usb_otg_detector",
            "subnet_calculator", "http_header_inspector", "mac_address_lookup", "tls_checker",
            "metadata_cleaner", "totp_generator", "random_number_generator",
            "audio_tag_editor", "image_blur", "video_thumbnail_extractor",
            "unit_price_calculator", "date_difference_calculator",
            "text_diff_checker", "contrast_checker", "sensor_tester",
            "wifi_analyzer", "compass", "qr_generator", "qr_scanner",
        ).forEach { id ->
            assertNotNull("Missing registered tool: $id", ToolRegistry.toolById(id))
        }
    }

    @Test
    fun deletedAndMergedIds_resolveSafely() {
        listOf("clear_cache", "text_repeater", "secure_deletion_guide", "ocr_text_extractor").forEach { id ->
            assertNull("Deleted tool should not be in catalog: $id", ToolRegistry.toolById(id))
            assertNull("Deleted tool should resolve to null: $id", ToolRegistry.resolveToolTarget(id))
        }

        val expectedRedirects = mapOf(
            "text_integrity_checker" to ("text_diff_checker" to "integrity"),
            "qr_safety_checker" to ("qr_scanner" to null),
            "wifi_qr_generator" to ("qr_generator" to "wifi"),
            "exif_viewer" to ("metadata_cleaner" to "view"),
            "image_color_extractor" to ("color_picker" to "extract"),
            "compass_calibrator" to ("compass" to "calibrate"),
            "proximity_tester" to ("sensor_tester" to "proximity"),
            "connection_monitor" to ("wifi_analyzer" to "events"),
        )
        expectedRedirects.forEach { (oldId, targetPair) ->
            assertNull("Merged ID should not be in active catalog: $oldId", ToolRegistry.toolById(oldId))
            val resolved = ToolRegistry.resolveToolTarget(oldId)
            assertNotNull("Merged ID should redirect: $oldId", resolved)
            assertEquals(targetPair.first, resolved!!.first.id)
            assertEquals(targetPair.second, resolved.second)
        }
        assertNull(ToolRegistry.resolveToolTarget("unknown_tool_xyz"))
    }

    @Test
    fun toolCountForCategory_matchesToolsForCategory() {
        val sum = ToolRegistry.CATEGORIES.sumOf { cat ->
            val count = ToolRegistry.toolCountForCategory(cat.id)
            assertEquals(ToolRegistry.toolsForCategory(cat.id).size, count)
            count
        }
        assertEquals(ToolRegistry.TOOLS.size, sum)
    }

    @Test
    fun searchTools_ranksExactAndMultiTokenQueries() {
        val dns = ToolRegistry.searchTools("dns")
        assertTrue(dns.isNotEmpty())
        assertEquals("dns_lookup", dns.first().id)

        assertEquals("root_checker", ToolRegistry.searchTools("root checker").firstOrNull()?.id)
        assertEquals("location_detector", ToolRegistry.searchTools("location detector").firstOrNull()?.id)
        assertEquals("text_to_speech", ToolRegistry.searchTools("text to speech").firstOrNull()?.id)
        assertEquals("text_encryption", ToolRegistry.searchTools("text encryption").firstOrNull()?.id)
        assertEquals("color_picker", ToolRegistry.searchTools("color blender").firstOrNull()?.id)
        assertEquals("color_picker", ToolRegistry.searchTools("color extractor").firstOrNull()?.id)
        assertEquals("metadata_cleaner", ToolRegistry.searchTools("exif viewer").firstOrNull()?.id)
        assertEquals("qr_generator", ToolRegistry.searchTools("wifi qr").firstOrNull()?.id)
        assertEquals("qr_scanner", ToolRegistry.searchTools("qr safety").firstOrNull()?.id)
        assertEquals("text_diff_checker", ToolRegistry.searchTools("integrity").firstOrNull()?.id)
        assertEquals("compass", ToolRegistry.searchTools("calibrator").firstOrNull()?.id)
        assertEquals("sensor_tester", ToolRegistry.searchTools("proximity").firstOrNull()?.id)
        assertEquals("wifi_analyzer", ToolRegistry.searchTools("connection").firstOrNull()?.id)
        assertEquals("tone_generator", ToolRegistry.searchTools("tone generator").firstOrNull()?.id)
        assertEquals("step_tracker", ToolRegistry.searchTools("step tracker").firstOrNull()?.id)
        assertEquals("translator", ToolRegistry.searchTools("translator").firstOrNull()?.id)
        assertEquals("voice_recorder", ToolRegistry.searchTools("voice recorder").firstOrNull()?.id)
        assertEquals("video_to_audio", ToolRegistry.searchTools("video to audio").firstOrNull()?.id)
        assertEquals("timezone_converter", ToolRegistry.searchTools("time zone converter").firstOrNull()?.id)
        assertEquals("bmi_calculator", ToolRegistry.searchTools("bmi calculator").firstOrNull()?.id)
        assertEquals("apk_analyzer", ToolRegistry.searchTools("apk analyzer").firstOrNull()?.id)
        assertEquals("file_hash", ToolRegistry.searchTools("file hash").firstOrNull()?.id)
        assertEquals("image_converter", ToolRegistry.searchTools("image format converter").firstOrNull()?.id)
        assertEquals("document_scanner", ToolRegistry.searchTools("document scanner").firstOrNull()?.id)
        assertEquals("app_manager", ToolRegistry.searchTools("app manager").firstOrNull()?.id)
        assertEquals("file_inspector", ToolRegistry.searchTools("file inspector").firstOrNull()?.id)
        assertEquals("pdf_compressor", ToolRegistry.searchTools("pdf compressor").firstOrNull()?.id)
        assertEquals("refresh_rate_monitor", ToolRegistry.searchTools("refresh rate").firstOrNull()?.id)

        val multi = ToolRegistry.searchTools("pdf merge")
        assertTrue(multi.any { it.id == "merge_pdf" })

        val scoped = ToolRegistry.exploreTools("", ToolRegistry.CATEGORY_SENSORS)
        assertTrue(scoped.isNotEmpty())
        assertTrue(scoped.all { it.categoryId == ToolRegistry.CATEGORY_SENSORS })
    }
}
