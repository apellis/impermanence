package com.neversink.impermanence.domain.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.provider.Settings
import com.neversink.impermanence.service.BellAlarmScheduler
import com.neversink.impermanence.service.SessionStore
import java.util.UUID
import com.neversink.impermanence.model.Bell

/** Where bells go. Production uses [BellPlayer]; tests substitute a recorder. */
interface BellOutput {
    /** Rings [bell] now: chime i starts 3 s × i after this call. */
    fun ring(context: Context, bell: Bell)

    /** Cancels chimes that have not started yet. A chime already sounding plays to its end. */
    fun cancelPending()
}

/**
 * Plays bells on the alarm audio stream, so they sound in silent/vibrate mode and through Do Not
 * Disturb's default "alarms allowed" setting. A timed wake lock covers the whole chime sequence, so later
 * chimes are not delayed by the CPU sleeping between them with the screen off.
 */
object BellPlayer : BellOutput {
    private const val LOG_TAG = "BellPlayer"
    const val CHIME_SPACING_MILLIS = PendingChimes.SPACING
    private const val WAKE_LOCK_TAG = "Impermanence:BellChimes"
    /** Generous upper bound on one chime's audio length, for the wake lock. */
    private const val MAX_CHIME_AUDIO_MILLIS = 15_000L

    private val playbackThread = HandlerThread("BellPlayer").apply { start() }
    private val handler = Handler(playbackThread.looper)
    private val pendingToken = Any()
    private val tailToken = Any()
    private var generation = 0L
    // Confined to the playback thread. Overlapping bells keep independent spacing.
    private val lastStart = mutableMapOf<String, Long>()
    private var app: Context? = null
    private var queue: PendingChimes? = null
    private val activePlaybacks = mutableSetOf<ActivePlayback>()
    private var wakeLock: PowerManager.WakeLock? = null

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    @Synchronized
    override fun ring(context: Context, bell: Bell) {
        val appContext = context.applicationContext
        val sound = bell.sanitized()
        val now = SystemClock.elapsedRealtime()
        acquireWakeLock(appContext, (sound.numRings - 1) * CHIME_SPACING_MILLIS + MAX_CHIME_AUDIO_MILLIS)
        val sequence = UUID.randomUUID().toString()
        postStrike(appContext, sound, sequence, last = sound.numRings == 1)
        if (sound.numRings > 1) {
            val updated = loadQueue(appContext).enqueue(sequence, sound, now)
            storeQueue(appContext, updated)
            armNext(appContext, updated)
        }
    }

    private fun postStrike(context: Context, sound: Bell, sequence: String, last: Boolean) {
        val token = generation
        handler.postAtTime({ playSingle(context, sound, sequence, last, token) }, pendingToken, SystemClock.uptimeMillis())
    }

    private fun loadQueue(context: Context): PendingChimes {
        app = context.applicationContext
        queue?.let { return it }
        val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        return SessionStore(context).loadChimes(boot).also { queue = it }
    }

    private fun storeQueue(context: Context, updated: PendingChimes) {
        queue = updated
        SessionStore(context).saveChimes(updated)
    }

    /** Process launch, alarm and handler all claim strikes under the same lock before playback. */
    @Synchronized
    fun resumeChimes(context: Context) {
        val appContext = context.applicationContext
        val pending = loadQueue(appContext)
        val last = pending.strikes.lastOrNull() ?: return
        val now = SystemClock.elapsedRealtime()
        val (due, remaining) = pending.drain(now)
        if (remaining != pending) storeQueue(appContext, remaining)
        if (due.isNotEmpty() || remaining.strikes.isNotEmpty()) {
            acquireWakeLock(appContext, (last.at - now).coerceAtLeast(0) + MAX_CHIME_AUDIO_MILLIS)
        }
        due.forEach { strike ->
            val sequence = strike.sequence
            postStrike(appContext, Bell(strike.soundId, 1), sequence, remaining.strikes.none { it.sequence == sequence })
        }
        armNext(appContext, remaining)
    }

    private fun armNext(context: Context, pending: PendingChimes) {
        handler.removeCallbacksAndMessages(tailToken)
        val next = pending.strikes.firstOrNull()?.at
        if (next != null) {
            val delay = (next - SystemClock.elapsedRealtime()).coerceAtLeast(0)
            handler.postAtTime({ resumeChimes(context) }, tailToken, SystemClock.uptimeMillis() + delay)
        }
        BellAlarmScheduler.scheduleChime(context, next)
    }

    /** Back-compat name used by the UI's "Ring now". */
    fun play(context: Context, bell: Bell) = ring(context, bell)

    @Synchronized
    override fun cancelPending() {
        generation++
        handler.post { lastStart.clear() }
        handler.removeCallbacksAndMessages(pendingToken)
        handler.removeCallbacksAndMessages(tailToken)
        val context = app ?: return
        val pending = queue ?: return
        if (pending.strikes.isNotEmpty()) {
            storeQueue(context, PendingChimes(pending.boot))
            BellAlarmScheduler.scheduleChime(context, null)
        }
    }

    private fun acquireWakeLock(context: Context, timeoutMillis: Long) {
        runCatching {
            synchronized(this) {
                val lock = wakeLock ?: (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
                    .apply { setReferenceCounted(false) }
                    .also { wakeLock = it }
                // Non-reference-counted: re-acquiring extends the timeout to cover the newest bell.
                lock.acquire(timeoutMillis)
            }
        }.onFailure { Log.e(LOG_TAG, "Unable to acquire chime wake lock", it) }
    }

    private fun playSingle(context: Context, bell: Bell, sequence: String, last: Boolean, token: Long) {
        val resId = resolveRawResourceId(context, bell)
        if (resId == null) {
            Log.e(LOG_TAG, "No audio resource for bell sound ${bell.soundId}")
            return
        }
        val audioManager = context.getSystemService(AudioManager::class.java)
        val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(audioAttributes)
            .setAcceptsDelayedFocusGain(false)
            .setWillPauseWhenDucked(false)
            .build()
        // Bells must always ring, so focus is requested (to duck other audio) but a refusal is ignored.
        runCatching { audioManager?.requestAudioFocus(focusRequest) }
        val mediaPlayer = MediaPlayer()
        val playback = ActivePlayback(mediaPlayer, audioManager, focusRequest)
        try {
            context.resources.openRawResourceFd(resId).use { afd ->
                mediaPlayer.setAudioAttributes(audioAttributes)
                mediaPlayer.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mediaPlayer.setOnCompletionListener { teardown(playback) }
            mediaPlayer.setOnErrorListener { _, what, extra ->
                Log.e(LOG_TAG, "MediaPlayer error $what/$extra")
                teardown(playback)
                true
            }
            synchronized(activePlaybacks) { activePlaybacks.add(playback) }
            mediaPlayer.prepare()
            // A cold first player may take longer to prepare than later players. Don't compress
            // the spacing to catch up. A delayed callback must still release its player on Stop.
            val earliest = (lastStart[sequence] ?: -CHIME_SPACING_MILLIS) + CHIME_SPACING_MILLIS
            val delay = earliest - SystemClock.elapsedRealtime()
            if (delay > 0) {
                handler.postDelayed({ startPrepared(playback, sequence, last, token) }, delay)
            } else {
                startPrepared(playback, sequence, last, token)
            }
        } catch (throwable: Throwable) {
            Log.e(LOG_TAG, "Bell playback failed", throwable)
            teardown(playback)
        }
    }

    private fun startPrepared(playback: ActivePlayback, sequence: String, last: Boolean, token: Long) {
        try {
            synchronized(this) {
                if (token != generation) {
                    teardown(playback)
                    return
                }
                playback.mediaPlayer.start()
                if (last) lastStart.remove(sequence) else lastStart[sequence] = SystemClock.elapsedRealtime()
            }
            Log.i(LOG_TAG, "Started chime")
        } catch (failure: Exception) {
            Log.e(LOG_TAG, "Unable to start chime", failure)
            teardown(playback)
        }
    }

    private fun teardown(playback: ActivePlayback) {
        synchronized(activePlaybacks) { activePlaybacks.remove(playback) }
        runCatching { playback.mediaPlayer.release() }
        runCatching { playback.audioManager?.abandonAudioFocusRequest(playback.focusRequest) }
    }

    private fun resolveRawResourceId(context: Context, bell: Bell): Int? {
        bell.sound.resourceCandidates.forEach { candidate ->
            val resId = context.resources.getIdentifier(candidate, "raw", context.packageName)
            if (resId != 0) return resId
        }
        return null
    }

    private data class ActivePlayback(
        val mediaPlayer: MediaPlayer,
        val audioManager: AudioManager?,
        val focusRequest: AudioFocusRequest
    )
}
