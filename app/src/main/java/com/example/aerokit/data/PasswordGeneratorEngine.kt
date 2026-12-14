package com.example.aerokit.data

import java.security.SecureRandom
import kotlin.math.log2

data class PasswordConfig(
    val length: Int = 16,
    val includeUppercase: Boolean = true,
    val includeLowercase: Boolean = true,
    val includeDigits: Boolean = true,
    val includeSymbols: Boolean = true,
    val excludeAmbiguous: Boolean = false,
    val requireEachSelectedType: Boolean = true,
    val customSymbols: String = PasswordGeneratorEngine.DEFAULT_SYMBOLS
) {
    val activeCategoryCount: Int
        get() = listOf(includeUppercase, includeLowercase, includeDigits, includeSymbols).count { it }
}

enum class PasswordStrengthLevel(val label: String) {
    WEAK("Weak"),
    FAIR("Fair"),
    GOOD("Good"),
    STRONG("Strong"),
    VERY_STRONG("Very Strong")
}

data class PasswordStrengthReport(
    val entropyBits: Double,
    val poolSize: Int,
    val level: PasswordStrengthLevel,
    val progress: Float,
    val upperCount: Int,
    val lowerCount: Int,
    val digitCount: Int,
    val symbolCount: Int
)

data class GeneratedPasswordResult(
    val password: String,
    val strength: PasswordStrengthReport
)

object PasswordGeneratorEngine {

    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 64
    const val UPPERCASE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    const val LOWERCASE_CHARS = "abcdefghijklmnopqrstuvwxyz"
    const val DIGIT_CHARS = "0123456789"
    const val DEFAULT_SYMBOLS = "!@#\$%^&*()-_=+[]{}?~"
    val AMBIGUOUS_CHARS = setOf('0', 'O', 'o', '1', 'l', 'I')

    private val secureRandom = SecureRandom()

    fun sanitizeSymbols(raw: String): String {
        val seen = LinkedHashSet<Char>()
        for (ch in raw) {
            if (!ch.isWhitespace() && !ch.isISOControl() && !ch.isLetterOrDigit()) {
                seen.add(ch)
            }
        }
        return if (seen.isEmpty()) DEFAULT_SYMBOLS else seen.joinToString("")
    }

    fun resolvePools(config: PasswordConfig): List<String> {
        fun filterAmbiguous(chars: String): String =
            if (config.excludeAmbiguous) chars.filterNot { it in AMBIGUOUS_CHARS } else chars

        val pools = mutableListOf<String>()
        if (config.includeUppercase) {
            filterAmbiguous(UPPERCASE_CHARS).takeIf { it.isNotEmpty() }?.let(pools::add)
        }
        if (config.includeLowercase) {
            filterAmbiguous(LOWERCASE_CHARS).takeIf { it.isNotEmpty() }?.let(pools::add)
        }
        if (config.includeDigits) {
            filterAmbiguous(DIGIT_CHARS).takeIf { it.isNotEmpty() }?.let(pools::add)
        }
        if (config.includeSymbols) {
            val symbols = filterAmbiguous(sanitizeSymbols(config.customSymbols))
            if (symbols.isNotEmpty()) pools.add(symbols)
        }

        if (pools.isEmpty()) {
            pools.add(filterAmbiguous(LOWERCASE_CHARS))
            pools.add(filterAmbiguous(DIGIT_CHARS))
        }
        return pools
    }

    fun generate(
        config: PasswordConfig,
        rng: SecureRandom = secureRandom
    ): GeneratedPasswordResult {
        val targetLength = config.length.coerceIn(MIN_LENGTH, MAX_LENGTH)
        val pools = resolvePools(config)
        val masterPool = buildString {
            val seen = HashSet<Char>()
            for (pool in pools) {
                for (ch in pool) {
                    if (seen.add(ch)) append(ch)
                }
            }
        }

        val chars = CharArray(targetLength)
        var cursor = 0

        if (config.requireEachSelectedType && pools.isNotEmpty()) {
            val requiredPools = if (pools.size <= targetLength) {
                pools
            } else {
                pools.shuffled(rng).take(targetLength)
            }
            for (pool in requiredPools) {
                chars[cursor++] = pool[rng.nextInt(pool.length)]
            }
        }

        while (cursor < targetLength) {
            chars[cursor++] = masterPool[rng.nextInt(masterPool.length)]
        }

        // Unbiased Fisher-Yates shuffle
        for (i in chars.lastIndex downTo 1) {
            val swapIndex = rng.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[swapIndex]
            chars[swapIndex] = tmp
        }

        val password = chars.concatToString()
        val strength = evaluateStrength(password = password, poolSize = masterPool.length)
        return GeneratedPasswordResult(password = password, strength = strength)
    }

    fun generateBatch(
        config: PasswordConfig,
        count: Int,
        rng: SecureRandom = secureRandom
    ): List<GeneratedPasswordResult> {
        val safeCount = count.coerceIn(1, 10)
        return List(safeCount) { generate(config, rng) }
    }

    fun evaluateStrength(password: String, poolSize: Int? = null): PasswordStrengthReport {
        var upper = 0
        var lower = 0
        var digits = 0
        var symbols = 0

        for (ch in password) {
            when {
                ch.isUpperCase() -> upper++
                ch.isLowerCase() -> lower++
                ch.isDigit() -> digits++
                else -> symbols++
            }
        }

        val effectivePool = poolSize?.takeIf { it > 0 } ?: buildPoolEstimate(upper, lower, digits, symbols)
        val entropyBits = if (password.isEmpty() || effectivePool <= 1) {
            0.0
        } else {
            password.length * log2(effectivePool.toDouble())
        }

        val level = when {
            entropyBits < 36.0 -> PasswordStrengthLevel.WEAK
            entropyBits < 56.0 -> PasswordStrengthLevel.FAIR
            entropyBits < 76.0 -> PasswordStrengthLevel.GOOD
            entropyBits < 100.0 -> PasswordStrengthLevel.STRONG
            else -> PasswordStrengthLevel.VERY_STRONG
        }
        val progress = (entropyBits / 112.0).toFloat().coerceIn(0.08f, 1f)

        return PasswordStrengthReport(
            entropyBits = entropyBits,
            poolSize = effectivePool,
            level = level,
            progress = progress,
            upperCount = upper,
            lowerCount = lower,
            digitCount = digits,
            symbolCount = symbols
        )
    }

    private fun buildPoolEstimate(upper: Int, lower: Int, digits: Int, symbols: Int): Int {
        var size = 0
        if (upper > 0) size += UPPERCASE_CHARS.length
        if (lower > 0) size += LOWERCASE_CHARS.length
        if (digits > 0) size += DIGIT_CHARS.length
        if (symbols > 0) size += DEFAULT_SYMBOLS.length
        return size.coerceAtLeast(1)
    }
}
