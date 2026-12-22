package com.example.aerokit.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import java.util.Locale

private val ALLOWED_EXTERNAL_SCHEMES = setOf("https", "http", "mailto", "tel", "geo", "sms")

/**
 * Safely unwraps any [ContextWrapper] chain to locate the hosting [Activity], or null.
 */
tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

/**
 * Validates whether a raw URI string uses an allowlisted external action scheme.
 * Blocks unsafe schemes such as `javascript:`, `file:`, `content:`, or `intent:`.
 */
fun isSafeExternalUri(rawUri: String?): Boolean {
    val trimmed = rawUri?.trim().orEmpty()
    if (trimmed.isEmpty()) return false
    val schemeEnd = trimmed.indexOf(':')
    if (schemeEnd <= 0) return false
    val scheme = trimmed.substring(0, schemeEnd).lowercase(Locale.ROOT)
    return scheme in ALLOWED_EXTERNAL_SCHEMES
}

/**
 * Launches an external URI only if its scheme is explicitly allowlisted.
 * Returns true if the Activity launch succeeded, false otherwise.
 */
fun Context.openSafeExternalUri(rawUri: String?): Boolean {
    val trimmed = rawUri?.trim()?.takeIf { it.isNotEmpty() } ?: return false
    if (!isSafeExternalUri(trimmed)) return false
    return runCatching {
        val parsed = Uri.parse(trimmed)
        val intent = Intent(Intent.ACTION_VIEW, parsed)
        if (findHostActivity() == null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
        true
    }.getOrDefault(false)
}
