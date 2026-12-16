package dev.pranav.reef.accessibility

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockedAppHintModalSessionTest {
    private val session = BlockedAppHintModalSession()

    @Test
    fun eventsAreUnaffectedUntilAModalHasBeenShown() {
        assertFalse(session.isStaleTargetEvent("blocked.app", eventTimeMs = 100L))
    }

    @Test
    fun repeatedTargetEventsAreIgnoredWhileTheModalIsOpen() {
        session.onShown("blocked.app")
        assertTrue(session.isStaleTargetEvent("blocked.app", eventTimeMs = 100L))
    }

    @Test
    fun launcherEventsStillReachForegroundTrackingWithTheModalOpen() {
        session.onShown("blocked.app")
        assertFalse(session.isStaleTargetEvent("launcher.app", eventTimeMs = 100L))
    }

    @Test
    fun queuedTargetEventsDoNotReopenTheModalAfterDismissal() {
        session.onShown("blocked.app")
        session.onDismissed(uptimeMs = 200L)
        assertTrue(session.isStaleTargetEvent("blocked.app", eventTimeMs = 199L))
    }

    @Test
    fun aNewTargetEventAfterDismissalCanBeHandledImmediately() {
        session.onShown("blocked.app")
        session.onDismissed(uptimeMs = 200L)
        assertFalse(session.isStaleTargetEvent("blocked.app", eventTimeMs = 201L))
    }

    @Test
    fun lateOverlayWindowEventsAreIgnoredButOtherReefWindowsAreNot() {
        session.onShown("blocked.app")
        session.recordOverlayWindow(windowId = 12)
        session.onDismissed(uptimeMs = 200L)
        assertTrue(session.isOverlayWindow(windowId = 12))
        assertFalse(session.isOverlayWindow(windowId = 13))
    }

    @Test
    fun resettingTheConnectionDropsTheOldModalSession() {
        session.onShown("blocked.app")
        session.reset()
        assertFalse(session.isStaleTargetEvent("blocked.app", eventTimeMs = 100L))
    }
}
