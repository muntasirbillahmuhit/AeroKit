package com.example.data.logic

import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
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

data class DecryptionResult(
    val text: String,
    val isLegacy: Boolean,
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

    private val cryptoRng = SecureRandom()

    const val ENVELOPE_PREFIX_V2 = "v2:"
    const val PBKDF2_ITERATIONS = 600_000
    const val PBKDF2_SALT_BYTES = 16
    const val AES_GCM_IV_BYTES = 12
    const val AES_GCM_TAG_BITS = 128
    private const val AES_GCM_TAG_BYTES = AES_GCM_TAG_BITS / 8
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"

    private const val LEGACY_AES_IV_BYTES = 16
    private const val LEGACY_AES_TRANSFORMATION = "AES/CBC/PKCS5Padding"

    /**
     * Derives a key using PBKDF2-HMAC-SHA256 with a random salt and at least
     * [PBKDF2_ITERATIONS] iterations. Uses JCA [SecretKeyFactory] when available
     * (API 26+ and JVM) and falls back to an RFC 2898 HMAC-SHA256 implementation
     * on API 24–25 where `PBKDF2WithHmacSHA256` is not registered.
     */
    fun deriveKeyPbkdf2(
        secretKey: String,
        salt: ByteArray,
        keyLengthBytes: Int,
        iterations: Int = PBKDF2_ITERATIONS,
    ): ByteArray {
        require(secretKey.isNotEmpty()) { "Passphrase cannot be empty." }
        require(salt.size >= PBKDF2_SALT_BYTES) { "Salt must be at least $PBKDF2_SALT_BYTES bytes." }
        require(iterations >= PBKDF2_ITERATIONS) {
            "PBKDF2 iterations must be at least $PBKDF2_ITERATIONS."
        }
        val chars = secretKey.toCharArray()
        return try {
            val spec = PBEKeySpec(chars, salt, iterations, keyLengthBytes * 8)
            try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        } catch (_: NoSuchAlgorithmException) {
            pbkdf2HmacSha256Pure(secretKey.toByteArray(Charsets.UTF_8), salt, iterations, keyLengthBytes)
        } finally {
            chars.fill('\u0000')
        }
    }

    internal fun pbkdf2HmacSha256Pure(
        passwordBytes: ByteArray,
        salt: ByteArray,
        iterations: Int,
        keyLengthBytes: Int,
    ): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(passwordBytes, "HmacSHA256"))
        val hashLen = mac.macLength
        val blocks = (keyLengthBytes + hashLen - 1) / hashLen
        val out = ByteArray(keyLengthBytes)
        var outPos = 0
        for (block in 1..blocks) {
            val blockIndex = byteArrayOf(
                ((block ushr 24) and 0xFF).toByte(),
                ((block ushr 16) and 0xFF).toByte(),
                ((block ushr 8) and 0xFF).toByte(),
                (block and 0xFF).toByte(),
            )
            mac.update(salt)
            var u = mac.doFinal(blockIndex)
            val t = u.copyOf()
            for (iter in 2..iterations) {
                u = mac.doFinal(u)
                for (j in t.indices) {
                    t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                }
            }
            val copyLen = minOf(hashLen, keyLengthBytes - outPos)
            System.arraycopy(t, 0, out, outPos, copyLen)
            outPos += copyLen
        }
        return out
    }

    private fun deriveLegacyFixedKeyBytes(secretKey: String, lengthBytes: Int): ByteArray {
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
                    require(secretKey.isNotEmpty()) { "Enter a secret passphrase for ${algorithm.label}." }
                    val salt = ByteArray(PBKDF2_SALT_BYTES).also { cryptoRng.nextBytes(it) }
                    val iv = ByteArray(AES_GCM_IV_BYTES).also { cryptoRng.nextBytes(it) }
                    val keyBytes = deriveKeyPbkdf2(secretKey, salt, algorithm.keyLengthBytes, PBKDF2_ITERATIONS)
                    try {
                        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                        cipher.init(
                            Cipher.ENCRYPT_MODE,
                            SecretKeySpec(keyBytes, "AES"),
                            GCMParameterSpec(AES_GCM_TAG_BITS, iv),
                        )
                        val encrypted = cipher.doFinal(bytes)
                        val combined = ByteArray(salt.size + iv.size + encrypted.size)
                        System.arraycopy(salt, 0, combined, 0, salt.size)
                        System.arraycopy(iv, 0, combined, salt.size, iv.size)
                        System.arraycopy(encrypted, 0, combined, salt.size + iv.size, encrypted.size)
                        ENVELOPE_PREFIX_V2 + encodeBase64Pure(combined)
                    } finally {
                        keyBytes.fill(0)
                    }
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
    ): Result<String> = decryptTextDetailed(input, algorithm, secretKey).map { it.text }

    fun decryptTextDetailed(
        input: String,
        algorithm: EncryptionAlgorithm,
        secretKey: String,
    ): Result<DecryptionResult> {
        if (input.isEmpty()) return Result.failure(IllegalArgumentException("Enter text to decrypt."))
        return runCatching {
            val trimmed = input.trim()
            when (algorithm) {
                EncryptionAlgorithm.AES_128, EncryptionAlgorithm.AES_256 -> {
                    require(secretKey.isNotEmpty()) { "Enter the secret passphrase used to encrypt this text." }
                    if (trimmed.startsWith(ENVELOPE_PREFIX_V2)) {
                        val payloadB64 = trimmed.removePrefix(ENVELOPE_PREFIX_V2)
                        val combined = decodeBase64Pure(payloadB64)
                        val minLen = PBKDF2_SALT_BYTES + AES_GCM_IV_BYTES + AES_GCM_TAG_BYTES
                        require(combined.size >= minLen) {
                            "Invalid v2 ciphertext. Payload is truncated or corrupted."
                        }
                        val salt = combined.copyOfRange(0, PBKDF2_SALT_BYTES)
                        val iv = combined.copyOfRange(PBKDF2_SALT_BYTES, PBKDF2_SALT_BYTES + AES_GCM_IV_BYTES)
                        val encrypted = combined.copyOfRange(PBKDF2_SALT_BYTES + AES_GCM_IV_BYTES, combined.size)
                        val keyBytes = deriveKeyPbkdf2(secretKey, salt, algorithm.keyLengthBytes, PBKDF2_ITERATIONS)
                        try {
                            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                            cipher.init(
                                Cipher.DECRYPT_MODE,
                                SecretKeySpec(keyBytes, "AES"),
                                GCMParameterSpec(AES_GCM_TAG_BITS, iv),
                            )
                            val plain = try {
                                cipher.doFinal(encrypted)
                            } catch (_: AEADBadTagException) {
                                throw IllegalArgumentException(
                                    "Decryption failed. Wrong passphrase, wrong AES mode, or tampered ciphertext."
                                )
                            }
                            DecryptionResult(String(plain, Charsets.UTF_8), isLegacy = false)
                        } finally {
                            keyBytes.fill(0)
                        }
                    } else if (trimmed.contains(':')) {
                        val prefix = trimmed.substringBefore(':')
                        throw IllegalArgumentException("Unsupported ciphertext version prefix: '$prefix:'.")
                    } else {
                        // Legacy AES-CBC fallback (unprefixed Base64 with 16-byte IV and zero-padded/truncated key).
                        val combined = decodeBase64Pure(trimmed)
                        require(combined.size > LEGACY_AES_IV_BYTES) {
                            "Invalid ciphertext. Expected v2 AES-GCM output or legacy Base64 AES-CBC payload."
                        }
                        val iv = combined.copyOfRange(0, LEGACY_AES_IV_BYTES)
                        val encrypted = combined.copyOfRange(LEGACY_AES_IV_BYTES, combined.size)
                        val keyBytes = deriveLegacyFixedKeyBytes(secretKey, algorithm.keyLengthBytes)
                        try {
                            val cipher = Cipher.getInstance(LEGACY_AES_TRANSFORMATION)
                            cipher.init(
                                Cipher.DECRYPT_MODE,
                                SecretKeySpec(keyBytes, "AES"),
                                IvParameterSpec(iv),
                            )
                            val plain = cipher.doFinal(encrypted)
                            DecryptionResult(String(plain, Charsets.UTF_8), isLegacy = true)
                        } finally {
                            keyBytes.fill(0)
                        }
                    }
                }
                EncryptionAlgorithm.BASE64 -> {
                    DecryptionResult(String(decodeBase64Pure(trimmed), Charsets.UTF_8), isLegacy = false)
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
