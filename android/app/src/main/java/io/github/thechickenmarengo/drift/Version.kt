package io.github.thechickenmarengo.drift

/** The app's version follows the game's: versionCode = game version × 10 + build number within that version. */
object Version {
    fun code(game: Int, build: Int): Int = game * 10 + build
}
