package com.example.alarmapp

import java.net.URI
import java.net.URLDecoder
import java.net.URISyntaxException
import java.nio.charset.StandardCharsets
import java.util.Locale

object YouTubeVideoUrl {
    private val videoIdPattern = Regex("^[A-Za-z0-9_-]{11}$")
    private val supportedHosts = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "youtu.be",
    )

    fun extractVideoId(rawUrl: String): String? {
        val value = rawUrl.trim()
        if (value.isEmpty()) return null
        val normalized = if (
            value.startsWith("http://", ignoreCase = true) ||
            value.startsWith("https://", ignoreCase = true)
        ) {
            value
        } else {
            "https://$value"
        }

        val uri = try {
            URI(normalized)
        } catch (_: URISyntaxException) {
            return null
        }
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        if (uri.scheme?.lowercase(Locale.ROOT) !in setOf("http", "https") ||
            host !in supportedHosts
        ) {
            return null
        }

        val segments = uri.path.orEmpty().split('/').filter(String::isNotEmpty)
        val candidate = when {
            host == "youtu.be" -> segments.firstOrNull()
            segments.firstOrNull() == "watch" ->
                queryParameter(uri, "v")
            segments.firstOrNull() in setOf("shorts", "embed", "live") ->
                segments.getOrNull(1)
            else -> null
        }
        return candidate?.takeIf(videoIdPattern::matches)
    }

    private fun queryParameter(uri: URI, name: String): String? =
        uri.rawQuery
            ?.split('&')
            ?.firstNotNullOfOrNull { parameter ->
                val parts = parameter.split('=', limit = 2)
                try {
                    if (URLDecoder.decode(parts[0], StandardCharsets.UTF_8) == name) {
                        URLDecoder.decode(parts.getOrElse(1) { "" }, StandardCharsets.UTF_8)
                    } else {
                        null
                    }
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
}
