package com.example.alarmapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.alarmapp.data.AlarmDatabase
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val exceptionHandler = CoroutineExceptionHandler { _, error ->
            Log.e(TAG, "Failed to restore alarms after ${intent.action}.", error)
        }
        CoroutineScope(Dispatchers.IO + exceptionHandler).launch {
            try {
                if (!AlarmScheduler.canScheduleExactAlarms(context)) {
                    Log.w(TAG, "Exact alarm access is unavailable; saved alarms were not restored.")
                    return@launch
                }

                val alarms = AlarmDatabase.getInstance(context).alarmDao().getEnabledAlarms()
                alarms.forEach { alarm ->
                    try {
                        AlarmScheduler.schedule(context, alarm)
                    } catch (error: IllegalStateException) {
                        Log.e(TAG, "Could not restore alarm ${alarm.id}.", error)
                    } catch (error: SecurityException) {
                        Log.e(TAG, "Alarm access was revoked while restoring alarms.", error)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "AlarmRestoreReceiver"
    }
}
