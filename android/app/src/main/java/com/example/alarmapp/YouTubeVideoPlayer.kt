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
fun YouTubeVideoPlayer(
    videoId: String,
    modifier: Modifier = Modifier,
    reloadToken: Int = 0,
    onLoadError: () -> Unit,
) {
    val context = LocalContext.current
    val currentOnLoadError = rememberUpdatedState(onLoadError)
    val webView = remember(context) {
        WebView(context).apply {
            setBackgroundColor(ZalarmInk.toArgb())
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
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
                view.loadDataWithBaseURL(
                    "https://www.youtube.com/",
                    loopingPlayerHtml(videoId),
                    "text/html",
                    "UTF-8",
                    null,
                )
            }
        },
    )
}

private fun loopingPlayerHtml(videoId: String): String {
    val javascriptVideoId = JSONObject.quote(videoId)
    return """
        <!doctype html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
            <style>
                html, body, #player { width: 100%; height: 100%; margin: 0; padding: 0; }
                body { background: #171717; overflow: hidden; }
            </style>
        </head>
        <body>
            <div id="player"></div>
            <script>
                function onYouTubeIframeAPIReady() {
                    new YT.Player('player', {
                        width: '100%',
                        height: '100%',
                        videoId: $javascriptVideoId,
                        playerVars: {
                            autoplay: 1,
                            controls: 1,
                            loop: 1,
                            playlist: $javascriptVideoId,
                            playsinline: 1,
                            rel: 0,
                            origin: 'https://www.youtube.com'
                        },
                        events: {
                            onReady: function(event) { event.target.playVideo(); },
                            onStateChange: function(event) {
                                if (event.data === YT.PlayerState.ENDED) {
                                    event.target.seekTo(0);
                                    event.target.playVideo();
                                }
                            },
                            onError: function(event) {
                                window.location.replace(
                                    'https://m.youtube.com/watch?v=$videoId&autoplay=1&loop=1&playlist=$videoId'
                                );
                            }
                        }
                    });
                }
            </script>
            <script src="https://www.youtube.com/iframe_api"></script>
        </body>
        </html>
    """.trimIndent()
}

private val YOUTUBE_WEB_HOSTS = setOf(
    "youtube.com",
    "www.youtube.com",
    "m.youtube.com",
)
