package com.example.alarmapp

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log

object YouTubeLinkLauncher {
    fun open(context: Context, rawUrl: String): Boolean {
        val url = rawUrl.trim().let {
            if (it.startsWith("http://", ignoreCase = true) ||
                it.startsWith("https://", ignoreCase = true)
            ) {
                it
            } else {
                "https://$it"
            }
        }
        val uri = Uri.parse(url)
        val youtubeIntent = Intent(Intent.ACTION_VIEW, uri)
            .setPackage(YOUTUBE_PACKAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(youtubeIntent)
            return true
        } catch (_: ActivityNotFoundException) {
            return try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, uri)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                true
            } catch (error: ActivityNotFoundException) {
                Log.e(TAG, "No app can open the YouTube link.", error)
                false
            }
        }
    }

    private const val TAG = "YouTubeLinkLauncher"
    private const val YOUTUBE_PACKAGE = "com.google.android.youtube"
}
