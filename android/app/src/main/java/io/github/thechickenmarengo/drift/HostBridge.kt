package io.github.thechickenmarengo.drift

import android.webkit.JavascriptInterface

/** window.DriftHost inside the game. Called on the WebView's bridge thread; UI work is posted to the main thread. */
class HostBridge(private val act: MainActivity) {
    @JavascriptInterface fun ready() = act.runOnUiThread { act.onGameReady() }
    @JavascriptInterface fun playing(on: Boolean) = act.runOnUiThread { act.onGamePlaying(on) }
    @JavascriptInterface fun meta(world: String, age: String) = act.runOnUiThread { act.onGameMeta(world, age) }
    @JavascriptInterface fun bufferMs(): Int = Prefs.bufferMs(act)
    @JavascriptInterface fun setBufferMs(ms: Int) = Prefs.setBufferMs(act, ms)
    @JavascriptInterface fun shareLog(text: String) = act.runOnUiThread { act.shareText(text) }
    @JavascriptInterface fun orientation(mode: String) = act.runOnUiThread { act.setGameOrientation(mode) }
    @JavascriptInterface fun keepScreenOn(on: Boolean) = act.runOnUiThread { act.setKeepScreenOn(on) }
    @JavascriptInterface fun quit() = act.runOnUiThread { act.finishSession() }
}
