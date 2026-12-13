package io.github.thechickenmarengo.drift

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FontMapTest {
    @Test fun gameStylesheetsMapToBundledCopies() {
        assertEquals("fonts/silkscreen-plex.css", FontMap.local("https://fonts.googleapis.com/css2?family=Silkscreen&family=IBM+Plex+Mono:wght@400;500&display=swap"))
        assertEquals("fonts/barlow-sharetech.css", FontMap.local("https://fonts.googleapis.com/css2?family=Barlow+Condensed:wght@500;600;700&family=Share+Tech+Mono&display=swap"))
    }
    @Test fun fontFilesMapByName() {
        assertEquals("fonts/abc123.woff2", FontMap.local("https://fonts.gstatic.com/s/barlowcondensed/v12/abc123.woff2"))
    }
    @Test fun anythingElseIsNotOurs() {
        assertNull(FontMap.local("https://example.com/x.css"))
        assertNull(FontMap.local("https://fonts.googleapis.com/css2?family=Roboto"))
        assertNull(FontMap.local("https://fonts.gstatic.com/s/x/../../etc/passwd"))
    }
}
