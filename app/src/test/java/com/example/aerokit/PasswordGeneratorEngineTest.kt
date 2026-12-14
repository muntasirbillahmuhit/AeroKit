package com.example.aerokit

import com.example.aerokit.data.PasswordConfig
import com.example.aerokit.data.PasswordGeneratorEngine
import com.example.aerokit.data.PasswordStrengthLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordGeneratorEngineTest {

    @Test
    fun generate_respectsCustomLengthsAndClamping() {
        val belowMin = PasswordGeneratorEngine.generate(PasswordConfig(length = 1))
        assertEquals(PasswordGeneratorEngine.MIN_LENGTH, belowMin.password.length)

        val aboveMax = PasswordGeneratorEngine.generate(PasswordConfig(length = 200))
        assertEquals(PasswordGeneratorEngine.MAX_LENGTH, aboveMax.password.length)

        listOf(4, 8, 12, 16, 24, 32, 64).forEach { target ->
            val result = PasswordGeneratorEngine.generate(PasswordConfig(length = target))
            assertEquals(target, result.password.length)
        }
    }

    @Test
    fun generate_respectsSelectedCharacterSetsAndGuaranteesInclusion() {
        val allEnabled = PasswordConfig(
            length = 12,
            includeUppercase = true,
            includeLowercase = true,
            includeDigits = true,
            includeSymbols = true,
            requireEachSelectedType = true
        )
        repeat(20) {
            val result = PasswordGeneratorEngine.generate(allEnabled)
            assertEquals(12, result.password.length)
            assertTrue(result.password.any { it in PasswordGeneratorEngine.UPPERCASE_CHARS })
            assertTrue(result.password.any { it in PasswordGeneratorEngine.LOWERCASE_CHARS })
            assertTrue(result.password.any { it in PasswordGeneratorEngine.DIGIT_CHARS })
            assertTrue(result.password.any { it in PasswordGeneratorEngine.DEFAULT_SYMBOLS })
        }

        val digitsOnly = PasswordConfig(
            length = 10,
            includeUppercase = false,
            includeLowercase = false,
            includeDigits = true,
            includeSymbols = false
        )
        val digitsResult = PasswordGeneratorEngine.generate(digitsOnly)
        assertEquals(10, digitsResult.password.length)
        assertTrue(digitsResult.password.all { it in PasswordGeneratorEngine.DIGIT_CHARS })
        assertEquals(10, digitsResult.strength.poolSize)
    }

    @Test
    fun generate_excludesAmbiguousCharactersWhenEnabled() {
        val config = PasswordConfig(
            length = 48,
            includeUppercase = true,
            includeLowercase = true,
            includeDigits = true,
            includeSymbols = false,
            excludeAmbiguous = true
        )
        repeat(15) {
            val pw = PasswordGeneratorEngine.generate(config).password
            assertTrue(pw.none { it in PasswordGeneratorEngine.AMBIGUOUS_CHARS })
        }
    }

    @Test
    fun generate_usesCustomSymbolsAndSanitizesAlphanumerics() {
        assertEquals("!@#", PasswordGeneratorEngine.sanitizeSymbols("a1!@ #b!"))
        assertEquals(
            PasswordGeneratorEngine.DEFAULT_SYMBOLS,
            PasswordGeneratorEngine.sanitizeSymbols("abc123   ")
        )

        val symbolsOnly = PasswordConfig(
            length = 12,
            includeUppercase = false,
            includeLowercase = false,
            includeDigits = false,
            includeSymbols = true,
            customSymbols = "@#\$"
        )
        val pw = PasswordGeneratorEngine.generate(symbolsOnly).password
        assertEquals(12, pw.length)
        assertTrue(pw.all { it in "@#\$" })
    }

    @Test
    fun generate_fallsBackSafelyWhenAllCharacterSetsDisabled() {
        val emptyConfig = PasswordConfig(
            length = 14,
            includeUppercase = false,
            includeLowercase = false,
            includeDigits = false,
            includeSymbols = false
        )
        val result = PasswordGeneratorEngine.generate(emptyConfig)
        assertEquals(14, result.password.length)
        assertFalse(result.password.isBlank())
    }

    @Test
    fun evaluateStrength_andBatchGeneration() {
        val weak = PasswordGeneratorEngine.evaluateStrength("1234", poolSize = 10)
        assertEquals(PasswordStrengthLevel.WEAK, weak.level)
        assertTrue(weak.entropyBits < 20.0)

        val strong = PasswordGeneratorEngine.generate(PasswordConfig(length = 24))
        assertEquals(PasswordStrengthLevel.VERY_STRONG, strong.strength.level)
        assertTrue(strong.strength.entropyBits > 100.0)

        val batch = PasswordGeneratorEngine.generateBatch(PasswordConfig(length = 16), count = 5)
        assertEquals(5, batch.size)
        assertEquals(5, batch.map { it.password }.toSet().size)
    }
}
