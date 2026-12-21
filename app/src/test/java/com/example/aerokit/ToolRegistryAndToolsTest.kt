package com.example.aerokit

import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.screens.calculateAgeBreakdown
import com.example.aerokit.ui.screens.convertCaseText
import com.example.aerokit.ui.screens.evaluateArithmeticExpression
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class ToolRegistryAndToolsTest {

    @Test
    fun testAllRequiredCategoriesExistAndHaveTools() {
        val expectedCategoryIds = listOf(
            ToolRegistry.CATEGORY_CALCULATOR,
            ToolRegistry.CATEGORY_CONVERTER,
            ToolRegistry.CATEGORY_TEXT,
            ToolRegistry.CATEGORY_IMAGE,
            ToolRegistry.CATEGORY_PDF,
            ToolRegistry.CATEGORY_NETWORK,
            ToolRegistry.CATEGORY_PRODUCTIVITY,
            ToolRegistry.CATEGORY_SENSORS,
            ToolRegistry.CATEGORY_DEVELOPER,
            ToolRegistry.CATEGORY_SYSTEM
        )
        assertEquals(10, ToolRegistry.categories.size)
        expectedCategoryIds.forEach { id ->
            val cat = ToolRegistry.categoryById(id)
            assertNotNull("Category $id should exist", cat)
            val tools = ToolRegistry.toolsForCategory(id)
            assertTrue("Category $id should contain multiple tools", tools.size >= 2)
            assertEquals(tools.size, ToolRegistry.toolCountForCategory(id))
            assertTrue(tools.all { it.categoryId == id })
        }

        val networkTools = ToolRegistry.toolsForCategory(ToolRegistry.CATEGORY_NETWORK)
        assertFalse(networkTools.any { it.id == "weather" })
        assertEquals(
            setOf(
                "network_dashboard",
                "wifi_analyzer",
                "speed_test",
                "ping_test",
                "dns_lookup",
                "ip_info",
                "connection_monitor",
                "network_report"
            ),
            networkTools.map { it.id }.toSet()
        )

        val productivityTools = ToolRegistry.toolsForCategory(ToolRegistry.CATEGORY_PRODUCTIVITY)
        assertTrue(productivityTools.any { it.id == "weather" })
        assertEquals(ToolRegistry.CATEGORY_PRODUCTIVITY, ToolRegistry.toolById("weather")?.categoryId)
        assertEquals(
            setOf("clock", "weather", "stopwatch", "countdown_timer", "pomodoro_timer", "calendar", "daily_tasks"),
            productivityTools.map { it.id }.toSet()
        )

        val sensorTools = ToolRegistry.toolsForCategory(ToolRegistry.CATEGORY_SENSORS)
        assertEquals(
            setOf("compass", "bubble_level", "sound_meter", "light_meter", "magnetometer", "altimeter", "flashlight"),
            sensorTools.map { it.id }.toSet()
        )

        val systemTools = ToolRegistry.toolsForCategory(ToolRegistry.CATEGORY_SYSTEM)
        assertEquals(5, systemTools.size)
        assertEquals(
            setOf("device_info", "battery_monitor", "storage_analyzer", "clear_cache", "sensor_tester"),
            systemTools.map { it.id }.toSet()
        )
        val devTools = ToolRegistry.toolsForCategory(ToolRegistry.CATEGORY_DEVELOPER)
        assertFalse(devTools.any { it.id == "device_info" || it.id == "battery_info" || it.id == "battery_monitor" })
    }

    @Test
    fun testEveryToolHasUniqueIdNameAndDirectToolRoute() {
        val tools = ToolRegistry.tools
        assertTrue(tools.isNotEmpty())

        val ids = tools.map { it.id }
        assertEquals("Tool IDs must be unique", ids.size, ids.toSet().size)

        val names = tools.map { it.name }
        assertEquals("Tool names must be unique", names.size, names.toSet().size)

        val routes = tools.map { it.route }
        assertEquals("Tool routes must be unique", routes.size, routes.toSet().size)

        val validCategoryIds = ToolRegistry.categories.map { it.id }.toSet()
        tools.forEach { tool ->
            assertTrue("Tool ${tool.id} has invalid category ${tool.categoryId}", tool.categoryId in validCategoryIds)
            assertTrue("Tool ${tool.id} must have description", tool.description.isNotBlank())
            assertFalse(
                "Tool ${tool.id} must open a tool screen, not category screen",
                tool.route.startsWith("category/")
            )
        }
    }

    @Test
    fun testCategorySearchAndCrossCategoryIsolation() {
        val textTools = ToolRegistry.toolsForCategory(ToolRegistry.CATEGORY_TEXT)
        assertTrue(textTools.any { it.id == "word_counter" })
        assertFalse(textTools.any { it.id == "json_formatter" })

        val filtered = ToolRegistry.searchTools("json", ToolRegistry.CATEGORY_TEXT)
        assertTrue("JSON Formatter must not appear in Text Tools", filtered.isEmpty())

        val devFiltered = ToolRegistry.searchTools("json", ToolRegistry.CATEGORY_DEVELOPER)
        assertEquals(1, devFiltered.size)
        assertEquals("json_formatter", devFiltered.first().id)

        val globalFiltered = ToolRegistry.searchTools("currency")
        assertEquals(1, globalFiltered.size)
        assertEquals("converter?tab=currency", globalFiltered.first().route)
    }

    @Test
    fun testFeaturedToolsComeFromRegistry() {
        assertTrue(ToolRegistry.featuredTools.isNotEmpty())
        ToolRegistry.featuredTools.forEach { featured ->
            assertEquals(featured, ToolRegistry.toolById(featured.id))
        }
    }

    @Test
    fun testArithmeticExpressionAndTextHelpers() {
        assertEquals(14.0, evaluateArithmeticExpression("2+3*4"), 0.0001)
        assertEquals(12.5, evaluateArithmeticExpression("25%×50"), 0.0001)
        assertEquals("aeroKitSuite", convertCaseText("aero kit suite", "camelCase"))
        assertEquals("aero_kit_suite", convertCaseText("Aero Kit Suite", "snake_case"))

        val today = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 13, 0, 0, 0) }
        val age = calculateAgeBreakdown(2000, 12, 13, today)
        assertNotNull(age)
        assertEquals(26, age!!.years)
        assertEquals(0, age.months)
        assertEquals(0, age.days)
    }

    @Test
    fun testExploreToolsAreAlphabeticallyOrdered() {
        val allExplore = ToolRegistry.exploreTools()
        assertEquals(ToolRegistry.tools.size, allExplore.size)
        val names = allExplore.map { it.name }
        assertEquals(names.sortedBy { it.lowercase() }, names)
        assertEquals("Age Calculator", allExplore.first().name)
        assertEquals("World Clock", allExplore.last().name)

        val productivityExplore = ToolRegistry.exploreTools(categoryId = ToolRegistry.CATEGORY_PRODUCTIVITY)
        val prodNames = productivityExplore.map { it.name }
        assertEquals(prodNames.sortedBy { it.lowercase() }, prodNames)

        val queryExplore = ToolRegistry.exploreTools(query = "converter")
        val queryNames = queryExplore.map { it.name }
        assertEquals(queryNames.sortedBy { it.lowercase() }, queryNames)
    }

    @Test
    fun testCatalogGridConstantsAndBadgeResolution() {
        assertEquals(2, com.example.aerokit.ui.components.CATALOG_GRID_COLUMNS)
        assertEquals(3, com.example.aerokit.ui.components.CATALOG_SECTION_PREVIEW_ROWS)
        assertEquals(6, com.example.aerokit.ui.components.CATALOG_SECTION_PREVIEW_LIMIT)

        val compass = ToolRegistry.toolById("compass")!!
        val soundMeter = ToolRegistry.toolById("sound_meter")!!
        val flashlight = ToolRegistry.toolById("flashlight")!!
        val calc = ToolRegistry.toolById("basic_calculator")!!
        val speedTest = ToolRegistry.toolById("speed_test")!!

        // Active/running badge takes highest priority ahead of favorite, usage, and static capability badges
        val activeBadge = com.example.aerokit.ui.components.resolveToolBadge(
            tool = calc,
            isFavorite = true,
            openCount = 5,
            isActive = true
        )
        assertEquals("ACTIVE", activeBadge.label)
        assertTrue(activeBadge.highlighted)

        val activeOverLiveBadge = com.example.aerokit.ui.components.resolveToolBadge(
            tool = compass,
            isFavorite = false,
            openCount = 0,
            isActive = true
        )
        assertEquals("ACTIVE", activeOverLiveBadge.label)
        assertTrue(activeOverLiveBadge.highlighted)

        // Favorite badge takes next priority
        val pinnedBadge = com.example.aerokit.ui.components.resolveToolBadge(calc, isFavorite = true, openCount = 5)
        assertEquals("PINNED", pinnedBadge.label)
        assertTrue(pinnedBadge.highlighted)

        // Repeat usage badge beats static capability/category badge
        val usedBadge = com.example.aerokit.ui.components.resolveToolBadge(calc, isFavorite = false, openCount = 4)
        assertEquals("4×", usedBadge.label)
        assertTrue(usedBadge.highlighted)

        // Hardware / live capability badges
        assertEquals("LIVE", com.example.aerokit.ui.components.resolveToolBadge(compass).label)
        assertEquals("MIC", com.example.aerokit.ui.components.resolveToolBadge(soundMeter).label)
        assertEquals("CAM", com.example.aerokit.ui.components.resolveToolBadge(flashlight).label)

        // Calm neutral category/network badges
        val netBadge = com.example.aerokit.ui.components.resolveToolBadge(speedTest)
        assertEquals("NET", netBadge.label)
        assertFalse(netBadge.highlighted)

        val calcBadge = com.example.aerokit.ui.components.resolveToolBadge(calc)
        assertEquals("CALC", calcBadge.label)
        assertFalse(calcBadge.highlighted)
    }
}
