package com.example.alarmapp

import android.content.Intent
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalTime
import java.util.Locale

class AlarmRingingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

        val alarmId = intent.getIntExtra(EXTRA_ALARM_ID, 0)
        val youtubeUrl = intent.getStringExtra(EXTRA_YOUTUBE_URL).orEmpty()
        setContent {
            AlarmTheme {
                AlarmRingingScreen(
                    alarmId = alarmId,
                    youtubeUrl = youtubeUrl,
                    onSnooze = { performAction(alarmId, AlarmActionReceiver.ACTION_SNOOZE) },
                    onDismiss = { performAction(alarmId, AlarmActionReceiver.ACTION_DISMISS) },
                )
            }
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

    companion object {
        const val EXTRA_ALARM_ID = "com.example.alarmapp.ALARM_ID"
        const val EXTRA_YOUTUBE_URL = "com.example.alarmapp.YOUTUBE_URL"
    }
}

@Composable
private fun AlarmRingingScreen(
    alarmId: Int,
    youtubeUrl: String,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var launchFailed by remember { mutableStateOf(false) }

    LaunchedEffect(alarmId, youtubeUrl) {
        if (youtubeUrl.isNotBlank()) {
            launchFailed = !YouTubeLinkLauncher.open(context, youtubeUrl)
        }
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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                if (youtubeUrl.isBlank()) "RISE & SHINE ✨" else "YOUR LINK IS LIVE 🎧",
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
                if (launchFailed) {
                    "Couldn’t open that link. Try again or snooze."
                } else if (youtubeUrl.isNotBlank()) {
                    "YouTube should be open. Come back here to snooze or dismiss."
                } else {
                    "A new day is waiting for you."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(36.dp))

            if (youtubeUrl.isNotBlank()) {
                Button(
                    onClick = {
                        launchFailed = !YouTubeLinkLauncher.open(context, youtubeUrl)
                    },
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                    ),
                ) {
                    Text("OPEN THE LINK AGAIN")
                }
                Spacer(Modifier.height(12.dp))
            }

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
        }
    }
}
