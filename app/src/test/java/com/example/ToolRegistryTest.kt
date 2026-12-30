package com.example

import com.example.data.ToolRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolRegistryTest {

    @Test
    fun catalog_has53UniqueToolsAcross10Categories() {
        assertEquals(53, ToolRegistry.TOOLS.size)
        assertEquals(10, ToolRegistry.CATEGORIES.size)
        val uniqueIds = ToolRegistry.TOOLS.map { it.id }.toSet()
        assertEquals(ToolRegistry.TOOLS.size, uniqueIds.size)
        ToolRegistry.TOOLS.forEach { tool ->
            assertNotNull("Unknown category ${tool.categoryId} on ${tool.id}", ToolRegistry.categoryById(tool.categoryId))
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

        val multi = ToolRegistry.searchTools("pdf merge")
        assertTrue(multi.any { it.id == "merge_pdf" })

        val scoped = ToolRegistry.exploreTools("", ToolRegistry.CATEGORY_SENSORS)
        assertTrue(scoped.isNotEmpty())
        assertTrue(scoped.all { it.categoryId == ToolRegistry.CATEGORY_SENSORS })
    }
}
