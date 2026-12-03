package com.animeshahilya.geminitts.engine

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import com.animeshahilya.geminitts.data.withTtsAttribution
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Streams audio out of the phone's own TTS engine (Google Speech Services when installed) without
 * playing it.
 *
 * ML Kit's on-device GenAI voices are ordinary Google TTS voices: ML Kit picks the engine voice
 * whose name, minus "-local", matches the ML Kit voice name, then calls speak(). speak() plays the
 * audio itself, so a TTS service built on ML Kit plays every utterance twice. synthesizeToFile()
 * into /dev/null delivers the same audio through onAudioAvailable, as fast as it is made, with no
 * playback.
 *
 * Requests run one at a time ([synthesize] holds [lock]); [stop] and [shutdown] may come from any thread.
 */
class PlatformSynth(context: Context) {

    sealed interface Event {
        data class Begin(val sampleRate: Int, val format: Int, val channels: Int) : Event
        class Audio(val bytes: ByteArray) : Event
        data class Range(val start: Int, val end: Int, val frame: Int) : Event
        data object Done : Event
        data object Failed : Event
    }

    enum class Result { DONE, CANCELLED, FAILED }

    private val appContext = context.applicationContext.withTtsAttribution()
    val enginePackage: String? = pickEngine(appContext)

    private val lock = ReentrantLock()
    private val queues = ConcurrentHashMap<String, LinkedBlockingQueue<Event>>()
    private val ids = AtomicLong()
    // Daemon workers keep a hung engine call off the caller's binder thread. Hung calls stay on
    // their own daemon thread, so later requests are never queued behind them.
    private val remoteExecutor = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "StarlingTTS-remote").apply { isDaemon = true }
    }

    @Volatile private var tts: TextToSpeech? = null
    private class Connection(val latch: CountDownLatch) {
        @Volatile var connected: Boolean = false
    }
    @Volatile private var connection = Connection(CountDownLatch(1))

    /**
     * The engine's version code, read on every (re)connection. Updating Google's engine breaks the connection,
     * so a newer version shows up here on the next utterance.
     */
    @Volatile var engineVersion = 0L
        private set
    private var currentVoice: Voice? = null
    private var currentLanguage: Locale? = null
    private var sink = File("/dev/null")

    // Installed engine voices by ML Kit name ("hi-in-x-star02"), refreshed at most every MISS_RECHECK_MS
    // so a voice that finishes downloading is picked up. Also read from binder threads (onGetVoices).
    private data class InstalledVoices(val voices: Map<String, Voice>, val atMs: Long)
    @Volatile private var installedSnapshot = InstalledVoices(emptyMap(), 0L)

    /** Runs a remote-engine call with a hard timeout; null means timed out or failed. */
    private fun <T> remote(timeoutMs: Long, block: () -> T): T? {
        val future = remoteExecutor.submit(block)
        return try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            future.cancel(true)
            Log.w(TAG, "Engine call timed out after ${timeoutMs} ms")
            null
        } catch (e: Exception) {
            Log.w(TAG, "Engine call failed: ${e.localizedMessage}")
            null
        }
    }

    private fun connect() {
        remote(BIND_TIMEOUT_MS) { tts?.shutdown() }
        tts = null
        currentVoice = null
        currentLanguage = null
        val current = Connection(CountDownLatch(1))
        connection = current
        val pkg = enginePackage
        engineVersion = pkg?.let { p ->
            runCatching { PackageInfoCompat.getLongVersionCode(appContext.packageManager.getPackageInfo(p, 0)) }.getOrNull()
        } ?: 0L
        if (pkg == null) {
            current.latch.countDown()
            tts = null
            return
        }
        val created = remote(BIND_TIMEOUT_MS) {
            TextToSpeech(appContext, { status ->
                current.connected = status == TextToSpeech.SUCCESS
                current.latch.countDown()
            }, pkg).apply { setOnUtteranceProgressListener(listener) }
        }
        if (created == null) current.latch.countDown() // unblock awaitReady with connected == false
        tts = created
    }

    private fun awaitReady(): Boolean {
        val current = connection
        return current.latch.await(CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS) && current.connected
    }

    private fun post(id: String?, event: Event) {
        id?.let { queues[it]?.offer(event) }
    }

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(id: String?) {}
        override fun onBeginSynthesis(id: String?, sampleRate: Int, format: Int, channels: Int) =
            post(id, Event.Begin(sampleRate, format, channels))
        override fun onAudioAvailable(id: String?, audio: ByteArray) = post(id, Event.Audio(audio))
        override fun onRangeStart(id: String?, start: Int, end: Int, frame: Int) =
            post(id, Event.Range(start, end, frame))
        override fun onDone(id: String?) = post(id, Event.Done)
        @Deprecated("Deprecated in Java")
        override fun onError(id: String?) = post(id, Event.Failed)
        override fun onError(id: String?, errorCode: Int) = post(id, Event.Failed)
        override fun onStop(id: String?, interrupted: Boolean) = post(id, Event.Failed)
    }

    // Must come after every property above: Kotlin runs initializers in order, and connect() uses listener.
    init {
        connect()
    }

    /**
     * The engine voice for an ML Kit GenAI voice name, or null when it is missing or not downloaded.
     * One engine voice-list call covers every name, and a miss refreshes it at most every 30 s.
     */
    fun installedVoice(name: String?): Voice? {
        if (name.isNullOrBlank()) return null
        val snapshot = installedSnapshot
        snapshot.voices[name.lowercase()]?.let { return it }
        val updated = maybeRefreshVoices(snapshot) ?: return null
        updated[name.lowercase()]?.let { return it }
        return null
    }

    /** True when the remote engine currently has any installed voice for [locale]. */
    fun isLanguageInstalled(locale: Locale): Boolean {
        val targetLang = locale.language
        if (targetLang.isBlank()) return false
        val snapshot = installedSnapshot
        if (snapshot.voices.values.any { it.locale.language.equals(targetLang, ignoreCase = true) }) {
            return true
        }
        val updated = maybeRefreshVoices(snapshot) ?: return false
        return updated.values.any { it.locale.language.equals(targetLang, ignoreCase = true) }
    }

    private fun maybeRefreshVoices(snapshot: InstalledVoices): Map<String, Voice>? {
        val now = SystemClock.elapsedRealtime()
        if (snapshot.atMs != 0L && now - snapshot.atMs < MISS_RECHECK_MS) return null
        if (tts == null && enginePackage != null && lock.tryLock()) {
            try {
                if (tts == null) connect()
            } finally {
                lock.unlock()
            }
        }
        if (!awaitReady()) return null
        val voices = remote(BIND_TIMEOUT_MS) { tts?.voices } ?: return null
        if (voices.isEmpty()) return null
        // Publish map and timestamp as one immutable snapshot so readers never see a fresh map
        // paired with a stale "recent miss" timestamp.
        val installed = voices
            .filter { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
            .associateBy { it.name.removeSuffix("-local").lowercase() }
        installedSnapshot = InstalledVoices(installed, now)
        return installed
    }

    /** Re-reads the installed voices on the next lookup, e.g. after one stopped working. */
    fun forget() {
        installedSnapshot = InstalledVoices(emptyMap(), 0L)
    }

    /**
     * Synthesizes [text] with [voice], or with the engine's default voice for [language] when null, handing
     * [Event.Begin] and [Event.Audio] to [onEvent] on the calling thread. Blocks until done.
     */
    fun synthesize(
        text: CharSequence,
        voice: Voice?,
        language: Locale,
        isCancelled: () -> Boolean,
        onEvent: (Event) -> Unit
    ): Result = lock.withLock {
        if (tts == null && enginePackage != null) connect()
        repeat(2) { attempt ->
            val engine = tts
            if (engine != null && awaitReady()) {
                val started = start(engine, text, voice, language)
                if (started != null) return@withLock pump(started, isCancelled, onEvent)
            }
            if (attempt == 0 && enginePackage != null) {
                Log.w(TAG, "Engine $enginePackage not answering, reconnecting")
                connect()
            }
        }
        Result.FAILED
    }

    /**
     * Google loads a voice model per connection, about 700 ms on a Galaxy S25 Ultra, on the first
     * request. Speaking one short word right away, audio thrown away, keeps that load off the first
     * real utterance. Any request arriving meanwhile waits for it on [lock].
     */
    /** Returns true when the GenAI voice was warmed up, false for the standard voice or a failure. */
    fun warmUp(voiceName: String?, language: Locale): Boolean {
        val voice = installedVoice(voiceName)
        // A slow warm-up must not hold [lock] away from real utterances for the full stall budget.
        val deadline = SystemClock.elapsedRealtime() + WARMUP_TIMEOUT_MS
        val result = synthesize("OK", voice, language, { SystemClock.elapsedRealtime() > deadline }) {}
        Log.d(TAG, "Warmed up ${voice?.name ?: "default voice"}: $result")
        return voice != null && result == Result.DONE
    }

    /** Queues the request. Returns its event queue, or null when the engine refused it. */
    private fun start(
        engine: TextToSpeech,
        text: CharSequence,
        voice: Voice?,
        language: Locale
    ): Pair<String, LinkedBlockingQueue<Event>>? {
        if (voice != null && voice != currentVoice) {
            if (remote(BIND_TIMEOUT_MS) { engine.setVoice(voice) } != TextToSpeech.SUCCESS) return null
            currentVoice = voice
            currentLanguage = null
        } else if (voice == null && language != currentLanguage) {
            if (remote(BIND_TIMEOUT_MS) { engine.setLanguage(language) } != TextToSpeech.SUCCESS) return null
            currentVoice = null
            currentLanguage = language
        }
        val params = Bundle().apply {
            // Fail instead of silently swapping in another voice, so the cache never mixes voices.
            if (voice != null) putString(DISABLE_VOICE_FALLBACK, "true")
        }
        val id = "u" + ids.incrementAndGet()
        val queue = LinkedBlockingQueue<Event>()
        queues[id] = queue
        var result = remote(BIND_TIMEOUT_MS) { engine.synthesizeToFile(text, params, sink, id) }
            ?: TextToSpeech.ERROR
        if (result != TextToSpeech.SUCCESS && sink.path == "/dev/null") {
            val dpCache = appContext.createDeviceProtectedStorageContext().cacheDir
            sink = File(dpCache, "synth-sink.wav")
            result = remote(BIND_TIMEOUT_MS) { engine.synthesizeToFile(text, params, sink, id) }
                ?: TextToSpeech.ERROR
        }
        if (result != TextToSpeech.SUCCESS) {
            queues.remove(id)
            return null
        }
        return id to queue
    }

    private fun pump(
        started: Pair<String, LinkedBlockingQueue<Event>>,
        isCancelled: () -> Boolean,
        onEvent: (Event) -> Unit
    ): Result {
        val (id, queue) = started
        try {
            var idleMs = 0L
            while (true) {
                if (isCancelled()) return Result.CANCELLED
                val event = queue.poll(POLL_MS, TimeUnit.MILLISECONDS)
                if (event == null) {
                    idleMs += POLL_MS
                    if (idleMs >= STALL_TIMEOUT_MS) {
                        Log.w(TAG, "Engine stalled, giving up on utterance")
                        remote(BIND_TIMEOUT_MS) { tts?.stop() }
                        return Result.FAILED
                    }
                    continue
                }
                idleMs = 0
                when (event) {
                    Event.Done -> return Result.DONE
                    Event.Failed -> return if (isCancelled()) Result.CANCELLED else Result.FAILED
                    else -> onEvent(event)
                }
            }
        } finally {
            queues.remove(id)
        }
    }

    fun stop() {
        remote(BIND_TIMEOUT_MS) { tts?.stop() }
    }

    /** Shuts down the remote TTS connection asynchronously when idle to avoid main-thread ANRs on memory trim. */
    fun releaseIdle(): Boolean {
        if (!lock.tryLock()) return false
        val active = try {
            val current = tts ?: return false
            tts = null
            currentVoice = null
            currentLanguage = null
            current
        } finally {
            lock.unlock()
        }
        remoteExecutor.execute { runCatching { active.shutdown() } }
        return true
    }

    fun shutdown() {
        remote(BIND_TIMEOUT_MS) { tts?.shutdown() }
        tts = null
        if (sink.path != "/dev/null") runCatching { sink.delete() }
    }

    companion object {
        private const val TAG = "PlatformSynth"
        const val GOOGLE_TTS = "com.google.android.tts"
        private const val DISABLE_VOICE_FALLBACK = "com.google.android.tts:DisableVoiceSelectionFallback"
        private const val CONNECT_TIMEOUT_MS = 3_000L
        private const val BIND_TIMEOUT_MS = 5_000L
        private const val WARMUP_TIMEOUT_MS = 2_000L
        private const val POLL_MS = 20L
        private const val STALL_TIMEOUT_MS = 15_000L
        private const val MISS_RECHECK_MS = 30_000L

        /** Google's engine when installed, else any other engine that isn't this app. */
        fun pickEngine(context: Context): String? {
            val engines = context.packageManager
                .queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0)
                .map { it.serviceInfo.packageName }
                .filter { it != context.packageName }
            return engines.firstOrNull { it == GOOGLE_TTS } ?: engines.firstOrNull()
        }
    }
}
