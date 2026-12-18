package com.example.aerokit

import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.navigation.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationAndRegistryAuditTest {

    @Test
    fun allToolsHaveUniqueIdsAndKnownCategories() {
        val ids = ToolRegistry.tools.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        assertTrue(ToolRegistry.tools.size >= 45)

        val categoryIds = ToolRegistry.categories.map { it.id }.toSet()
        ToolRegistry.tools.forEach { tool ->
            assertTrue("Unknown categoryId ${tool.categoryId} on ${tool.id}", tool.categoryId in categoryIds)
        }
        ToolRegistry.categories.forEach { cat ->
            assertTrue("Category ${cat.id} should not be empty", ToolRegistry.toolsForCategory(cat.id).isNotEmpty())
        }
    }

    @Test
    fun categorySearchNeverLeaksToolsFromOtherCategories() {
        ToolRegistry.categories.forEach { category ->
            val filtered = ToolRegistry.searchTools(query = "a", categoryId = category.id)
            assertTrue(filtered.all { it.categoryId == category.id })
        }
    }

    @Test
    fun everyToolAndCategoryRouteResolvesSafelyViaMainActivity() {
        ToolRegistry.tools.forEach { tool ->
            assertEquals(tool.route, MainActivity.resolveSafeNavigationRoute(tool.route))
        }
        ToolRegistry.categories.forEach { category ->
            assertEquals(category.route, MainActivity.resolveSafeNavigationRoute(category.route))
        }

        val compatibilityRoutes = listOf(
            Screen.Home.route,
            Screen.Explore.route,
            Screen.Favorites.route,
            Screen.History.route,
            Screen.Settings.route,
            Screen.BatteryInfo.route,
            Screen.Converter.route,
            Screen.DeviceSystem.route
        )
        compatibilityRoutes.forEach { route ->
            assertEquals(route, MainActivity.resolveSafeNavigationRoute(route))
        }
    }

    @Test
    fun invalidOrUnknownDeepLinkRoutesFallbackToHome() {
        val invalidRoutes = listOf(
            null,
            "",
            "   ",
            "tool/non_existent_tool",
            "category/does_not_exist",
            "converter?tab=unknown_unit",
            "javascript:alert(1)"
        )
        invalidRoutes.forEach { raw ->
            assertEquals(Screen.Home.route, MainActivity.resolveSafeNavigationRoute(raw))
        }
    }
}
