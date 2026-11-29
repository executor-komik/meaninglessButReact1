package com.example.alarmapp

import android.app.KeyguardManager
import android.app.NotificationManager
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
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsControllerCompat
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
                stopVideoAlarmNotification()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        alarmId = intent.getIntExtra(EXTRA_ALARM_ID, 0)
        youtubeUrl = intent.getStringExtra(EXTRA_YOUTUBE_URL).orEmpty()
        registerUserPresentReceiver()
        updateDeviceLockState()
        if (intent.action == ACTION_OPEN_FROM_NOTIFICATION && deviceUnlocked) {
            stopVideoAlarmNotification()
        }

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
        styleSystemBars()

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
        updateDeviceLockState()
    }

    override fun onResume() {
        super.onResume()
        updateDeviceLockState()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (
            intent.action == ACTION_OPEN_FROM_NOTIFICATION &&
            !getSystemService(KeyguardManager::class.java).isKeyguardLocked
        ) {
            deviceUnlocked = true
            stopVideoAlarmNotification()
        }
    }

    override fun onDestroy() {
        if (userPresentReceiverRegistered) {
            unregisterReceiver(userPresentReceiver)
            userPresentReceiverRegistered = false
        }
        super.onDestroy()
    }

    private fun registerUserPresentReceiver() {
        if (!userPresentReceiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                userPresentReceiver,
                IntentFilter(Intent.ACTION_USER_PRESENT),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            userPresentReceiverRegistered = true
        }
    }

    private fun updateDeviceLockState() {
        deviceUnlocked = !getSystemService(KeyguardManager::class.java).isKeyguardLocked
    }

    private fun stopVideoAlarmNotification() {
        if (alarmId != 0 && YouTubeVideoUrl.extractVideoId(youtubeUrl) != null) {
            getSystemService(NotificationManager::class.java).cancel(alarmId)
        }
    }

    private fun performAction(alarmId: Int, action: String) {
        sendBroadcast(
            Intent(this, AlarmActionReceiver::class.java)
                .setAction(action)
                .putExtra(EXTRA_ALARM_ID, alarmId),
        )
        finish()
    }

    @Suppress("DEPRECATION")
    private fun styleSystemBars() {
        window.statusBarColor = ZalarmPaper.toArgb()
        window.navigationBarColor = ZalarmPaper.toArgb()
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
    }

    companion object {
        const val EXTRA_ALARM_ID = "com.example.alarmapp.ALARM_ID"
        const val EXTRA_YOUTUBE_URL = "com.example.alarmapp.YOUTUBE_URL"
        const val ACTION_OPEN_FROM_NOTIFICATION =
            "com.example.alarmapp.action.OPEN_FROM_NOTIFICATION"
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
            .background(ZalarmPaper)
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
                if (youtubeUrl.isBlank()) "ZALARM" else "VIDEO ALARM",
                color = ZalarmInk,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
            )
            Spacer(Modifier.height(20.dp))
            val now = LocalTime.now()
            Box(
                modifier = Modifier
                    .background(ZalarmYellow, RoundedCornerShape(4.dp))
                    .border(3.dp, ZalarmInk, RoundedCornerShape(4.dp))
                    .padding(horizontal = 24.dp, vertical = 8.dp),
            ) {
                Text(
                    String.format(Locale.getDefault(), "%02d:%02d", now.hour, now.minute),
                    color = ZalarmInk,
                    fontSize = 76.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                when {
                    playerLoadFailed -> "The player couldn’t load. Check your connection and try again."
                    youtubeUrl.isBlank() -> "A new day is waiting for you."
                    !deviceUnlocked -> "Your alarm sound is on. Unlock your phone to play the video."
                    videoId == null -> "This isn’t a supported YouTube video link."
                    else ->
                        "Autoplay and looping are requested. YouTube may still require a tap, sign-in, or age/region access."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(36.dp))

            Button(
                onClick = onSnooze,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ZalarmYellow,
                    contentColor = ZalarmInk,
                ),
                modifier = Modifier.border(2.dp, ZalarmInk, RoundedCornerShape(4.dp)),
            ) {
                Text("SNOOZE 10 MIN", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ZalarmPaper,
                    contentColor = ZalarmInk,
                ),
                modifier = Modifier.border(2.dp, ZalarmInk, RoundedCornerShape(4.dp)),
            ) {
                Text("DISMISS", fontWeight = FontWeight.Bold)
            }

            if (deviceUnlocked && videoId != null) {
                Spacer(Modifier.height(24.dp))
                YouTubeVideoPlayer(
                    videoId = videoId,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    reloadToken = playerReloadToken,
                    onLoadError = { playerLoadFailed = true },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "If embedding is blocked, the watch page opens instead and may not loop.",
                    color = ZalarmInk,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall,
                )
                if (playerLoadFailed) {
                    TextButton(
                        onClick = {
                            playerLoadFailed = false
                            playerReloadToken++
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = ZalarmInk),
                    ) {
                        Text("RETRY VIDEO")
                    }
                }
            }
        }
    }
}
