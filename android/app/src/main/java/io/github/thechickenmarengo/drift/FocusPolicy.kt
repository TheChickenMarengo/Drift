package io.github.thechickenmarengo.drift

/**
 * What to do when another app takes or gives back the audio. Plain Kotlin so it can be unit-tested.
 * A short interruption (call, navigation prompt) pauses and resumes once; a permanent loss pauses for good;
 * "may duck" lowers the volume. If the player paused or played themselves, no automatic resume follows.
 */
class FocusPolicy {
    enum class Change { GAIN, LOSS, LOSS_TRANSIENT, LOSS_TRANSIENT_CAN_DUCK }
    enum class Action { NONE, PAUSE, RESUME, DUCK, UNDUCK }

    private var pausedByFocus = false
    private var ducked = false

    fun onFocusChange(change: Change, playing: Boolean): Action = when (change) {
        Change.LOSS -> { pausedByFocus = false; ducked = false; if (playing) Action.PAUSE else Action.NONE }
        Change.LOSS_TRANSIENT -> if (playing) { pausedByFocus = true; Action.PAUSE } else Action.NONE
        Change.LOSS_TRANSIENT_CAN_DUCK -> if (playing) { ducked = true; Action.DUCK } else Action.NONE
        Change.GAIN -> when {
            pausedByFocus -> { pausedByFocus = false; Action.RESUME }
            ducked -> { ducked = false; Action.UNDUCK }
            else -> Action.NONE
        }
    }

    /** The player pressed play or pause themselves: forget any pending automatic resume. */
    fun userAction() { pausedByFocus = false }

    private var expectAt = -1L

    /** Focus handling just asked the game to pause or play; its answer should arrive within EXPECT_MS. */
    fun expectGameChange(now: Long) { expectAt = now }

    /**
     * The game reports a pause/play. True if it's the answer to our own focus action; otherwise it was the player,
     * so any pending automatic resume is forgotten. An expectation that got no answer expires.
     */
    fun gameChanged(now: Long): Boolean {
        val ours = expectAt >= 0 && now - expectAt <= EXPECT_MS
        expectAt = -1L
        if (!ours) userAction()
        return ours
    }

    companion object { const val EXPECT_MS = 2000L }
}
