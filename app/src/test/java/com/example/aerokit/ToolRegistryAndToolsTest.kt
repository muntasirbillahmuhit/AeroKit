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
            ToolRegistry.CATEGORY_DEVELOPER,
            ToolRegistry.CATEGORY_SYSTEM
        )
        assertEquals(9, ToolRegistry.categories.size)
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
}
