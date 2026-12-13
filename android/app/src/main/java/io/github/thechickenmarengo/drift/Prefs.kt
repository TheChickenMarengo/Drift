package io.github.thechickenmarengo.drift

import android.content.Context
import androidx.core.content.edit

/** App settings kept natively (the game's own settings stay in its localStorage). */
object Prefs {
    private val BUFFERS = setOf(40, 150, 250)
    private const val STEADY = 150

    /** Sound buffer in ms: low lag 40, steady 150 (default), extra steady 250. Anything else counts as steady. */
    fun normalize(ms: Int): Int = if (ms in BUFFERS) ms else STEADY

    private fun sp(ctx: Context) = ctx.getSharedPreferences("drift", Context.MODE_PRIVATE)
    fun bufferMs(ctx: Context): Int = normalize(sp(ctx).getInt("bufferMs", STEADY))
    fun setBufferMs(ctx: Context, ms: Int) { if (ms in BUFFERS) sp(ctx).edit { putInt("bufferMs", ms) } }
    fun notifAsked(ctx: Context): Boolean = sp(ctx).getBoolean("notifAsked", false)
    fun setNotifAsked(ctx: Context) { sp(ctx).edit { putBoolean("notifAsked", true) } }
}
