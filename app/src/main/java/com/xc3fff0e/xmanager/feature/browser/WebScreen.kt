package com.xc3fff0e.xmanager.feature.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.util.Links

/**
 * A page opened inside xManager rather than in the system browser.
 *
 * The app has no reason to hand the user off to Chrome for a changelog or a
 * contributor profile, so every plain web link lands here. Only links that
 * genuinely belong to another app (Discord, mail, a Play Store listing) are
 * passed to the system — see [com.xc3fff0e.xmanager.navigation.Links].
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebScreen(
    url: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var progress by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var webView by remember { mutableStateOf<WebView?>(null) }

    // Back walks the page history first, then leaves the screen — the same
    // order every browser uses.
    BackHandler(enabled = true) {
        val view = webView
        if (view != null && view.canGoBack()) view.goBack() else onBack()
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.let { view ->
                view.stopLoading()
                view.loadUrl("about:blank")
                view.destroy()
            }
            webView = null
        }
    }

    // The app draws edge to edge, and this overlay lives outside the tab
    // Scaffold, so nothing insets it: without this the toolbar would sit
    // underneath the status bar and the page under the gesture bar.
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
                Text(
                    text = title.ifBlank { hostOf(url) },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp),
                )
                IconButton(
                    onClick = { webView?.reload() },
                    enabled = !loading,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.action_refresh),
                    )
                }
                IconButton(
                    onClick = { openInSystemBrowser(context, webView?.url ?: url) },
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenInNew,
                        contentDescription = stringResource(R.string.sheet_open_browser),
                    )
                }
            }

            // A thin emerald bar that tracks the page as it loads, so the
            // screen never sits still while the network works.
            if (loading) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }

            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.setSupportZoom(false)
                            settings.builtInZoomControls = false
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            // The page is third-party content, so it gets the
                            // same limits a locked-down browser would apply:
                            // no file access, no mixed http content, no saved
                            // passwords, and Safe Browsing left switched on.
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            // setSafeBrowsingEnabled only exists from Android 8.0,
                            // and xManager supports 7.0, so it is guarded.
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                settings.safeBrowsingEnabled = true
                            }
                            settings.setSaveFormData(false)
                            settings.setGeolocationEnabled(false)
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(
                                    view: WebView?,
                                    url: String?,
                                    favicon: Bitmap?,
                                ) {
                                    loading = true
                                    failed = false
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    loading = false
                                    title = view?.title.orEmpty()
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val target = request?.url?.toString() ?: return false
                                    val scheme = runCatching { request?.url?.scheme }
                                        .getOrNull()
                                        .orEmpty()
                                        .lowercase()
                                    // http(s) stays in the WebView. Anything else
                                    // (tg:, mailto:, market:) belongs to another app, so
                                    // hand it over only when its scheme is on the
                                    // allowlist: an `intent:` or `file:` link is
                                    // dropped instead of being launched.
                                    if (scheme == "http" || scheme == "https") return false
                                    if (Links.canLaunchExternally(target)) {
                                        Links.openExternal(context, target)
                                    }
                                    return true
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        loading = false
                                        failed = true
                                    }
                                }
                            }
                            loadUrl(url)
                            webView = this
                        }
                    },
                )

                if (failed) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.browser_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = {
                                failed = false
                                loading = true
                                webView?.reload()
                            },
                            modifier = Modifier.padding(top = 8.dp),
                        ) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                } else if (loading && progress == 0) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 3.dp,
                        )
                    }
                }
            }
        }
    }
}

/** The host shown in the title bar before the page reports its own title. */
private fun hostOf(url: String): String = runCatching {
    Uri.parse(url).host.orEmpty().removePrefix("www.")
}.getOrNull().orEmpty().ifBlank { url }

private fun openInSystemBrowser(context: android.content.Context, url: String) {
    Links.openExternal(context, url)
}
