package com.project.lol.webview

import android.net.Uri
import android.webkit.WebSettings
import android.webkit.WebView
import com.project.lol.util.Logger

/**
 * Chooses the browser identity (user agent) per Spotify page.
 *
 * The web player needs the desktop identity. On the login pages, though, a
 * desktop identity contradicts everything else the WebView reveals about itself
 * (Android, mobile, WebView version), and Spotify's bot check rejects such
 * logins with HTTP 400 ("not linked to an account"). So the login pages get the
 * WebView's own, consistent identity. Other hosts are left untouched.
 */
object LoginUa {
    private const val TAG = "wv"
    const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/150.0.0.0 Safari/537.36"

    private fun hostOf(url: String?): String? =
        runCatching { Uri.parse(url) }.getOrNull()?.host?.lowercase()

    private fun isLoginHost(host: String?): Boolean =
        host == "accounts.spotify.com" || host == "challenge.spotify.com"

    /**
     * Sets the identity [url] needs. Returns true if it had to change, so the
     * caller can (re)load the page with the new identity.
     */
    fun applyFor(view: WebView, url: String?): Boolean {
        val host = hostOf(url) ?: return false
        val want = when {
            isLoginHost(host) -> runCatching { WebSettings.getDefaultUserAgent(view.context) }.getOrNull() ?: return false
            host == "open.spotify.com" -> DESKTOP_UA
            else -> return false
        }
        if (view.settings.userAgentString == want) return false
        view.settings.userAgentString = want
        Logger.i(TAG, "browser identity for $host: " + if (want == DESKTOP_UA) "desktop" else "phone (login page)")
        return true
    }
}
