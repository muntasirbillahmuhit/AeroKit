package com.example

import com.example.data.ToolRegistry
import com.example.data.recordRecentSearchInList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSearchAndSuggestionsTest {

    @Test
    fun recordRecentSearch_prependsDeduplicatesAndCaps() {
        var history = emptyList<String>()
        history = recordRecentSearchInList(history, "  PDF  ", maxCount = 3)
        history = recordRecentSearchInList(history, "qr", maxCount = 3)
        history = recordRecentSearchInList(history, "Network", maxCount = 3)
        assertEquals(listOf("Network", "qr", "PDF"), history)

        // Duplicate case-insensitively moves to front
        history = recordRecentSearchInList(history, "pdf", maxCount = 3)
        assertEquals(listOf("pdf", "Network", "qr"), history)

        // Adding fourth drops oldest
        history = recordRecentSearchInList(history, "Calculator", maxCount = 3)
        assertEquals(listOf("Calculator", "pdf", "Network"), history)

        // Too-short queries are ignored
        history = recordRecentSearchInList(history, " a ", maxCount = 3)
        assertEquals(listOf("Calculator", "pdf", "Network"), history)
    }

    @Test
    fun suggestSearchTerms_returnsRealCategoriesAndMatches() {
        val blank = ToolRegistry.suggestSearchTerms("", limit = 4)
        assertEquals(4, blank.size)
        val catNames = ToolRegistry.CATEGORIES.map { it.name }.toSet()
        assertTrue(blank.all { it in catNames })

        val calcSuggestions = ToolRegistry.suggestSearchTerms("calc", limit = 5)
        assertTrue(calcSuggestions.isNotEmpty())
        assertFalse(calcSuggestions.any { it.equals("calc", ignoreCase = true) })

        val pdfSuggestions = ToolRegistry.suggestSearchTerms("pdf", limit = 5)
        assertTrue(pdfSuggestions.any { it.contains("PDF", ignoreCase = true) })
    }

    @Test
    fun searchTools_findsByCategoryAndToolName() {
        val byCat = ToolRegistry.searchTools("Network")
        assertTrue(byCat.isNotEmpty())
        assertTrue(byCat.any { it.categoryId == ToolRegistry.CATEGORY_NETWORK })

        val byName = ToolRegistry.searchTools("Compass")
        assertTrue(byName.any { it.id == "compass" })
    }
}
