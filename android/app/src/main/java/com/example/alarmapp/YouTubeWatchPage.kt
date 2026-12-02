package com.example.alarmapp

import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import java.util.Locale

@Composable
fun YouTubeWatchPage(
    videoId: String,
    modifier: Modifier = Modifier,
    reloadToken: Int = 0,
    onLoadError: () -> Unit,
) {
    val context = LocalContext.current
    val currentOnLoadError = rememberUpdatedState(onLoadError)
    val webView = remember(context) {
        WebView(context).apply {
            setBackgroundColor(GenzInk.toArgb())
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = true
                allowFileAccess = false
                allowContentAccess = false
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
            }
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                ): Boolean {
                    val scheme = request.url.scheme?.lowercase(Locale.ROOT)
                    if (scheme !in setOf("http", "https")) return true
                    if (!request.isForMainFrame) return false
                    val host = request.url.host?.lowercase(Locale.ROOT)
                    return host !in YOUTUBE_WEB_HOSTS
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError,
                ) {
                    if (request.isForMainFrame) {
                        currentOnLoadError.value()
                    }
                }
            }
        }
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    AndroidView(
        factory = { webView },
        modifier = modifier,
        update = { view ->
            val loadKey = "$videoId:$reloadToken"
            if (view.tag != loadKey) {
                view.tag = loadKey
                view.loadUrl("https://m.youtube.com/watch?v=$videoId")
            }
        },
    )
}

private val YOUTUBE_WEB_HOSTS = setOf(
    "youtube.com",
    "www.youtube.com",
    "m.youtube.com",
)
