package dev.pranav.reef.accessibility

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import dev.pranav.reef.services.routines.RoutineSessionManager
import dev.pranav.reef.util.AppLimits
import dev.pranav.reef.util.NotificationHelper
import dev.pranav.reef.util.ScreenUsageHelper
import dev.pranav.reef.util.Whitelist
import dev.pranav.reef.util.prefs
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

object UsageTracker {

    private val systemAppCache = ConcurrentHashMap<String, Boolean>()

    fun shouldBlock(context: Context, packageName: String): Boolean {
        return checkBlockReason(context, packageName) != AppTimerBlockReason.NONE
    }

    fun checkBlockReason(context: Context, packageName: String): AppTimerBlockReason {
        if (shouldSkipPackage(context, packageName)) return AppTimerBlockReason.NONE
        val limitWarningsEnabled = prefs.getBoolean("limit_warnings", true)

        // Routine limits are always enforced — whitelist does not bypass them.
        readRoutineUsage(context, packageName)?.let { (limitMs, usageMs) ->
            Log.d(
                "UsageTracker",
                "Routine check for $packageName: usage=$usageMs, limit=$limitMs"
            )

            if (limitWarningsEnabled && usageMs >= (limitMs * 0.85) && usageMs < limitMs) {
                NotificationHelper.showReminderNotification(context, packageName, limitMs - usageMs)
            }

            if (usageMs >= limitMs) {
                Log.d("UsageTracker", "BLOCKING $packageName due to routine limit")
                return AppTimerBlockReason.ROUTINE_LIMIT
            }
        }

        readDailyUsage(context, packageName)?.let { (limitMs, usageMs) ->
            if (limitWarningsEnabled && usageMs >= (limitMs * 0.85) && usageMs < limitMs) {
                if (!AppLimits.reminderSentToday(packageName)) {
                    NotificationHelper.showReminderNotification(context, packageName, limitMs - usageMs)
                    AppLimits.markReminder(packageName)
                }
            }
            if (usageMs >= limitMs) {
                return AppTimerBlockReason.DAILY_LIMIT
            }
        }

        return AppTimerBlockReason.NONE
    }

    /** Remaining time on the strictest enforced timer, without sending or marking reminders. */
    fun getRemainingAllowanceMs(context: Context, packageName: String): Long? {
        if (shouldSkipPackage(context, packageName)) return null
        val routine = readRoutineUsage(context, packageName)
        if (routine?.remainingMs == 0L) return 0L
        return remainingAppTimerAllowanceMs(routine, readDailyUsage(context, packageName))
    }

    private fun readRoutineUsage(context: Context, packageName: String): AppTimerUsage? {
        val limit = RoutineSessionManager.getLimitMs(packageName) ?: return null
        return AppTimerUsage(limit, RoutineSessionManager.getUsageMs(context, packageName))
    }

    private fun readDailyUsage(context: Context, packageName: String): AppTimerUsage? {
        // Whitelist bypasses daily limits only.
        if (Whitelist.isWhitelisted(packageName)) return null
        val limit = AppLimits.getLimitOrNull(packageName) ?: return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        return AppTimerUsage(limit, getDailyUsage(packageName, usm))
    }

    private fun getDailyUsage(packageName: String, usm: UsageStatsManager): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startOfDay = cal.timeInMillis
        val now = System.currentTimeMillis()
        return ScreenUsageHelper.fetchUsageInMs(
            usm,
            startOfDay,
            now,
            packageName
        )[packageName] ?: 0L
    }

    private fun shouldSkipPackage(context: Context, packageName: String): Boolean {
        systemAppCache[packageName]?.let { return it }

        val shouldSkip = try {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            isSystem && pm.getLaunchIntentForPackage(packageName) == null
        } catch (_: Exception) {
            false
        }

        systemAppCache[packageName] = shouldSkip
        return shouldSkip
    }
}
