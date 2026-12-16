package dev.pranav.reef.util

import dev.pranav.reef.accessibility.AppTimerBlockReason

/** Maps Google-app events to Gemini ([BARD_PACKAGE]) by Activity class, and debounces repeated app checks. */
object MindfulLaunchTargetEvaluator {
    const val BARD_PACKAGE = "com.google.android.apps.bard"
    const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"
    const val SYSTEM_UI_PACKAGE = "com.android.systemui"

    sealed interface ForegroundAppAction {
        data object None : ForegroundAppAction
        data object MindfulPrompt : ForegroundAppAction
        data class TimerBlock(val reason: AppTimerBlockReason) : ForegroundAppAction
    }

    sealed interface PostUnlockAction {
        data object None : PostUnlockAction
        data class ForegroundAppCheck(
            val packageName: String,
            val className: String?,
            val targetPackage: String
        ) : PostUnlockAction
        data class ForegroundTimerBlock(
            val targetPackage: String,
            val reason: AppTimerBlockReason
        ) : PostUnlockAction
        data object PhoneUnlockPrompt : PostUnlockAction
    }

    // "robin" = Gemini's main activity as full-screen or as an overlay on top of another app; "apps.bard" = entry-point activity.
    private val GEMINI_ACTIVITY_HINTS = listOf(
        "assistant.surfaces.voice.robin",
        "apps.bard"
    )

    // Events from these generic UI classes say nothing about the Activity, so we keep the current one.
    private val GENERIC_UI_CLASS_PREFIXES = listOf(
        "android.",
        "androidx.",
        "com.google.android.material."
    )

    fun isGeminiAssistantActivity(className: String?): Boolean {
        val normalized = className.orEmpty()
        return GEMINI_ACTIVITY_HINTS.any { hint -> normalized.contains(hint, ignoreCase = true) }
    }

    fun getTargetPackage(packageName: String, className: String?): String {
        return if (packageName == GOOGLE_APP_PACKAGE && isGeminiAssistantActivity(className)) {
            BARD_PACKAGE
        } else {
            packageName
        }
    }

    /** Next tracked Activity class on a window-state change event; keeps [currentClassName] across blank/generic overlay events. 
    
    Gemini case: keep the previous Activity class. Dialogs inside Gemini would erase the "this is Gemini" info. The function stops that.*/
    fun resolveForegroundClassName(
        currentPackage: String?,
        newPackage: String,
        currentClassName: String?,
        newClassName: String?
    ): String? {
        val candidate = newClassName?.takeIf { it.isNotBlank() }
        if (currentPackage != newPackage) {
            return candidate
        }
        if (candidate == null) {
            return currentClassName
        }
        if (isGeminiAssistantActivity(candidate) || currentClassName == null) {
            return candidate
        }
        val isGenericUi = GENERIC_UI_CLASS_PREFIXES.any { prefix ->
            candidate.startsWith(prefix, ignoreCase = true)
        }
        return if (isGenericUi) currentClassName else candidate
    }

    /** True if this check duplicated the previous shouldDebounceAppCheck for the same target within [debounceMs]. Exception: debounce is skipped if a window-state-change event follows a content-change event. 
    
    Exception Example.
    Google-app Gemini case:

    1. The user unlocks the phone while an App
    is in the foreground.
    2. Unlocking triggers a content-change
    event from the App. It runs a handleAppBlockCheck, and
    lastChecked = App, content is recorded.
    3. About 100 ms later the unlock handler
    asks for its own check with
    isWindowStateChanged = true. It is the
    same target App, within 500 ms.
    4. With the exception, the handleAppBlockCheck is not debounced/skipped because shouldDebounceAppCheck lets it run.
    */
    fun shouldDebounceAppCheck(
        lastCheckedTargetPackage: String?,
        lastCheckedAtMs: Long,
        lastCheckedWasWindowState: Boolean,
        targetPackage: String,
        nowMs: Long,
        isWindowStateChanged: Boolean,
        debounceMs: Long
    ): Boolean {
        val withinWindow =
            targetPackage == lastCheckedTargetPackage && nowMs - lastCheckedAtMs < debounceMs
        if (!withinWindow) return false
        return !(isWindowStateChanged && !lastCheckedWasWindowState)
    }

    fun resolveForegroundAppAction(
        checkTimer: () -> AppTimerBlockReason,
        shouldPrompt: () -> Boolean
    ): ForegroundAppAction {
        val reason = checkTimer()
        return when {
            reason != AppTimerBlockReason.NONE -> ForegroundAppAction.TimerBlock(reason)
            shouldPrompt() -> ForegroundAppAction.MindfulPrompt
            else -> ForegroundAppAction.None
        }
    }

    /**
     * On an enabled post-unlock check, enforce the foreground timer before any Mindful Launch prompt.
     */
    fun resolvePostUnlockAction(
        isMindfulLaunchEnabled: Boolean,
        isPhoneUnlockEnabled: Boolean,
        isPromptAlreadyActive: Boolean,
        foregroundPackage: String?,
        foregroundClassName: String?,
        activeWindowPackage: String?,
        ownPackageName: String,
        isMindfulApp: (String) -> Boolean,
        isAppUnlocked: (String) -> Boolean,
        isPhoneUnlockCooldownActive: Boolean,
        checkForegroundTimer: (String) -> AppTimerBlockReason = { AppTimerBlockReason.NONE }
    ): PostUnlockAction {
        if (!isMindfulLaunchEnabled || !isPhoneUnlockEnabled || isPromptAlreadyActive) {
            return PostUnlockAction.None
        }

        // Fall back to the active window when foregroundPackage is null or SystemUI during lock/unlock transitions.
        val candidatePackage = foregroundPackage?.takeUnless { it == SYSTEM_UI_PACKAGE }
            ?: activeWindowPackage?.takeUnless { it == SYSTEM_UI_PACKAGE }

        if (candidatePackage != null && candidatePackage != ownPackageName) {
            // foregroundClassName belongs to foregroundPackage, not the fallback activeWindowPackage.
            val candidateClassName = if (candidatePackage == foregroundPackage) {
                foregroundClassName
            } else {
                null
            }
            val targetPackage = getTargetPackage(candidatePackage, candidateClassName)
            when (val action = resolveForegroundAppAction(
                checkTimer = { checkForegroundTimer(targetPackage) },
                shouldPrompt = { isMindfulApp(targetPackage) && !isAppUnlocked(targetPackage) }
            )) {
                is ForegroundAppAction.TimerBlock -> {
                    return PostUnlockAction.ForegroundTimerBlock(targetPackage, action.reason)
                }
                ForegroundAppAction.MindfulPrompt -> {
                    return PostUnlockAction.ForegroundAppCheck(candidatePackage, candidateClassName, targetPackage)
                }
                ForegroundAppAction.None -> Unit
            }
        }

        return if (isPhoneUnlockCooldownActive) {
            PostUnlockAction.None
        } else {
            PostUnlockAction.PhoneUnlockPrompt
        }
    }
}
