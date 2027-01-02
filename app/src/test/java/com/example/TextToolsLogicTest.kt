package com.example

import com.example.data.logic.TextToolsLogic
import org.junit.Assert.assertEquals
import org.junit.Test

class TextToolsLogicTest {

    @Test
    fun analyzeText_countsWordsCharsSentencesAndLines() {
        val empty = TextToolsLogic.analyzeText("")
        assertEquals(0, empty.words)
        assertEquals(0, empty.sentences)
        assertEquals("0s", empty.readTimeLabel)

        val sample = "Hello world. Price is 3.50!\nSecond line?"
        val stats = TextToolsLogic.analyzeText(sample)
        assertEquals(7, stats.words)
        assertEquals(3, stats.sentences)
        assertEquals(2, stats.lines)
    }

    @Test
    fun convertCase_supportsAllModes() {
        val input = "hello world_test"
        assertEquals("HELLO WORLD_TEST", TextToolsLogic.convertCase(input, "UPPERCASE"))
        assertEquals("hello world_test", TextToolsLogic.convertCase(input, "lowercase"))
        assertEquals("Hello World Test", TextToolsLogic.convertCase(input, "Title Case"))
        assertEquals("Hello world_test", TextToolsLogic.convertCase(input, "Sentence case"))
        assertEquals("helloWorldTest", TextToolsLogic.convertCase(input, "camelCase"))
        assertEquals("hello_world_test", TextToolsLogic.convertCase(input, "snake_case"))
        assertEquals("hello-world-test", TextToolsLogic.convertCase(input, "kebab-case"))
    }

    @Test
    fun cleanText_appliesFlagsInOrder() {
        val raw = "  beta   line  \n\nalpha line\nbeta line\n  gamma"
        val cleaned = TextToolsLogic.cleanText(
            input = raw,
            trimSpaces = true,
            removeBlankLines = true,
            deduplicateLines = true,
            sortLines = true,
        )
        assertEquals("alpha line\nbeta line\ngamma", cleaned)
    }
}
