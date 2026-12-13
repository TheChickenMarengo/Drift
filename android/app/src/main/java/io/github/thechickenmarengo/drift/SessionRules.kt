package io.github.thechickenmarengo.drift

/** When a Drift session ends on its own. Plain Kotlin so it can be unit-tested. */
object SessionRules {
    /** Left paused in the background this long, Drift saves and closes (and its notification goes). */
    const val IDLE_QUIT_MS = 10 * 60 * 1000L

    /** Swiping away the paused notification closes Drift only if the player isn't looking at it. */
    fun quitOnDismiss(appVisible: Boolean): Boolean = !appVisible

    fun idleQuitArmed(playing: Boolean, appVisible: Boolean): Boolean = !playing && !appVisible
}
