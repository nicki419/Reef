package dev.pranav.reef.util

internal enum class BlockedAppHint(val storedValue: String) {
    NOTIFICATION("notification"),
    MODAL("modal");

    companion object {
        fun fromStoredValue(value: Any?): BlockedAppHint =
            if (value == MODAL.storedValue) MODAL else NOTIFICATION
    }
}

internal fun deliverBlockedHint(
    isWebsite: Boolean,
    selectedAppHint: () -> BlockedAppHint,
    showModal: () -> Boolean,
    notificationsEnabled: () -> Boolean,
    showNotification: () -> Unit
) {
    if (!isWebsite && selectedAppHint() == BlockedAppHint.MODAL && showModal()) return
    if (notificationsEnabled()) showNotification()
}
