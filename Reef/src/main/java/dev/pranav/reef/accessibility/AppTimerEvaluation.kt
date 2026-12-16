package dev.pranav.reef.accessibility

enum class AppTimerBlockReason {
    NONE,
    DAILY_LIMIT,
    ROUTINE_LIMIT
}

internal data class AppTimerUsage(val limitMs: Long, val usageMs: Long) {
    val remainingMs: Long get() = (limitMs - usageMs).coerceAtLeast(0L)
}

internal fun remainingAppTimerAllowanceMs(routine: AppTimerUsage?, daily: AppTimerUsage?): Long? {
    val routineRemaining = routine?.remainingMs ?: return daily?.remainingMs
    val dailyRemaining = daily?.remainingMs ?: return routineRemaining
    return minOf(routineRemaining, dailyRemaining)
}
