package dev.pranav.reef.accessibility

import android.app.AlertDialog
import android.app.KeyguardManager
import android.content.Context
import android.content.DialogInterface
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
import android.view.accessibility.AccessibilityEvent
import dev.pranav.reef.R

/** Owns the blocker service's one optional hint overlay. All calls are on the main thread. */
internal class BlockedAppHintModal(private val service: BlockerService) {
    private val session = BlockedAppHintModalSession()
    private var dialog: HintDialog? = null

    fun isOverlayEvent(className: String?, windowId: Int): Boolean =
        className == HintDialog::class.java.name || session.isOverlayWindow(windowId)

    fun isStaleTargetEvent(target: String, eventTimeMs: Long): Boolean =
        session.isStaleTargetEvent(target, eventTimeMs)

    fun show(target: String, title: String, message: String): Boolean {
        if (dialog != null) return true
        if (!BlockerService.isConnected ||
            service.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true ||
            service.getSystemService(PowerManager::class.java)?.isInteractive != true
        ) return false

        return try {
            // Android 13+ creates a visual window context with this service's overlay token.
            // Older versions supply the token through the service's own WindowManager.
            val context = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val display = service.getSystemService(DisplayManager::class.java)
                    ?.getDisplay(Display.DEFAULT_DISPLAY) ?: return false
                service.createWindowContext(display, TYPE_ACCESSIBILITY_OVERLAY, null)
            } else {
                service
            }
            val theme = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> android.R.style.Theme_DeviceDefault_DayNight
                (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                        Configuration.UI_MODE_NIGHT_YES -> android.R.style.Theme_DeviceDefault
                else -> android.R.style.Theme_DeviceDefault_Light
            }
            val hint = HintDialog(
                ContextThemeWrapper(context, theme),
                session::recordOverlayWindow,
                ::onDismissed
            ).apply {
                setTitle(title)
                setMessage(message)
                setButton(DialogInterface.BUTTON_POSITIVE, service.getText(R.string.close)) { _, _ -> }
                setCancelable(true)
                setCanceledOnTouchOutside(false)
                checkNotNull(window).setType(TYPE_ACCESSIBILITY_OVERLAY)
            }
            hint.show()
            dialog = hint
            session.onShown(target)
            true
        } catch (e: RuntimeException) {
            Log.w("BlockerService", "Blocked-app hint overlay unavailable", e)
            false
        }
    }

    fun dismiss() {
        val hint = dialog ?: return
        try {
            hint.dismiss()
        } catch (e: RuntimeException) {
            Log.w("BlockerService", "Could not remove blocked-app hint overlay", e)
        } finally {
            onDismissed(hint)
        }
    }

    fun reset() {
        dismiss()
        session.reset()
    }

    private fun onDismissed(hint: HintDialog) {
        if (dialog !== hint) return
        dialog = null
        session.onDismissed(SystemClock.uptimeMillis())
    }

    private class HintDialog(
        context: Context,
        private val recordWindow: (Int) -> Unit,
        private val onClosed: (HintDialog) -> Unit
    ) : AlertDialog(context) {
        override fun onStop() {
            super.onStop()
            // Capture the time the window is removed, not a later OnDismissListener callback.
            onClosed(this)
        }

        override fun dispatchPopulateAccessibilityEvent(event: AccessibilityEvent): Boolean {
            recordWindow(event.windowId)
            return super.dispatchPopulateAccessibilityEvent(event)
        }
    }
}
