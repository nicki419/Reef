package dev.pranav.reef.accessibility

internal class BlockedAppHintModalSession {
    private var target: String? = null
    private var dismissedAtMs: Long? = null
    private var overlayWindowId: Int? = null

    fun onShown(target: String) {
        this.target = target
        dismissedAtMs = null
    }

    fun onDismissed(uptimeMs: Long) {
        dismissedAtMs = uptimeMs
    }

    fun recordOverlayWindow(windowId: Int) {
        if (windowId >= 0) overlayWindowId = windowId
    }

    fun isOverlayWindow(windowId: Int): Boolean = windowId == overlayWindowId

    // Events generated before Close/Back may be delivered later. Do not use a cooldown:
    // a fresh window event from a new launch should go through normal enforcement immediately.
    fun isStaleTargetEvent(target: String, eventTimeMs: Long): Boolean =
        target == this.target && eventTimeMs <= (dismissedAtMs ?: Long.MAX_VALUE)

    fun reset() {
        target = null
        dismissedAtMs = null
        overlayWindowId = null
    }
}
