package com.example.alarmapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.example.alarmapp.data.AlarmDatabase
import com.example.alarmapp.data.AlarmEntity
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = AlarmScheduler.alarmIdFromIntent(intent)
        if (alarmId == 0) {
            Log.e(TAG, "Received alarm broadcast without a valid alarm id.")
            return
        }
        val deviceLocked = context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        val isSnooze = AlarmScheduler.isSnoozeIntent(intent)
        val appIsVisible = ProcessLifecycleOwner.get()
            .lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

        val pendingResult = goAsync()
        val exceptionHandler = CoroutineExceptionHandler { _, error ->
            Log.e(TAG, "Failed while handling alarm $alarmId.", error)
        }
        CoroutineScope(Dispatchers.IO + exceptionHandler).launch {
            try {
                val alarm = AlarmDatabase.getInstance(context).alarmDao().getAlarmById(alarmId)
                if (alarm != null && alarm.isEnabled) {
                    if (!isSnooze) {
                        try {
                            AlarmScheduler.schedule(context, alarm)
                        } catch (error: IllegalStateException) {
                            Log.e(TAG, "Could not schedule the next occurrence of alarm $alarmId.", error)
                        } catch (error: SecurityException) {
                            Log.e(TAG, "Exact alarm access was revoked for alarm $alarmId.", error)
                        }
                    } else {
                        Log.i(TAG, "Snoozed alarm $alarmId fired.")
                    }

                    try {
                        showAlarmNotification(context, alarm, appIsVisible, deviceLocked)
                    } catch (error: SecurityException) {
                        Log.e(TAG, "Notification permission is missing for alarm $alarmId.", error)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showAlarmNotification(
        context: Context,
        alarm: AlarmEntity,
        appIsVisible: Boolean,
        deviceLocked: Boolean,
    ) {
        val hasYouTubeLink = YouTubeVideoUrl.extractVideoId(alarm.youtubeUrl) != null
        val playAlarmSound = !hasYouTubeLink || deviceLocked
        val channelId = if (playAlarmSound) SOUND_CHANNEL_ID else LINK_CHANNEL_ID
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        val sound = if (playAlarmSound) {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        } else {
            null
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                if (playAlarmSound) "Sound alarms" else "Link alarms",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = if (playAlarmSound) {
                    "Sound and vibration for alarms without a link"
                } else {
                    "Opens your saved link quietly when an alarm goes off"
                }
                enableVibration(playAlarmSound)
                if (playAlarmSound) {
                    vibrationPattern = longArrayOf(0, 500, 300, 500)
                    setSound(
                        sound,
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                } else {
                    setSound(null, null)
                }
            }
            notificationManager.createNotificationChannel(channel)
        }

        val ringIntent = Intent(context, AlarmRingingActivity::class.java).apply {
            action = ACTION_SHOW_RINGING
            data = Uri.parse("alarm-ring://${alarm.id}")
            putExtra(AlarmRingingActivity.EXTRA_ALARM_ID, alarm.id)
            putExtra(AlarmRingingActivity.EXTRA_YOUTUBE_URL, alarm.youtubeUrl)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val ringPendingIntent = PendingIntent.getActivity(
            context,
            alarm.id,
            ringIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val openIntent = Intent(context, AlarmRingingActivity::class.java).apply {
            action = AlarmRingingActivity.ACTION_OPEN_FROM_NOTIFICATION
            data = Uri.parse("alarm-open://${alarm.id}")
            putExtra(AlarmRingingActivity.EXTRA_ALARM_ID, alarm.id)
            putExtra(AlarmRingingActivity.EXTRA_YOUTUBE_URL, alarm.youtubeUrl)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            alarm.id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(
                if (hasYouTubeLink && !deviceLocked) "Video alarm" else "Zalarm alarm",
            )
            .setContentText(
                when {
                    hasYouTubeLink && deviceLocked ->
                        "Alarm sound is on. Unlock to play your video in Zalarm."
                    hasYouTubeLink -> "Tap to watch your video in Zalarm."
                    else -> "Your alarm is ringing."
                },
            )
            .setContentIntent(contentPendingIntent)
            .setFullScreenIntent(ringPendingIntent, true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_lock_idle_alarm,
                "Snooze 10 min",
                actionPendingIntent(context, alarm.id, AlarmActionReceiver.ACTION_SNOOZE, "snooze"),
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Dismiss",
                actionPendingIntent(context, alarm.id, AlarmActionReceiver.ACTION_DISMISS, "dismiss"),
            )
            .build()
        try {
            notificationManager.notify(alarm.id, notification)
        } catch (error: SecurityException) {
            if (!appIsVisible) throw error
            Log.e(TAG, "Notification permission is missing while the app is visible.", error)
        }
        if (appIsVisible) {
            try {
                context.startActivity(ringIntent)
            } catch (error: SecurityException) {
                Log.w(TAG, "Activity launch was deferred to the alarm notification.", error)
            }
        }
    }

    private fun actionPendingIntent(
        context: Context,
        alarmId: Int,
        action: String,
        actionName: String,
    ): PendingIntent {
        val intent = Intent(context, AlarmActionReceiver::class.java).apply {
            this.action = action
            data = Uri.parse("alarm-action://$alarmId/$actionName")
            putExtra(AlarmRingingActivity.EXTRA_ALARM_ID, alarmId)
        }
        return PendingIntent.getBroadcast(
            context,
            alarmId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val TAG = "AlarmReceiver"
        private const val ACTION_SHOW_RINGING = "com.example.alarmapp.action.SHOW_RINGING"
        private const val LINK_CHANNEL_ID = "link_alarms"
        private const val SOUND_CHANNEL_ID = "sound_alarms"
    }
}
