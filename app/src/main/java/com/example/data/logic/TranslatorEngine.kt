package com.example.data.logic

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Hybrid translation engine:
 * - Uses online translation when connected, and silently downloads ML Kit models
 *   in the background for the resolved language pair.
 * - Uses ML Kit on-device language identification + translation when offline
 *   (or if the online request fails), using only models already on device.
 * - Exposes no online/offline/model labels to the UI.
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

    internal fun toMlKitLanguage(code: String?): String? {
        if (code.isNullOrBlank() || code.equals("auto", ignoreCase = true)) return null
        val base = code.trim().lowercase().substringBefore('-').substringBefore('_')
        return TranslateLanguage.fromLanguageTag(base)
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { err ->
            if (cont.isActive) cont.resumeWithException(err)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }

    private suspend fun identifyLanguageCode(text: String): String? {
        val identifier = LanguageIdentification.getClient()
        return try {
            val tag = identifier.identifyLanguage(text).awaitResult()
            if (tag.isNullOrBlank() || tag == "und") null else tag
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            runCatching { identifier.close() }
        }
    }

    private fun silentlyCacheModels(sourceCode: String?, targetCode: String?) {
        val src = toMlKitLanguage(sourceCode) ?: return
        val tgt = toMlKitLanguage(targetCode) ?: return
        if (src == tgt) return
        runCatching {
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(src)
                .setTargetLanguage(tgt)
                .build()
            val client = Translation.getClient(options)
            val conditions = DownloadConditions.Builder().build()
            client.downloadModelIfNeeded(conditions)
                .addOnCompleteListener { runCatching { client.close() } }
        }
    }

    private suspend fun translateOnDeviceIfAvailable(
        text: String,
        sourceCode: String,
        targetCode: String,
    ): Result<TranslationResult> {
        val detectedRaw = if (sourceCode == "auto" || sourceCode.isBlank()) {
            identifyLanguageCode(text)
        } else {
            sourceCode
        } ?: return Result.failure(IllegalStateException(GENERIC_ERROR))

        val src = toMlKitLanguage(detectedRaw) ?: return Result.failure(IllegalStateException(GENERIC_ERROR))
        val tgt = toMlKitLanguage(targetCode) ?: return Result.failure(IllegalStateException(GENERIC_ERROR))

        if (src == tgt) {
            return Result.success(
                TranslationResult(
                    translatedText = text.trim(),
                    detectedSourceCode = if (sourceCode == "auto") src else null,
                    providerName = "",
                ),
            )
        }

        val modelManager = RemoteModelManager.getInstance()
        val hasSrc = runCatching {
            modelManager.isModelDownloaded(TranslateRemoteModel.Builder(src).build()).awaitResult()
        }.getOrDefault(false)
        val hasTgt = runCatching {
            modelManager.isModelDownloaded(TranslateRemoteModel.Builder(tgt).build()).awaitResult()
        }.getOrDefault(false)

        if (!hasSrc || !hasTgt) {
            return Result.failure(IllegalStateException(GENERIC_ERROR))
        }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(src)
            .setTargetLanguage(tgt)
            .build()
        val translator = Translation.getClient(options)
        return try {
            val translated = translator.translate(text.trim()).awaitResult().trim()
            if (translated.isEmpty()) {
                Result.failure(IllegalStateException(GENERIC_ERROR))
            } else {
                Result.success(
                    TranslationResult(
                        translatedText = translated,
                        detectedSourceCode = if (sourceCode == "auto") src else null,
                        providerName = "",
                    ),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(IllegalStateException(GENERIC_ERROR))
        } finally {
            runCatching { translator.close() }
        }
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
        val online = isConnected(context)

        if (online) {
            val resolvedSrc = if (sourceCode == "auto" || sourceCode.isBlank()) {
                "auto"
            } else {
                sourceCode
            }

            var onlineResult = NetworkApi.translateText(cleanText, resolvedSrc, tgt)
            if (onlineResult.isFailure && resolvedSrc == "auto") {
                val identified = identifyLanguageCode(cleanText)
                if (!identified.isNullOrBlank()) {
                    if (NetworkApi.sameBaseLanguage(identified, tgt)) {
                        return@withContext Result.success(
                            TranslationResult(
                                translatedText = cleanText,
                                detectedSourceCode = identified,
                                providerName = "",
                            ),
                        )
                    }
                    onlineResult = NetworkApi.translateText(cleanText, identified, tgt)
                }
            }

            if (onlineResult.isSuccess) {
                val res = onlineResult.getOrThrow()
                val effectiveSrc = res.detectedSourceCode ?: if (sourceCode != "auto") sourceCode else null
                // Silently cache models for offline use later.
                silentlyCacheModels(effectiveSrc, tgt)
                return@withContext Result.success(
                    res.copy(providerName = ""),
                )
            }
        }

        // Offline or online failure: try already-downloaded on-device ML Kit models.
        val offlineResult = translateOnDeviceIfAvailable(cleanText, sourceCode, tgt)
        if (offlineResult.isSuccess) {
            offlineResult
        } else {
            Result.failure(IllegalStateException(GENERIC_ERROR))
        }
    }
}
