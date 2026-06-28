package com.example.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserWebView(
    tab: TabState,
    viewModel: BrowserViewModel,
    onWebViewCreated: (Long, WebView) -> Unit,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )
                
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    builtInZoomControls = true
                    displayZoomControls = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    cacheMode = WebSettings.LOAD_DEFAULT
                }

                val originalUserAgent = settings.userAgentString

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        return false
                    }

                    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        viewModel.handlePageStarted(tab.id, url)
                        viewModel.updateNavigationState(tab.id, view.canGoBack(), view.canGoForward())
                    }

                    override fun onPageFinished(view: WebView, url: String) {
                        super.onPageFinished(view, url)
                        viewModel.handlePageFinished(tab.id, url, view.title ?: "")
                        viewModel.updateNavigationState(tab.id, view.canGoBack(), view.canGoForward())

                        // Extract Page Source for DevTools
                        view.evaluateJavascript(
                            "(function() { return document.documentElement.outerHTML; })();"
                        ) { html ->
                            viewModel.setPageSource(cleanJavascriptString(html))
                        }

                        // Extract Cookies
                        val cookieManager = android.webkit.CookieManager.getInstance()
                        val cookiesStr = cookieManager.getCookie(url) ?: ""
                        val cookiesMap = cookiesStr.split(";").associate {
                            val parts = it.split("=")
                            val key = parts.getOrNull(0)?.trim() ?: ""
                            val value = parts.getOrNull(1)?.trim() ?: ""
                            key to value
                        }.filterKeys { it.isNotEmpty() }
                        viewModel.setCookies(cookiesMap)
                    }

                    override fun shouldInterceptRequest(
                        view: WebView,
                        request: WebResourceRequest
                    ): WebResourceResponse? {
                        val url = request.url.toString()
                        if (viewModel.isAdBlockerEnabled.value && AdBlocker.isAdRequest(url)) {
                            viewModel.incrementAdsBlocked(tab.id)
                            return WebResourceResponse(
                                "text/plain",
                                "UTF-8",
                                ByteArrayInputStream(ByteArray(0))
                            )
                        }
                        return super.shouldInterceptRequest(view, request)
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView, newProgress: Int) {
                        super.onProgressChanged(view, newProgress)
                        viewModel.updateTabProgress(tab.id, newProgress, newProgress < 100)
                        viewModel.updateNavigationState(tab.id, view.canGoBack(), view.canGoForward())
                    }

                    override fun onReceivedTitle(view: WebView, title: String) {
                        super.onReceivedTitle(view, title)
                        viewModel.updateTabState(tab.id) { it.copy(title = title.ifBlank { tab.url }) }
                    }

                    override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage?): Boolean {
                        consoleMessage?.let {
                            viewModel.addConsoleLog(it.sourceId() ?: "JS", "${it.message()} (Line ${it.lineNumber()})")
                        }
                        return super.onConsoleMessage(consoleMessage)
                    }
                }

                // Apply initial user agent mode
                if (tab.isDesktopMode) {
                    settings.userAgentString = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
                } else {
                    settings.userAgentString = originalUserAgent
                }

                onWebViewCreated(tab.id, this)

                if (tab.url != "orbit://home") {
                    loadUrl(tab.url)
                }
            }
        },
        update = { webView ->
            // Update User Agent dynamically
            val desktopUA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
            val currentUA = webView.settings.userAgentString
            if (tab.isDesktopMode && currentUA != desktopUA) {
                webView.settings.userAgentString = desktopUA
                webView.reload()
            } else if (!tab.isDesktopMode && currentUA == desktopUA) {
                // Reset to standard mobile
                webView.settings.userAgentString = null // clears override
                webView.reload()
            }

            // Update WebView URL if changed externally
            val webViewUrl = webView.url ?: ""
            if (tab.url != "orbit://home" && tab.url != webViewUrl && !tab.isLoading) {
                webView.loadUrl(tab.url)
            }
        },
        modifier = modifier.fillMaxSize()
    )
}

/**
 * Utility to unescape escaped JSON strings returned from JS evaluations
 */
fun cleanJavascriptString(raw: String?): String {
    if (raw == null) return ""
    var text = raw.trim()
    if (text.startsWith("\"") && text.endsWith("\"") && text.length >= 2) {
        text = text.substring(1, text.length - 1)
    }
    return text
        .replace("\\\\", "\\")
        .replace("\\n", "\n")
        .replace("\\t", "\t")
        .replace("\\\"", "\"")
}
