package com.example.alarmapp

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.time.LocalTime
import java.util.Locale

class AlarmRingingActivity : ComponentActivity() {
    private var deviceUnlocked by mutableStateOf(false)
    private var alarmId: Int = 0
    private var youtubeUrl: String = ""
    private var userPresentReceiverRegistered = false

    private val userPresentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_USER_PRESENT) {
                deviceUnlocked = true
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        alarmId = intent.getIntExtra(EXTRA_ALARM_ID, 0)
        youtubeUrl = intent.getStringExtra(EXTRA_YOUTUBE_URL).orEmpty()
        updateDeviceLockState()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            AlarmTheme {
                AlarmRingingScreen(
                    alarmId = alarmId,
                    youtubeUrl = youtubeUrl,
                    deviceUnlocked = deviceUnlocked,
                    onSnooze = { performAction(alarmId, AlarmActionReceiver.ACTION_SNOOZE) },
                    onDismiss = { performAction(alarmId, AlarmActionReceiver.ACTION_DISMISS) },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (!userPresentReceiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                userPresentReceiver,
                IntentFilter(Intent.ACTION_USER_PRESENT),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            userPresentReceiverRegistered = true
        }
        updateDeviceLockState()
    }

    override fun onResume() {
        super.onResume()
        updateDeviceLockState()
    }

    override fun onStop() {
        if (userPresentReceiverRegistered) {
            unregisterReceiver(userPresentReceiver)
            userPresentReceiverRegistered = false
        }
        super.onStop()
    }

    private fun updateDeviceLockState() {
        deviceUnlocked = !getSystemService(KeyguardManager::class.java).isKeyguardLocked
    }

    private fun performAction(alarmId: Int, action: String) {
        sendBroadcast(
            Intent(this, AlarmActionReceiver::class.java)
                .setAction(action)
                .putExtra(EXTRA_ALARM_ID, alarmId),
        )
        finish()
    }

    companion object {
        const val EXTRA_ALARM_ID = "com.example.alarmapp.ALARM_ID"
        const val EXTRA_YOUTUBE_URL = "com.example.alarmapp.YOUTUBE_URL"
    }
}

@Composable
private fun AlarmRingingScreen(
    alarmId: Int,
    youtubeUrl: String,
    deviceUnlocked: Boolean,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit,
) {
    var playerLoadFailed by remember(alarmId, youtubeUrl) { mutableStateOf(false) }
    var playerReloadToken by remember(alarmId, youtubeUrl) { mutableStateOf(0) }
    val videoId = remember(youtubeUrl) {
        YouTubeVideoUrl.extractVideoId(youtubeUrl)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF171226), Color(0xFF39254F), Color(0xFF171226)),
                ),
            )
            .safeDrawingPadding()
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                if (youtubeUrl.isBlank()) "RISE & SHINE ✨" else "YOUR VIDEO IS LOADING 📺",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
            )
            Spacer(Modifier.height(20.dp))
            val now = LocalTime.now()
            Text(
                String.format(Locale.getDefault(), "%02d:%02d", now.hour, now.minute),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 76.sp,
                fontWeight = FontWeight.Black,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                when {
                    playerLoadFailed -> "The player couldn’t load. Check your connection and try again."
                    youtubeUrl.isBlank() -> "A new day is waiting for you."
                    !deviceUnlocked -> "Your alarm sound is on. Unlock your phone to play the video."
                    videoId == null -> "This isn’t a supported YouTube video link."
                    else ->
                        "Autoplay is requested. YouTube may still require a tap, sign-in, or age/region access."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(36.dp))

            Button(
                onClick = onSnooze,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text("SNOOZE · 10 MIN")
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Text("I’M UP · DISMISS")
            }

            if (deviceUnlocked && videoId != null) {
                Spacer(Modifier.height(24.dp))
                YouTubeWatchPage(
                    videoId = videoId,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    reloadToken = playerReloadToken,
                    onLoadError = { playerLoadFailed = true },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "⚠️ YouTube may still require a tap, sign-in, or age/region access for some videos.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (playerLoadFailed) {
                    TextButton(onClick = {
                        playerLoadFailed = false
                        playerReloadToken++
                    }) {
                        Text("RETRY VIDEO")
                    }
                }
            }
        }
    }
}
