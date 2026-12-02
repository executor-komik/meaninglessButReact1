package com.example.alarmapp

import org.junit.Assert.assertEquals
import org.junit.Test

class AlarmSchedulerTest {
    @Test
    fun snoozeTriggerIsTenMinutesAfterTheRequestedTime() {
        val nowMillis = 1_800_000_000_000L

        assertEquals(
            nowMillis + 10 * 60 * 1000,
            AlarmScheduler.snoozeTriggerMillis(nowMillis),
        )
    }
}
