package com.example.data.logic

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Online translation engine backed by [NetworkApi.translateText].
 */
object TranslatorEngine {

    private const val GENERIC_ERROR = "Unable to translate right now. Try again."

    fun isConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    suspend fun translate(
        context: Context,
        text: String,
        sourceCode: String,
        targetCode: String,
    ): Result<TranslationResult> = withContext(Dispatchers.IO) {
        val cleanText = text.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (cleanText.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException(GENERIC_ERROR))
        }
        val tgt = targetCode.ifBlank { "en" }
        if (NetworkApi.sameBaseLanguage(sourceCode, tgt)) {
            return@withContext Result.success(
                TranslationResult(translatedText = cleanText, detectedSourceCode = tgt, providerName = ""),
            )
        }
        if (!isConnected(context)) {
            return@withContext Result.failure(IllegalStateException(GENERIC_ERROR))
        }

        val resolvedSrc = if (sourceCode == "auto" || sourceCode.isBlank()) "auto" else sourceCode
        val outcome = NetworkApi.translateText(cleanText, resolvedSrc, tgt)
        outcome.onFailure { if (it is CancellationException) throw it }
        outcome.fold(
            onSuccess = { Result.success(it.copy(providerName = "")) },
            onFailure = { Result.failure(IllegalStateException(GENERIC_ERROR)) },
        )
    }
}
