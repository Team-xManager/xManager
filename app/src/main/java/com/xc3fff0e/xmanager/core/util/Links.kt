package com.xc3fff0e.xmanager.core.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Decides where a tapped link goes.
 *
 * Plain web pages open inside xManager's own browser ([com.xc3fff0e.xmanager.feature.browser.WebScreen]),
 * so the user is never thrown out to Chrome for a changelog or a contributor
 * profile. Links that genuinely belong to another app — a Discord invite, a
 * Play Store listing, a mail or phone link — are handed to the system.
 */
object Links {

    /** Hosts that must leave the app: they need that app's own session or login. */
    private val EXTERNAL_HOSTS = listOf(
        "discord.gg",
        "discord.com",
        "discordapp.com",
        "discord.me",
        "play.google.com",
        "market.android.com",
        "t.me",
    )

    /** Schemes that only another app can handle. */
    private val EXTERNAL_SCHEMES = setOf(
        "mailto", "tel", "sms", "smsto", "market", "intent", "tg", "magnet", "geo",
    )

    /**
     * Schemes xManager is actually willing to hand to another app. `intent:` is
     * deliberately absent: a crafted link in that form can start any exported
     * activity with attacker-chosen extras, so it must never leave the app.
     */
    private val LAUNCHABLE_SCHEMES = setOf(
        "mailto", "tel", "sms", "smsto", "market", "tg", "magnet", "geo",
    )

    /** True when the link should be handed to the system instead of our WebView. */
    fun isExternal(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme in EXTERNAL_SCHEMES) return true
        if (scheme.isNotEmpty() && scheme != "http" && scheme != "https") return true
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) return false
        return EXTERNAL_HOSTS.any { host == it || host.endsWith(".$it") }
    }

    /** True when [url] may be handed to another app at all. */
    fun canLaunchExternally(url: String): Boolean {
        val scheme = runCatching { Uri.parse(url).scheme }.getOrNull()?.lowercase().orEmpty()
        if (scheme == "http" || scheme == "https") return true
        return scheme in LAUNCHABLE_SCHEMES
    }

    /**
     * Opens the link with whatever app the system picks. Only the schemes on
     * the allowlist are launched; anything else (an `intent:` URL, a `file:`
     * or `content:` link) is dropped instead of being handed to the system.
     */
    fun openExternal(context: Context, url: String) {
        if (url.isBlank() || !canLaunchExternally(url)) return
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            }
        }
    }

    /**
     * Routes a link: external targets go to the system, everything else to
     * [openInApp]. Used from places that hold a plain Context rather than a
     * composable.
     */
    fun open(context: Context, url: String, openInApp: (String) -> Unit) {
        if (url.isBlank()) return
        if (isExternal(url)) openExternal(context, url) else openInApp(url)
    }
}

/**
 * The host's "open this page inside the app" action. Screens read it instead of
 * calling `startActivity`, so every web link in the app lands in the same
 * in-app browser.
 */
val LocalLinkOpener = staticCompositionLocalOf<(String) -> Unit> { {} }
