package com.example.alarmapp

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.alarmapp.data.AlarmDatabase
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getIntExtra(AlarmRingingActivity.EXTRA_ALARM_ID, 0)
        if (alarmId == 0) {
            Log.e(TAG, "Received alarm action without a valid alarm id.")
            return
        }

        val pendingResult = goAsync()
        val exceptionHandler = CoroutineExceptionHandler { _, error ->
            Log.e(TAG, "Failed to handle alarm action for alarm $alarmId.", error)
        }
        CoroutineScope(Dispatchers.IO + exceptionHandler).launch {
            try {
                when (intent.action) {
                    ACTION_SNOOZE -> {
                        val alarm = AlarmDatabase.getInstance(context)
                            .alarmDao()
                            .getAlarmById(alarmId)
                        if (alarm?.isEnabled == true) {
                            AlarmScheduler.scheduleSnooze(context, alarm)
                        }
                        cancelNotification(context, alarmId)
                    }

                    ACTION_DISMISS -> cancelNotification(context, alarmId)
                    else -> Log.e(TAG, "Received an unknown alarm action.")
                }
            } catch (error: IllegalStateException) {
                Log.e(TAG, "Could not snooze alarm $alarmId.", error)
            } catch (error: SecurityException) {
                Log.e(TAG, "Alarm access is missing for alarm $alarmId.", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun cancelNotification(context: Context, alarmId: Int) {
        context.getSystemService(NotificationManager::class.java).cancel(alarmId)
    }

    companion object {
        const val ACTION_SNOOZE = "com.example.alarmapp.action.SNOOZE"
        const val ACTION_DISMISS = "com.example.alarmapp.action.DISMISS"
        private const val TAG = "AlarmActionReceiver"
    }
}
