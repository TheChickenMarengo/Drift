package io.github.thechickenmarengo.drift

import io.github.thechickenmarengo.drift.FocusPolicy.Action
import io.github.thechickenmarengo.drift.FocusPolicy.Change
import org.junit.Assert.assertEquals
import org.junit.Test

class FocusPolicyTest {
    @Test fun permanentLossPausesAndNeverResumes() {
        val f = FocusPolicy()
        assertEquals(Action.PAUSE, f.onFocusChange(Change.LOSS, playing = true))
        assertEquals(Action.NONE, f.onFocusChange(Change.GAIN, playing = false))
    }
    @Test fun shortInterruptionResumesOnce() {
        val f = FocusPolicy()
        assertEquals(Action.PAUSE, f.onFocusChange(Change.LOSS_TRANSIENT, playing = true))
        assertEquals(Action.RESUME, f.onFocusChange(Change.GAIN, playing = false))
        assertEquals(Action.NONE, f.onFocusChange(Change.GAIN, playing = true))
    }
    @Test fun playerPausedBeforeInterruptionStaysPaused() {
        val f = FocusPolicy()
        assertEquals(Action.NONE, f.onFocusChange(Change.LOSS_TRANSIENT, playing = false))
        assertEquals(Action.NONE, f.onFocusChange(Change.GAIN, playing = false))
    }
    @Test fun duckAndUnduck() {
        val f = FocusPolicy()
        assertEquals(Action.DUCK, f.onFocusChange(Change.LOSS_TRANSIENT_CAN_DUCK, playing = true))
        assertEquals(Action.UNDUCK, f.onFocusChange(Change.GAIN, playing = true))
        assertEquals(Action.NONE, f.onFocusChange(Change.GAIN, playing = true))
    }
    @Test fun permanentLossAfterShortOneCancelsResume() {
        val f = FocusPolicy()
        f.onFocusChange(Change.LOSS_TRANSIENT, playing = true)
        assertEquals(Action.NONE, f.onFocusChange(Change.LOSS, playing = false))
        assertEquals(Action.NONE, f.onFocusChange(Change.GAIN, playing = false))
    }
    @Test fun playerPressingPlayClearsPendingResume() {
        val f = FocusPolicy()
        f.onFocusChange(Change.LOSS_TRANSIENT, playing = true)
        f.userAction()
        assertEquals(Action.NONE, f.onFocusChange(Change.GAIN, playing = true))
    }
}
