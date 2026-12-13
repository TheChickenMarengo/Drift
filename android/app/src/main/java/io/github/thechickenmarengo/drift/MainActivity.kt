package io.github.thechickenmarengo.drift

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.net.toUri
import java.lang.ref.WeakReference
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat

/**
 * Shows the game (assets/index.html) in a WebView and drives it through window.DriftApp.
 * The WebView is never paused: while the app is hidden, native code ticks the game every 40 ms.
 */
class MainActivity : ComponentActivity() {
    companion object {
        private var ref = WeakReference<MainActivity>(null)
        /** The running activity, for the playback service. */
        val current: MainActivity? get() = ref.get()
        private const val URL = "https://appassets.androidplatform.net/assets/index.html"
        private const val TICK_MS = 40L
    }

    private lateinit var web: WebView
    private val h = Handler(Looper.getMainLooper())
    private var ready = false
    private val queue = ArrayList<String>()
    private var hidden = false
    private var finishing = false

    /** True while Drift is on screen (for the playback service). */
    val appVisible: Boolean get() = !hidden

    private val ticker = object : Runnable {
        override fun run() {
            if (!hidden) return
            app("tick()")
            h.postDelayed(this, TICK_MS)
        }
    }

    /** Calls DriftApp.<js> in the page, once the game has said it's ready. Main thread only. */
    fun app(js: String) {
        if (!ready) { queue.add(js); return }
        web.evaluateJavascript("window.DriftApp&&DriftApp.$js", null)
    }

    fun appPlay() = app("play()")
    fun appPause() = app("pause()")
    fun appToggle() = app("toggle()")
    fun appNext() = app("next()")
    fun appPrev() = app("prev()")
    fun appDuck(on: Boolean) = app("duck($on)")
    fun appSaveNow() = app("saveNow()")

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        ref = WeakReference(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        createWebView()
        WindowInsetsControllerCompat(window, web).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        // back opens or closes the pause menu instead of leaving the game
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) { override fun handleOnBackPressed() = app("back()") })
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun createWebView() {
        ready = false
        web = WebView(this)
        setContentView(web)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = false
            allowContentAccess = false
        }
        // keep the page's process at full priority even while the app isn't visible
        web.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
        web.addJavascriptInterface(HostBridge(this), "DriftHost")
        val loader = WebViewAssetLoader.Builder().addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        web.webViewClient = object : WebViewClientCompat() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(request.url) ?: bundledFont(request.url.toString())

            @Deprecated("API < 21 path")
            override fun shouldInterceptRequest(view: WebView, url: String): WebResourceResponse? =
                loader.shouldInterceptRequest(url.toUri())

            // if Android kills the page's process, start the game again rather than crash
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                if (view !== web) return true
                (view.parent as? android.view.ViewGroup)?.removeView(view)
                view.destroy()
                // the new page starts silent and not in TV/full view: reset what the old one had asked for
                PlaybackService.onPlaying(this@MainActivity, false)
                setKeepScreenOn(false)
                setGameOrientation("auto")
                createWebView()
                return true
            }
        }
        web.loadUrl(URL)
    }

    /** Google Fonts requests are answered from the copies bundled in assets/fonts (the app has no internet). */
    private fun bundledFont(url: String): WebResourceResponse? {
        val path = FontMap.local(url) ?: return null
        val mime = if (path.endsWith(".css")) "text/css" else if (path.endsWith(".woff2")) "font/woff2" else "font/ttf"
        return try {
            WebResourceResponse(mime, if (mime == "text/css") "utf-8" else null, 200, "OK", mapOf("Access-Control-Allow-Origin" to "*"), assets.open(path))
        } catch (e: java.io.IOException) { null }
    }

    fun onGameReady() {
        ready = true
        app("log('app ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Android ${Build.VERSION.RELEASE} · ${Build.MODEL}')")
        val q = ArrayList(queue); queue.clear()
        q.forEach { app(it) }
        if (hidden) app("hide()")
    }

    fun onGamePlaying(on: Boolean) {
        PlaybackService.onPlaying(this, on)
        // ask once for the notification (Android 13+); Drift plays either way
        if (on && Build.VERSION.SDK_INT >= 33 && !Prefs.notifAsked(this)) {
            Prefs.setNotifAsked(this)
            Toast.makeText(this, "Drift shows a notification so you can pause and change chords from the lock screen", Toast.LENGTH_LONG).show()
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }
    fun onGameMeta(world: String, age: String) = PlaybackService.onMeta(this, world, age)

    fun shareText(text: String) {
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share audio log"))
    }

    fun setGameOrientation(mode: String) {
        requestedOrientation = if (mode == "landscape") ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    fun setKeepScreenOn(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /** Quit: save the world, then close the app and its notification. */
    fun finishSession() {
        if (finishing) return
        finishing = true
        val done = { PlaybackService.onQuit(this); finishAndRemoveTask() }
        if (ready) web.evaluateJavascript("window.DriftApp&&DriftApp.saveNow()") { done() } else done()
    }

    override fun onStop() {
        super.onStop()
        // never web.onPause()/pauseTimers(): that would stop the game
        if (hidden) return
        hidden = true
        app("hide()")
        h.post(ticker)
        PlaybackService.onVisibility()
    }

    override fun onStart() {
        super.onStart()
        if (!hidden) return
        hidden = false
        h.removeCallbacks(ticker)
        app("show()")
        PlaybackService.onVisibility()
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        if (ref.get() === this) ref = WeakReference(null)
        // the sound dies with this WebView: end the session so no dead notification, wake lock or audio focus is left behind
        if (!isChangingConfigurations) PlaybackService.onQuit(this)
        web.destroy()
        super.onDestroy()
    }
}
