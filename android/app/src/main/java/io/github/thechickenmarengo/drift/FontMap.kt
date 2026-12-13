package io.github.thechickenmarengo.drift

/**
 * The game links Google Fonts; the app has no internet, so it serves bundled copies (assets/fonts, made by tools/fetch_fonts.py).
 * Returns the asset path for a font request, or null if the URL isn't one of ours.
 */
object FontMap {
    private val SHEETS = mapOf(
        "https://fonts.googleapis.com/css2?family=Silkscreen&family=IBM+Plex+Mono:wght@400;500&display=swap" to "fonts/silkscreen-plex.css",
        "https://fonts.googleapis.com/css2?family=Barlow+Condensed:wght@500;600;700&family=Share+Tech+Mono&display=swap" to "fonts/barlow-sharetech.css",
    )
    private val FILE = Regex("[A-Za-z0-9_-]+\\.(woff2|ttf)")

    fun local(url: String): String? {
        SHEETS[url]?.let { return it }
        if (!url.startsWith("https://fonts.gstatic.com/")) return null
        val name = url.substringAfterLast('/')
        return if (FILE.matches(name)) "fonts/$name" else null
    }
}
