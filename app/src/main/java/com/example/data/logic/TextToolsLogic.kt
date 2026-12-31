package com.example.data.logic

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.ceil

data class WordStats(
    val words: Int,
    val characters: Int,
    val charsNoSpaces: Int,
    val sentences: Int,
    val lines: Int,
    val readTimeLabel: String,
)

data class RepeatResult(
    val text: String,
    val requestedCount: Int,
    val actualCount: Int,
    val wasTruncated: Boolean,
)

enum class EncryptionAlgorithm(
    val label: String,
    val keyLengthBytes: Int,
    val requiresKey: Boolean,
    val supportsDecrypt: Boolean,
) {
    AES_128("AES-128", 16, true, true),
    AES_256("AES-256", 32, true, true),
    BASE64("Base64", 0, false, true),
    SHA_256("SHA-256", 0, false, false),
}

object TextToolsLogic {
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val LINE_SPLIT_REGEX = Regex("\\r?\\n")
    private val DECIMAL_DOT_REGEX = Regex("(?<=\\d)\\.(?=\\d)")
    private val SENTENCE_SPLIT_REGEX = Regex("[.!?]+")
    private val ALPHANUMERIC_REGEX = Regex("[a-zA-Z0-9]")
    private val WORD_BOUNDARY_REGEX = Regex("[\\s_-]+|(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])")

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
        val words = if (trimmed.isNotEmpty()) trimmed.split(WHITESPACE_REGEX).size else 0
        val chars = input.length
        val charsNoSpaces = input.replace(WHITESPACE_REGEX, "").length
        val lines = input.split(LINE_SPLIT_REGEX).size
        val sentences = if (trimmed.isNotEmpty()) {
            trimmed.replace(DECIMAL_DOT_REGEX, "_")
                .split(SENTENCE_SPLIT_REGEX)
                .count { ALPHANUMERIC_REGEX.containsMatchIn(it) }
        } else 0
        val readSec = if (words == 0) 0 else ceil(words / 3.3).toInt()
        val readLabel = if (readSec < 60) "${readSec}s" else "${readSec / 60}m ${readSec % 60}s"
        return WordStats(words, chars, charsNoSpaces, sentences, lines, readLabel)
    }

    fun convertCase(text: String, mode: String): String {
        if (text.isEmpty()) return ""
        val words = text.trim()
            .split(WORD_BOUNDARY_REGEX)
            .filter { it.isNotEmpty() }
        return when (mode) {
            "UPPERCASE" -> text.uppercase()
            "lowercase" -> text.lowercase()
            "Title Case" -> words.joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }
            "Sentence case" -> {
                val lowered = text.lowercase()
                val sb = StringBuilder(lowered.length)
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
        var lines = input.split(LINE_SPLIT_REGEX)
        if (trimSpaces) lines = lines.map { it.trim().replace(WHITESPACE_REGEX, " ") }
        if (removeBlankLines) lines = lines.filter { it.isNotBlank() }
        if (deduplicateLines) lines = lines.distinct()
        if (sortLines) lines = lines.sortedBy { it.lowercase() }
        return lines.joinToString("\n")
    }

    const val MIN_REPEAT_COUNT = 1
    const val MAX_REPEAT_COUNT = 1000
    const val MAX_REPEAT_OUTPUT_CHARS = 100_000

    fun repeatText(
        input: String,
        requestedCount: Int,
        separateWithNewLine: Boolean,
        maxOutputChars: Int = MAX_REPEAT_OUTPUT_CHARS,
    ): RepeatResult {
        val safeCount = requestedCount.coerceIn(MIN_REPEAT_COUNT, MAX_REPEAT_COUNT)
        if (input.isEmpty()) {
            return RepeatResult("", safeCount, 0, false)
        }
        val separator = if (separateWithNewLine) "\n" else " "
        val sb = StringBuilder()
        var actual = 0
        var truncated = false
        for (i in 0 until safeCount) {
            val needed = input.length + if (i > 0) separator.length else 0
            if (actual > 0 && sb.length + needed > maxOutputChars) {
                truncated = true
                break
            }
            if (i > 0) sb.append(separator)
            if (input.length > maxOutputChars && actual == 0) {
                sb.append(input.substring(0, maxOutputChars))
                actual = 1
                truncated = true
                break
            }
            sb.append(input)
            actual++
        }
        return RepeatResult(
            text = sb.toString(),
            requestedCount = safeCount,
            actualCount = actual,
            wasTruncated = truncated,
        )
    }

    private val cryptoRng = SecureRandom()
    private const val AES_IV_BYTES = 16
    private const val AES_TRANSFORMATION = "AES/CBC/PKCS5Padding"

    fun deriveFixedKeyBytes(secretKey: String, lengthBytes: Int): ByteArray {
        val raw = secretKey.toByteArray(Charsets.UTF_8)
        val out = ByteArray(lengthBytes)
        val copyLen = minOf(raw.size, lengthBytes)
        System.arraycopy(raw, 0, out, 0, copyLen)
        return out
    }

    fun encryptOrHashText(
        input: String,
        algorithm: EncryptionAlgorithm,
        secretKey: String,
    ): Result<String> {
        if (input.isEmpty()) return Result.failure(IllegalArgumentException("Enter text to process."))
        return runCatching {
            val bytes = input.toByteArray(Charsets.UTF_8)
            when (algorithm) {
                EncryptionAlgorithm.AES_128, EncryptionAlgorithm.AES_256 -> {
                    require(secretKey.isNotEmpty()) { "Enter a secret key for ${algorithm.label}." }
                    val keyBytes = deriveFixedKeyBytes(secretKey, algorithm.keyLengthBytes)
                    val iv = ByteArray(AES_IV_BYTES).also { cryptoRng.nextBytes(it) }
                    val cipher = Cipher.getInstance(AES_TRANSFORMATION)
                    cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(iv))
                    val encrypted = cipher.doFinal(bytes)
                    val combined = ByteArray(iv.size + encrypted.size)
                    System.arraycopy(iv, 0, combined, 0, iv.size)
                    System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
                    encodeBase64Pure(combined)
                }
                EncryptionAlgorithm.BASE64 -> encodeBase64Pure(bytes)
                EncryptionAlgorithm.SHA_256 -> {
                    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
                    digest.joinToString("") { "%02x".format(it) }
                }
            }
        }
    }

    fun decryptText(
        input: String,
        algorithm: EncryptionAlgorithm,
        secretKey: String,
    ): Result<String> {
        if (input.isEmpty()) return Result.failure(IllegalArgumentException("Enter text to decrypt."))
        return runCatching {
            when (algorithm) {
                EncryptionAlgorithm.AES_128, EncryptionAlgorithm.AES_256 -> {
                    require(secretKey.isNotEmpty()) { "Enter the secret key used to encrypt this text." }
                    val combined = decodeBase64Pure(input.trim())
                    require(combined.size > AES_IV_BYTES) {
                        "Invalid ciphertext. Expected Base64 output with 16-byte IV."
                    }
                    val iv = combined.copyOfRange(0, AES_IV_BYTES)
                    val encrypted = combined.copyOfRange(AES_IV_BYTES, combined.size)
                    val keyBytes = deriveFixedKeyBytes(secretKey, algorithm.keyLengthBytes)
                    val cipher = Cipher.getInstance(AES_TRANSFORMATION)
                    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(iv))
                    val plain = cipher.doFinal(encrypted)
                    String(plain, Charsets.UTF_8)
                }
                EncryptionAlgorithm.BASE64 -> {
                    String(decodeBase64Pure(input.trim()), Charsets.UTF_8)
                }
                EncryptionAlgorithm.SHA_256 -> {
                    throw IllegalArgumentException("SHA-256 is a one-way cryptographic hash and cannot be decrypted.")
                }
            }
        }
    }

    private const val B64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    internal fun encodeBase64Pure(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val sb = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val hasB1 = i + 1 < data.size
            val hasB2 = i + 2 < data.size
            val b1 = if (hasB1) data[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) data[i + 2].toInt() and 0xFF else 0
            val n = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(B64_ALPHABET[(n ushr 18) and 0x3F])
            sb.append(B64_ALPHABET[(n ushr 12) and 0x3F])
            sb.append(if (hasB1) B64_ALPHABET[(n ushr 6) and 0x3F] else '=')
            sb.append(if (hasB2) B64_ALPHABET[n and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }

    internal fun decodeBase64Pure(encoded: String): ByteArray {
        val clean = encoded.filterNot { it.isWhitespace() }
        if (clean.isEmpty()) return ByteArray(0)
        require(clean.length % 4 == 0) { "Invalid Base64 length." }
        var pad = 0
        if (clean.endsWith("==")) pad = 2
        else if (clean.endsWith("=")) pad = 1
        val outLen = (clean.length / 4) * 3 - pad
        val out = ByteArray(outLen)
        var outIdx = 0
        var i = 0
        while (i < clean.length) {
            val c0 = B64_ALPHABET.indexOf(clean[i])
            val c1 = B64_ALPHABET.indexOf(clean[i + 1])
            val c2 = if (clean[i + 2] == '=') 0 else B64_ALPHABET.indexOf(clean[i + 2])
            val c3 = if (clean[i + 3] == '=') 0 else B64_ALPHABET.indexOf(clean[i + 3])
            require(c0 >= 0 && c1 >= 0 && c2 >= 0 && c3 >= 0) { "Invalid Base64 characters." }
            val n = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            if (outIdx < outLen) out[outIdx++] = ((n ushr 16) and 0xFF).toByte()
            if (outIdx < outLen) out[outIdx++] = ((n ushr 8) and 0xFF).toByte()
            if (outIdx < outLen) out[outIdx++] = (n and 0xFF).toByte()
            i += 4
        }
        return out
    }
}
