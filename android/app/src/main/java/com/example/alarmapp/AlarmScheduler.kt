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
    private const val EXTRA_IS_SNOOZE = "com.example.alarmapp.IS_SNOOZE"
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

        cancelPendingIntent(context, alarm, isSnooze = true)
        scheduleAt(context, alarm, nextDailyTriggerMillis(alarm), isSnooze = false)
    }

    fun scheduleSnooze(context: Context, alarm: AlarmEntity) {
        check(canScheduleExactAlarms(context)) {
            "Allow Alarms & reminders access to snooze this alarm."
        }
        val triggerAtMillis = snoozeTriggerMillis(System.currentTimeMillis())
        scheduleAt(context, alarm, triggerAtMillis, isSnooze = true)
    }

    private fun scheduleAt(
        context: Context,
        alarm: AlarmEntity,
        triggerAtMillis: Long,
        isSnooze: Boolean,
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent(context, alarm, isSnooze),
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
        cancelPendingIntent(context, alarm, isSnooze = false)
        cancelPendingIntent(context, alarm, isSnooze = true)
    }

    internal fun alarmIdFromIntent(intent: Intent): Int =
        intent.getIntExtra(EXTRA_ALARM_ID, 0)

    internal fun isSnoozeIntent(intent: Intent): Boolean =
        intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)

    internal fun snoozeTriggerMillis(nowMillis: Long): Long =
        nowMillis + SNOOZE_MINUTES * 60 * 1000

    private fun cancelPendingIntent(context: Context, alarm: AlarmEntity, isSnooze: Boolean) {
        val pendingIntent = pendingIntent(context, alarm, isSnooze)
        context.getSystemService(AlarmManager::class.java).cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun pendingIntent(
        context: Context,
        alarm: AlarmEntity,
        isSnooze: Boolean,
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = if (isSnooze) ACTION_SNOOZE_TRIGGERED else ACTION_ALARM_TRIGGERED
            data = Uri.parse("${if (isSnooze) "alarm-snooze" else "alarm"}://${alarm.id}")
            putExtra(EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_IS_SNOOZE, isSnooze)
        }
        return PendingIntent.getBroadcast(
            context,
            alarm.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private const val ACTION_ALARM_TRIGGERED = "com.example.alarmapp.ALARM_TRIGGERED"
    private const val ACTION_SNOOZE_TRIGGERED = "com.example.alarmapp.SNOOZE_TRIGGERED"
}
