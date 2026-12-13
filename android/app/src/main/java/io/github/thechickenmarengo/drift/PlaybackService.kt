package io.github.thechickenmarengo.drift

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.os.PowerManager
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media.app.NotificationCompat.MediaStyle

/**
 * Foreground "media playback" service: the notification and lock-screen player, audio focus,
 * headphone unplug, and a CPU wake lock while Drift plays. The sound itself is made by the game in MainActivity's WebView.
 */
class PlaybackService : Service() {
    companion object {
        private const val CHANNEL = "playback"
        private const val NOTE_ID = 1
        private const val A_TOGGLE = "toggle"; private const val A_NEXT = "next"; private const val A_PREV = "prev"; private const val A_QUIT = "quit"; private const val A_DISMISS = "dismiss"
        private var instance: PlaybackService? = null
        private var playing = false
        private var world = ""
        private var age = ""

        /** The game started or stopped playing (any cause). Starts the service the first time. */
        fun onPlaying(ctx: Context, on: Boolean) {
            playing = on
            val s = instance
            if (s != null) s.update(fromGame = true)
            else if (on) ContextCompat.startForegroundService(ctx, Intent(ctx, PlaybackService::class.java))
        }

        fun onMeta(ctx: Context, w: String, a: String) { world = w; age = a; instance?.update(fromGame = false) }

        fun onQuit(ctx: Context) { ctx.stopService(Intent(ctx, PlaybackService::class.java)) }

        /** Drift went on or off screen. */
        fun onVisibility() { instance?.armIdleQuit() }
    }

    private lateinit var session: MediaSessionCompat
    private lateinit var am: AudioManager
    private var focusReq: AudioFocusRequest? = null
    private var hasFocus = false
    private val policy = FocusPolicy()
    private var wl: PowerManager.WakeLock? = null
    private var foreground = false
    private val h = Handler(Looper.getMainLooper())
    // left paused in the background for a while: save and close, so no paused notification lingers forever
    private val idleQuit = Runnable { MainActivity.current?.finishSession() ?: stopSelf() }
    private var noisyOn = false

    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { if (i.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) user { it.appPause() } }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { f ->
        val change = when (f) {
            AudioManager.AUDIOFOCUS_GAIN -> FocusPolicy.Change.GAIN
            AudioManager.AUDIOFOCUS_LOSS -> FocusPolicy.Change.LOSS
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> FocusPolicy.Change.LOSS_TRANSIENT
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> FocusPolicy.Change.LOSS_TRANSIENT_CAN_DUCK
            else -> return@OnAudioFocusChangeListener
        }
        if (change == FocusPolicy.Change.LOSS) hasFocus = false
        val act = MainActivity.current ?: return@OnAudioFocusChangeListener
        when (policy.onFocusChange(change, playing)) {
            FocusPolicy.Action.PAUSE -> { policy.expectGameChange(SystemClock.elapsedRealtime()); act.appPause() }
            FocusPolicy.Action.RESUME -> { policy.expectGameChange(SystemClock.elapsedRealtime()); act.appPlay() }
            FocusPolicy.Action.DUCK -> act.appDuck(true)
            FocusPolicy.Action.UNDUCK -> act.appDuck(false)
            FocusPolicy.Action.NONE -> {}
        }
    }

    /** A control pressed by the player (notification, lock screen, headphones): cancels any automatic resume. */
    private fun user(f: (MainActivity) -> Unit) { policy.userAction(); MainActivity.current?.let(f) }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        am = getSystemService(AudioManager::class.java)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Playback", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        session = MediaSessionCompat(this, "Drift").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = user { it.appPlay() }
                override fun onPause() = user { it.appPause() }
                override fun onSkipToNext() = user { it.appNext() }
                override fun onSkipToPrevious() = user { it.appPrev() }
                override fun onStop() = user { it.finishSession() }
            })
            setSessionActivity(openApp())
            isActive = true
        }
        wl = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "drift:playback").apply { setReferenceCounted(false) }
        goForeground()
        update(fromGame = false)
    }

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        // a control pressed after Drift itself has gone: nothing to control
        if (MainActivity.current == null) { stopSelf(); return START_NOT_STICKY }
        when (i?.action) {
            A_TOGGLE -> user { it.appToggle() }
            A_NEXT -> user { it.appNext() }
            A_PREV -> user { it.appPrev() }
            A_QUIT -> MainActivity.current?.finishSession() ?: stopSelf()
            A_DISMISS -> if (SessionRules.quitOnDismiss(MainActivity.current?.appVisible == true)) MainActivity.current?.finishSession()
        }
        return START_NOT_STICKY
    }

    /** Swiping Drift away from recent apps ends the session (owner's choice). */
    override fun onTaskRemoved(rootIntent: Intent?) {
        MainActivity.current?.finishSession()
        stopSelf()
    }

    override fun onDestroy() {
        instance = null
        playing = false
        h.removeCallbacks(idleQuit)
        abandonFocus()
        setNoisy(false)
        wl?.release()
        session.isActive = false
        session.release()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        getSystemService(NotificationManager::class.java).cancel(NOTE_ID)
        super.onDestroy()
    }

    fun update(fromGame: Boolean) {
        val byFocus = fromGame && policy.gameChanged(SystemClock.elapsedRealtime())
        if (playing) { requestFocus(); wl?.acquire(); setNoisy(true) } else { wl?.release(); setNoisy(false) }
        // a pause the player chose gives the audio back; a pause caused by a call keeps the claim so Android tells us when to resume
        if (!playing && fromGame && !byFocus) abandonFocus()
        session.setMetadata(MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, "Drift")
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, subtitle()).build())
        session.setPlaybackState(PlaybackStateCompat.Builder()
            .setActions(PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or PlaybackStateCompat.ACTION_PLAY_PAUSE or
                PlaybackStateCompat.ACTION_SKIP_TO_NEXT or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or PlaybackStateCompat.ACTION_STOP)
            .setState(if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1f)
            .build())
        // stays in the foreground while paused too, so the lock-screen player keeps working (closes itself after IDLE_QUIT_MS hidden)
        goForeground()
        getSystemService(NotificationManager::class.java).notify(NOTE_ID, build())
        armIdleQuit()
    }

    fun armIdleQuit() {
        h.removeCallbacks(idleQuit)
        if (SessionRules.idleQuitArmed(playing, MainActivity.current?.appVisible == true)) h.postDelayed(idleQuit, SessionRules.IDLE_QUIT_MS)
    }

    private fun goForeground() {
        if (foreground) return
        try {
            ServiceCompat.startForeground(this, NOTE_ID, build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            foreground = true
        } catch (e: Exception) {
            MainActivity.current?.app("log('could not start playback service · ${e.javaClass.simpleName}')")
        }
    }

    private fun subtitle() = listOf(world, if (age.isNotEmpty()) "$age age" else "").filter { it.isNotEmpty() }.joinToString(" · ")

    private fun openApp(): PendingIntent = PendingIntent.getActivity(this, 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)

    private fun action(a: String, code: Int): PendingIntent =
        PendingIntent.getService(this, code, Intent(this, PlaybackService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE)

    private fun build() = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_drift)
        .setContentTitle("Drift")
        .setContentText(subtitle())
        .setContentIntent(openApp())
        .setDeleteIntent(action(A_DISMISS, 5))
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setOnlyAlertOnce(true)
        .setOngoing(playing)
        .addAction(android.R.drawable.ic_media_previous, "Previous chord", action(A_PREV, 1))
        .addAction(if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play, if (playing) "Pause" else "Play", action(A_TOGGLE, 2))
        .addAction(android.R.drawable.ic_media_next, "Next chord", action(A_NEXT, 3))
        .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Quit", action(A_QUIT, 4))
        .setStyle(MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2))
        .build()

    private fun requestFocus() {
        if (hasFocus) return
        val req = focusReq ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusListener)
            .build().also { focusReq = it }
        hasFocus = am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonFocus() { focusReq?.let { am.abandonAudioFocusRequest(it) }; hasFocus = false }

    private fun setNoisy(on: Boolean) {
        if (on == noisyOn) return
        noisyOn = on
        if (on) ContextCompat.registerReceiver(this, noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_EXPORTED)
        else unregisterReceiver(noisy)
    }
}
