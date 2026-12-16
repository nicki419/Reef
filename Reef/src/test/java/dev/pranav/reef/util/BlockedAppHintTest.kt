package dev.pranav.reef.util

import org.junit.Assert.assertEquals
import org.junit.Test

class BlockedAppHintTest {
    @Test
    fun absentOrInvalidSelectionDefaultsToNotification() {
        for (invalidValue in listOf(null, "", "unknown", true)) {
            assertEquals(BlockedAppHint.NOTIFICATION, BlockedAppHint.fromStoredValue(invalidValue))
        }
    }

    @Test
    fun storedSelectionRoundTrips() {
        assertEquals("notification", BlockedAppHint.NOTIFICATION.storedValue)
        assertEquals("modal", BlockedAppHint.MODAL.storedValue)
        for (selection in BlockedAppHint.entries) {
            assertEquals(selection, BlockedAppHint.fromStoredValue(selection.storedValue))
        }
    }

    @Test
    fun defaultAppHintUsesOnlyTheNotification() {
        assertEquals(listOf("permission", "notification"), deliver(BlockedAppHint.NOTIFICATION))
    }

    @Test
    fun websiteUsesOnlyTheNotificationEvenWhenAppHintIsModal() {
        assertEquals(listOf("permission", "notification"), deliver(BlockedAppHint.MODAL, isWebsite = true))
    }

    @Test
    fun modalDoesNotRequireNotificationPermission() {
        assertEquals(listOf("modal"), deliver(BlockedAppHint.MODAL, notificationsEnabled = false))
    }

    @Test
    fun unavailableModalFallsBackToNotification() {
        assertEquals(
            listOf("modal", "permission", "notification"),
            deliver(BlockedAppHint.MODAL, modalShown = false)
        )
    }

    @Test
    fun unavailableModalDoesNotBypassTheNotificationGate() {
        assertEquals(
            listOf("modal", "permission"),
            deliver(BlockedAppHint.MODAL, notificationsEnabled = false, modalShown = false)
        )
    }

    private fun deliver(
        selectedHint: BlockedAppHint,
        isWebsite: Boolean = false,
        notificationsEnabled: Boolean = true,
        modalShown: Boolean = true
    ) = buildList {
        deliverBlockedHint(
            isWebsite = isWebsite,
            selectedAppHint = { selectedHint },
            showModal = { add("modal"); modalShown },
            notificationsEnabled = { add("permission"); notificationsEnabled },
            showNotification = { add("notification") }
        )
    }
}
