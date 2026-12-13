package io.github.thechickenmarengo.drift

import org.junit.Assert.assertEquals
import org.junit.Test

class PrefsTest {
    @Test fun bufferValuesKept() {
        assertEquals(40, Prefs.normalize(40)); assertEquals(150, Prefs.normalize(150)); assertEquals(250, Prefs.normalize(250))
    }
    @Test fun otherValuesFallBackToSteady() {
        assertEquals(150, Prefs.normalize(0)); assertEquals(150, Prefs.normalize(999)); assertEquals(150, Prefs.normalize(-40))
    }
}
