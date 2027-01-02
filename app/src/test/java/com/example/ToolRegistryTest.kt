package com.example

import com.example.data.ToolRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolRegistryTest {

    @Test
    fun catalog_has100UniqueToolsAcross10Categories() {
        assertEquals(100, ToolRegistry.TOOLS.size)
        assertEquals(10, ToolRegistry.CATEGORIES.size)
        val uniqueIds = ToolRegistry.TOOLS.map { it.id }.toSet()
        assertEquals(ToolRegistry.TOOLS.size, uniqueIds.size)
        ToolRegistry.TOOLS.forEach { tool ->
            assertNotNull("Unknown category ${tool.categoryId} on ${tool.id}", ToolRegistry.categoryById(tool.categoryId))
        }
        assertNotNull(ToolRegistry.toolById("root_checker"))
        assertNotNull(ToolRegistry.toolById("location_detector"))
        assertNotNull(ToolRegistry.toolById("text_to_speech"))
        assertNotNull(ToolRegistry.toolById("text_repeater"))
        assertNotNull(ToolRegistry.toolById("text_encryption"))
        assertNotNull(ToolRegistry.toolById("color_picker"))
        assertEquals(null, ToolRegistry.toolById("color_blender"))
        assertEquals(null, ToolRegistry.toolById("pomodoro_timer"))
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
            "camera_tester", "multi_touch_tester", "proximity_tester", "compass_calibrator",
            "gps_satellite_monitor", "usb_otg_detector",
            "subnet_calculator", "http_header_inspector", "connection_monitor", "mac_address_lookup", "tls_checker",
            "qr_safety_checker", "metadata_cleaner", "secure_deletion_guide", "totp_generator",
            "random_number_generator", "text_integrity_checker",
            "audio_tag_editor", "image_color_extractor", "image_blur", "video_thumbnail_extractor",
            "exif_viewer", "ocr_text_extractor",
            "unit_price_calculator", "date_difference_calculator", "wifi_qr_generator",
            "text_diff_checker", "contrast_checker",
        ).forEach { id ->
            assertNotNull("Missing registered tool: $id", ToolRegistry.toolById(id))
        }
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

        val root = ToolRegistry.searchTools("root checker")
        assertEquals("root_checker", root.firstOrNull()?.id)

        val loc = ToolRegistry.searchTools("location detector")
        assertEquals("location_detector", loc.firstOrNull()?.id)

        val tts = ToolRegistry.searchTools("text to speech")
        assertEquals("text_to_speech", tts.firstOrNull()?.id)

        val rep = ToolRegistry.searchTools("text repeater")
        assertEquals("text_repeater", rep.firstOrNull()?.id)

        val enc = ToolRegistry.searchTools("text encryption")
        assertEquals("text_encryption", enc.firstOrNull()?.id)

        val blend = ToolRegistry.searchTools("color blender")
        assertEquals("color_picker", blend.firstOrNull()?.id)

        val tone = ToolRegistry.searchTools("tone generator")
        assertEquals("tone_generator", tone.firstOrNull()?.id)

        val step = ToolRegistry.searchTools("step tracker")
        assertEquals("step_tracker", step.firstOrNull()?.id)

        val trans = ToolRegistry.searchTools("translator")
        assertEquals("translator", trans.firstOrNull()?.id)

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
