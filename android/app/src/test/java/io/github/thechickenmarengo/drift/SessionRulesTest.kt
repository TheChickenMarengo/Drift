package io.github.thechickenmarengo.drift

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionRulesTest {
    @Test fun dismissingThePausedNotificationQuitsOnlyWhenDriftIsHidden() {
        assertEquals(true, SessionRules.quitOnDismiss(appVisible = false))
        assertEquals(false, SessionRules.quitOnDismiss(appVisible = true))
    }
    @Test fun idleQuitOnlyWhenPausedAndHidden() {
        assertEquals(true, SessionRules.idleQuitArmed(playing = false, appVisible = false))
        assertEquals(false, SessionRules.idleQuitArmed(playing = true, appVisible = false))
        assertEquals(false, SessionRules.idleQuitArmed(playing = false, appVisible = true))
        assertEquals(10 * 60 * 1000L, SessionRules.IDLE_QUIT_MS)
    }
}
