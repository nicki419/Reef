package dev.pranav.reef.util

import dev.pranav.reef.accessibility.AppTimerBlockReason
import dev.pranav.reef.util.MindfulLaunchTargetEvaluator.ForegroundAppAction
import dev.pranav.reef.util.MindfulLaunchTargetEvaluator.PostUnlockAction
import org.junit.Assert.assertEquals
import org.junit.Test

class AppTimerPrecedenceTest {
    private val app = "com.instagram.android"

    @Test
    fun exhaustedDailyTimerWinsOverForegroundMindfulPrompt() {
        var timerChecks = 0
        val action = MindfulLaunchTargetEvaluator.resolveForegroundAppAction(
            checkTimer = {
                timerChecks++
                AppTimerBlockReason.DAILY_LIMIT
            },
            shouldPrompt = { true }
        )

        assertEquals(ForegroundAppAction.TimerBlock(AppTimerBlockReason.DAILY_LIMIT), action)
        assertEquals(1, timerChecks)
    }

    @Test
    fun allowedTimerKeepsForegroundMindfulDecision() {
        assertEquals(
            ForegroundAppAction.MindfulPrompt,
            MindfulLaunchTargetEvaluator.resolveForegroundAppAction({ AppTimerBlockReason.NONE }, { true })
        )
        assertEquals(
            ForegroundAppAction.None,
            MindfulLaunchTargetEvaluator.resolveForegroundAppAction({ AppTimerBlockReason.NONE }, { false })
        )
    }

    @Test
    fun exhaustedRoutineTimerWinsOverExpiredMindfulAppOnUnlock() {
        assertEquals(
            PostUnlockAction.ForegroundTimerBlock(app, AppTimerBlockReason.ROUTINE_LIMIT),
            resolveOnUnlock(AppTimerBlockReason.ROUTINE_LIMIT)
        )
    }

    @Test
    fun exhaustedTimerWinsOverPhoneUnlockEvenWithTemporaryMindfulAccess() {
        var timerChecks = 0
        assertEquals(
            PostUnlockAction.ForegroundTimerBlock(app, AppTimerBlockReason.DAILY_LIMIT),
            resolveOnUnlock(AppTimerBlockReason.DAILY_LIMIT, appHasTemporaryAccess = true) { timerChecks++ }
        )
        assertEquals(1, timerChecks)
    }

    @Test
    fun allowedTimerPreservesPhoneUnlockFallbackAndCooldown() {
        assertEquals(
            PostUnlockAction.PhoneUnlockPrompt,
            resolveOnUnlock(AppTimerBlockReason.NONE, appHasTemporaryAccess = true)
        )
        assertEquals(
            PostUnlockAction.None,
            resolveOnUnlock(AppTimerBlockReason.NONE, appHasTemporaryAccess = true, phoneCooldown = true)
        )
    }

    @Test
    fun disabledPhoneUnlockDoesNotRunForegroundTimerCheck() {
        var timerChecks = 0
        assertEquals(
            PostUnlockAction.None,
            resolveOnUnlock(AppTimerBlockReason.DAILY_LIMIT, phoneUnlockEnabled = false) { timerChecks++ }
        )
        assertEquals(0, timerChecks)
    }

    private fun resolveOnUnlock(
        timerReason: AppTimerBlockReason,
        appHasTemporaryAccess: Boolean = false,
        phoneCooldown: Boolean = false,
        phoneUnlockEnabled: Boolean = true,
        onTimerCheck: () -> Unit = {}
    ): PostUnlockAction = MindfulLaunchTargetEvaluator.resolvePostUnlockAction(
        isMindfulLaunchEnabled = true,
        isPhoneUnlockEnabled = phoneUnlockEnabled,
        isPromptAlreadyActive = false,
        foregroundPackage = app,
        foregroundClassName = null,
        activeWindowPackage = app,
        ownPackageName = "dev.pranav.reef",
        isMindfulApp = { it == app },
        isAppUnlocked = { appHasTemporaryAccess },
        isPhoneUnlockCooldownActive = phoneCooldown,
        checkForegroundTimer = { targetPackage ->
            assertEquals(app, targetPackage)
            onTimerCheck()
            timerReason
        }
    )
}
