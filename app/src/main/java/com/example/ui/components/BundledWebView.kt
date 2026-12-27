package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.engine.WebAutoBundler
import com.example.model.ZipProject
import java.io.ByteArrayInputStream

/**
 * Renders the user's extracted web project inside a real Android WebView.
 * Intercepts relative asset requests against the in-memory ZIP file map so CSS, JS,
 * images, SVGs, fonts, and dynamic fetches resolve cleanly with zero broken paths.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BundledWebView(
    project: ZipProject,
    reloadKey: Int,
    modifier: Modifier = Modifier
) {
    val lastKeyHolder = remember { intArrayOf(-1) }
    val lastProjectHolder = remember { arrayOf<ZipProject?>(null) }

    val webViewRef = remember { arrayOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef[0]?.apply {
                stopLoading()
                destroy()
            }
            webViewRef[0] = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                webViewRef[0] = this
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    databaseEnabled = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    builtInZoomControls = false
                    displayZoomControls = false
                    textZoom = 100
                }
                setBackgroundColor(android.graphics.Color.parseColor("#080D17"))
                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean = true
                }
            }
        },
        update = { webView ->
            webView.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val uri = request?.url ?: return null
                    if (uri.host != WebAutoBundler.PREVIEW_HOST) return null

                    val requestedPath = uri.path?.removePrefix("/").orEmpty()
                    val resolved = if (requestedPath.isEmpty() || requestedPath == project.entryPath) {
                        project.files[project.entryPath]
                    } else {
                        WebAutoBundler.resolveFile(project.files, project.entryPath, requestedPath)
                    } ?: return WebResourceResponse(
                        "text/plain",
                        "UTF-8",
                        404,
                        "Not Found",
                        mapOf("Access-Control-Allow-Origin" to "*"),
                        ByteArrayInputStream("Asset not found: $requestedPath".toByteArray())
                    )

                    val encoding = if (resolved.mimeType.startsWith("text/") ||
                        resolved.mimeType == "application/javascript" ||
                        resolved.mimeType == "application/json" ||
                        resolved.mimeType == "image/svg+xml"
                    ) {
                        "UTF-8"
                    } else {
                        null
                    }

                    return WebResourceResponse(
                        resolved.mimeType,
                        encoding,
                        200,
                        "OK",
                        mapOf(
                            "Access-Control-Allow-Origin" to "*",
                            "Cache-Control" to "no-store"
                        ),
                        ByteArrayInputStream(resolved.bytes)
                    )
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return false
                    return uri.host != WebAutoBundler.PREVIEW_HOST &&
                        uri.scheme != "data" && uri.scheme != "blob"
                }
            }

            if (lastKeyHolder[0] != reloadKey || lastProjectHolder[0] !== project) {
                lastKeyHolder[0] = reloadKey
                lastProjectHolder[0] = project
                webView.loadUrl("${WebAutoBundler.PREVIEW_BASE_URL}${project.entryPath}")
            }
        }
    )
}
