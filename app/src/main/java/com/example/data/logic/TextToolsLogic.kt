package com.example.data.logic

import kotlin.math.ceil

data class WordStats(
    val words: Int,
    val characters: Int,
    val charsNoSpaces: Int,
    val sentences: Int,
    val lines: Int,
    val readTimeLabel: String,
)

object TextToolsLogic {
    val CASE_MODES = listOf(
        "UPPERCASE",
        "lowercase",
        "Title Case",
        "Sentence case",
        "camelCase",
        "snake_case",
        "kebab-case",
    )

    fun analyzeText(input: String): WordStats {
        if (input.isEmpty()) return WordStats(0, 0, 0, 0, 0, "0s")
        val trimmed = input.trim()
        val words = if (trimmed.isNotEmpty()) trimmed.split(Regex("\\s+")).size else 0
        val chars = input.length
        val charsNoSpaces = input.replace(Regex("\\s+"), "").length
        val lines = input.split(Regex("\\r?\\n")).size
        val sentences = if (trimmed.isNotEmpty()) {
            trimmed.replace(Regex("(?<=\\d)\\.(?=\\d)"), "_")
                .split(Regex("[.!?]+"))
                .count { Regex("[a-zA-Z0-9]").containsMatchIn(it) }
        } else 0
        val readSec = if (words == 0) 0 else ceil(words / 3.3).toInt()
        val readLabel = if (readSec < 60) "${readSec}s" else "${readSec / 60}m ${readSec % 60}s"
        return WordStats(words, chars, charsNoSpaces, sentences, lines, readLabel)
    }

    fun convertCase(text: String, mode: String): String {
        if (text.isEmpty()) return ""
        val words = text.trim()
            .split(Regex("[\\s_-]+|(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])"))
            .filter { it.isNotEmpty() }
        return when (mode) {
            "UPPERCASE" -> text.uppercase()
            "lowercase" -> text.lowercase()
            "Title Case" -> words.joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }
            "Sentence case" -> {
                val lowered = text.lowercase()
                val sb = StringBuilder()
                var cap = true
                for (ch in lowered) {
                    if (cap && ch.isLetter()) {
                        sb.append(ch.uppercaseChar())
                        cap = false
                    } else {
                        sb.append(ch)
                        if (ch == '.' || ch == '!' || ch == '?' || ch == '\n') cap = true
                        else if (cap && ch.isDigit()) cap = false
                    }
                }
                sb.toString()
            }
            "camelCase" -> words.mapIndexed { i, w ->
                if (i == 0) w.lowercase() else w.lowercase().replaceFirstChar { it.uppercase() }
            }.joinToString("")
            "snake_case" -> words.joinToString("_") { it.lowercase() }
            "kebab-case" -> words.joinToString("-") { it.lowercase() }
            else -> text
        }
    }

    fun cleanText(
        input: String,
        trimSpaces: Boolean,
        removeBlankLines: Boolean,
        deduplicateLines: Boolean,
        sortLines: Boolean,
    ): String {
        if (input.isEmpty()) return ""
        var lines = input.split(Regex("\\r?\\n"))
        if (trimSpaces) lines = lines.map { it.trim().replace(Regex("\\s+"), " ") }
        if (removeBlankLines) lines = lines.filter { it.isNotBlank() }
        if (deduplicateLines) lines = lines.distinct()
        if (sortLines) lines = lines.sortedBy { it.lowercase() }
        return lines.joinToString("\n")
    }
}
