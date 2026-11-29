package com.example.alarmapp

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.example.alarmapp.data.AlarmEntity
import java.time.LocalDateTime
import java.time.ZoneId

object AlarmScheduler {
    private const val EXTRA_ALARM_ID = "com.example.alarmapp.ALARM_ID"
    private const val SNOOZE_MINUTES = 10L

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()
    }

    fun schedule(context: Context, alarm: AlarmEntity) {
        check(canScheduleExactAlarms(context)) {
            "Allow Alarms & reminders access to schedule this alarm."
        }

        scheduleAt(context, alarm, nextDailyTriggerMillis(alarm))
    }

    fun scheduleSnooze(context: Context, alarm: AlarmEntity) {
        check(canScheduleExactAlarms(context)) {
            "Allow Alarms & reminders access to snooze this alarm."
        }
        val triggerAtMillis = System.currentTimeMillis() + SNOOZE_MINUTES * 60 * 1000
        scheduleAt(context, alarm, triggerAtMillis)
    }

    private fun scheduleAt(context: Context, alarm: AlarmEntity, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent(context, alarm),
        )
    }

    private fun nextDailyTriggerMillis(alarm: AlarmEntity): Long {
        val now = LocalDateTime.now()
        var nextAlarm = now.withHour(alarm.hour).withMinute(alarm.minute).withSecond(0).withNano(0)
        if (!nextAlarm.isAfter(now)) {
            nextAlarm = nextAlarm.plusDays(1)
        }
        return nextAlarm.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    fun cancel(context: Context, alarm: AlarmEntity) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val pendingIntent = pendingIntent(context, alarm)
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    internal fun alarmIdFromIntent(intent: Intent): Int =
        intent.getIntExtra(EXTRA_ALARM_ID, 0)

    internal fun pendingIntent(context: Context, alarm: AlarmEntity): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "com.example.alarmapp.ALARM_TRIGGERED"
            data = Uri.parse("alarm://${alarm.id}")
            putExtra(EXTRA_ALARM_ID, alarm.id)
        }
        return PendingIntent.getBroadcast(
            context,
            alarm.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
