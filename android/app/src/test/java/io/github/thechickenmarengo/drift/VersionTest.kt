package io.github.thechickenmarengo.drift

import org.junit.Assert.assertEquals
import org.junit.Test

class VersionTest {
    @Test fun codeIsGameTimesTenPlusBuild() {
        assertEquals(1840, Version.code(184, 0)); assertEquals(1843, Version.code(184, 3))
    }
    @Test fun gradleUsesTheSameFormula() {
        assertEquals(Version.code(BuildConfig.GAME_VERSION, BuildConfig.BUILD_NO), BuildConfig.VERSION_CODE)
    }
}
