package dev.pranav.reef.util

import dev.pranav.reef.accessibility.AppTimerUsage
import dev.pranav.reef.accessibility.remainingAppTimerAllowanceMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppTimerAllowanceTest {
    @Test
    fun noEnforcedTimerHasNoAllowance() {
        assertNull(remainingAppTimerAllowanceMs(routine = null, daily = null))
    }

    @Test
    fun oneEnforcedTimerGivesItsRemainingTime() {
        val timer = AppTimerUsage(limitMs = 120_000L, usageMs = 90_000L)

        assertEquals(30_000L, remainingAppTimerAllowanceMs(routine = null, daily = timer))
        assertEquals(30_000L, remainingAppTimerAllowanceMs(routine = timer, daily = null))
    }

    @Test
    fun smallerRemainingTimeWinsRegardlessOfTimerType() {
        val stricter = AppTimerUsage(limitMs = 120_000L, usageMs = 100_000L)
        val looser = AppTimerUsage(limitMs = 60_000L, usageMs = 20_000L)

        assertEquals(20_000L, remainingAppTimerAllowanceMs(routine = stricter, daily = looser))
        assertEquals(20_000L, remainingAppTimerAllowanceMs(routine = looser, daily = stricter))
    }

    @Test
    fun exhaustedTimerClampsAllowanceToZero() {
        val atLimit = AppTimerUsage(limitMs = 60_000L, usageMs = 60_000L)
        val overLimit = AppTimerUsage(limitMs = 60_000L, usageMs = 90_000L)
        val available = AppTimerUsage(limitMs = 120_000L, usageMs = 60_000L)

        assertEquals(0L, remainingAppTimerAllowanceMs(routine = atLimit, daily = available))
        assertEquals(0L, remainingAppTimerAllowanceMs(routine = available, daily = overLimit))
    }
}