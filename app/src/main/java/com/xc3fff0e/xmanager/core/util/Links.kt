package com.xc3fff0e.xmanager.core.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.staticCompositionLocalOf

object Links {

    private val EXTERNAL_HOSTS = listOf(
        "discord.gg",
        "discord.com",
        "discordapp.com",
        "discord.me",
        "play.google.com",
        "market.android.com",
        "t.me",
    )

    private val EXTERNAL_SCHEMES = setOf(
        "mailto", "tel", "sms", "smsto", "market", "intent", "tg", "magnet", "geo",
    )

    private val LAUNCHABLE_SCHEMES = setOf(
        "mailto", "tel", "sms", "smsto", "market", "tg", "magnet", "geo",
    )

    fun isExternal(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme in EXTERNAL_SCHEMES) return true
        if (scheme.isNotEmpty() && scheme != "http" && scheme != "https") return true
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) return false
        return EXTERNAL_HOSTS.any { host == it || host.endsWith(".$it") }
    }

    fun canLaunchExternally(url: String): Boolean {
        val scheme = runCatching { Uri.parse(url).scheme }.getOrNull()?.lowercase().orEmpty()
        if (scheme == "http" || scheme == "https") return true
        return scheme in LAUNCHABLE_SCHEMES
    }

    fun openExternal(context: Context, url: String) {
        if (url.isBlank() || !canLaunchExternally(url)) return
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            }
        }
    }

    fun open(context: Context, url: String, openInApp: (String) -> Unit) {
        if (url.isBlank()) return
        if (isExternal(url)) openExternal(context, url) else openInApp(url)
    }
}

val LocalLinkOpener = staticCompositionLocalOf<(String) -> Unit> { {} }
