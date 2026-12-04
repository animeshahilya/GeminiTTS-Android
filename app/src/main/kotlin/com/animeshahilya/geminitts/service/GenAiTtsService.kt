package com.animeshahilya.geminitts.service

import android.content.ComponentCallbacks2
import android.content.Context
import android.media.AudioFormat
import com.animeshahilya.geminitts.data.withTtsAttribution
import android.os.Bundle
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.speech.tts.Voice
import android.text.Spanned
import android.text.style.LocaleSpan
import android.text.style.TtsSpan
import android.util.Log
import com.animeshahilya.geminitts.audio.LeadingSilenceTrimmer
import com.animeshahilya.geminitts.audio.PcmProcessor
import com.animeshahilya.geminitts.audio.UtteranceOutput
import com.animeshahilya.geminitts.data.AudioCache
import com.animeshahilya.geminitts.data.GenAiVoices
import com.animeshahilya.geminitts.data.ReadingStyle
import com.animeshahilya.geminitts.data.RecentSpeech
import com.animeshahilya.geminitts.data.ScriptDetection
import com.animeshahilya.geminitts.data.TextOptions
import com.animeshahilya.geminitts.data.TextPipeline
import com.animeshahilya.geminitts.data.TextPiece
import com.animeshahilya.geminitts.data.TextPreset
import com.animeshahilya.geminitts.data.TtsPrefs
import com.animeshahilya.geminitts.data.VoiceEntry
import com.animeshahilya.geminitts.data.VoicePlan
import com.animeshahilya.geminitts.data.iso3Country
import com.animeshahilya.geminitts.data.iso3Language
import com.animeshahilya.geminitts.data.resolveVoicePlan
import com.animeshahilya.geminitts.data.splitForPausesWithRanges
import com.animeshahilya.geminitts.engine.PlatformSynth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.InterruptedIOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * The system TTS engine. Applies dictionary & blind-friendly text rules, honors per-language and
 * per-app overrides, sleep timer (never silencing screen readers), recent-speech capture, and
 * streams Google's on-device GenAI voices through Sonic + AudioOptimizer.
 */
class GenAiTtsService : TextToSpeechService() {

    private lateinit var prefs: TtsPrefs
    private lateinit var cache: AudioCache
    private lateinit var synth: PlatformSynth
    private lateinit var wakeLock: PowerManager.WakeLock
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Bumped by onStop; an utterance whose number is stale stops at its next chunk.
    private val generation = AtomicLong()
    private val stopLock = Any()
    @Volatile private var hasSynthesized = false

    // Voice names already downloaded (or tried) in the background since the service started.
    private val downloads: MutableSet<String> = ConcurrentHashMap.newKeySet()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withTtsAttribution())
    }

    override fun onCreate() {
        // super.onCreate() already asks for the default language, so set up first.
        prefs = TtsPrefs(this)
        cache = AudioCache.get(this)
        synth = PlatformSynth(this)
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "StarlingTts:synthesis")
        super.onCreate()
        scope.launch {
            fun warmUp(): Boolean {
                if (hasSynthesized || generation.get() > 0L) return true
                val entry = prefs.voiceFor(Locale.getDefault())
                return synth.warmUp(entry?.name, entry?.locale ?: GenAiVoices.DEFAULT_LOCALE)
            }
            val warmed = warmUp()
            GenAiVoices.refresh(this@GenAiTtsService)
            if (!warmed && !hasSynthesized && generation.get() == 0L && prefs.voices.isNotEmpty()) {
                synth.forget()
                warmUp()
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        synth.shutdown()
        super.onDestroy()
    }

    private fun knownVoices(): List<VoiceEntry> = prefs.voices.ifEmpty { listOf(VoiceEntry("", GenAiVoices.DEFAULT_LOCALE)) }

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int {
        val sameLanguage = knownVoices().filter { it.matches(lang) }
        return when {
            sameLanguage.isEmpty() -> TextToSpeech.LANG_NOT_SUPPORTED
            country.isNullOrEmpty() -> TextToSpeech.LANG_AVAILABLE
            sameLanguage.any { it.matches(lang, country) } -> TextToSpeech.LANG_COUNTRY_AVAILABLE
            else -> TextToSpeech.LANG_AVAILABLE
        }
    }

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int =
        onIsLanguageAvailable(lang, country, variant)

    override fun onGetLanguage(): Array<String> {
        val locale = prefs.voiceFor(Locale.getDefault())?.locale ?: GenAiVoices.DEFAULT_LOCALE
        return arrayOf(locale.iso3Language(), locale.iso3Country(), "")
    }

    override fun onGetVoices(): List<Voice> = prefs.enabledVoices()
        .map { entry ->
            val features = if (synth.installedVoice(entry.name) == null) {
                setOf(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
            } else emptySet()
            Voice(entry.name, entry.locale, Voice.QUALITY_VERY_HIGH, Voice.LATENCY_NORMAL, false, features)
        }

    override fun onIsValidVoiceName(voiceName: String?): Int =
        if (prefs.enabledVoices().any { it.name == voiceName }) TextToSpeech.SUCCESS else TextToSpeech.ERROR

    override fun onLoadVoice(voiceName: String?): Int = onIsValidVoiceName(voiceName)

    override fun onGetDefaultVoiceNameFor(lang: String?, country: String?, variant: String?): String? {
        val visible = prefs.enabledVoices()
        return prefs.voiceFor(lang, country)?.takeIf { it.name in visible.map { v -> v.name } }?.name
            ?: visible.firstOrNull()?.name
    }

    override fun onStop() {
        synchronized(stopLock) { generation.incrementAndGet() }
        // Never hold stopLock across a remote binder call: a slow engine would block every
        // new utterance at its generation read, wedging all synthesis callbacks.
        runCatching { synth.stop() }
    }

    /**
     * Android dispatches onError only from done(): error() alone just stores the status code.
     * Finish the callback so a rejected utterance cannot wedge the caller's queue, but keep
     * the platform-stop rule: a stopped request must not produce a terminal callback.
     */
    private fun fail(callback: SynthesisCallback, cancelled: () -> Boolean, code: Int = TextToSpeech.ERROR_SYNTHESIS) {
        if (cancelled()) return
        callback.error(code)
        if (!callback.hasFinished()) callback.done()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        @Suppress("DEPRECATION")
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) cache.trimMemory()
        @Suppress("DEPRECATION")
        if (level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE) synth.releaseIdle()
    }

    @Suppress("DEPRECATION")
    override fun onLowMemory() {
        super.onLowMemory()
        cache.trimMemory()
        synth.releaseIdle()
    }

    override fun onSynthesizeText(request: SynthesisRequest?, callback: SynthesisCallback?) {
        if (request == null || callback == null) return
        hasSynthesized = true
        val gen = synchronized(stopLock) { generation.get() }
        val cancelled = { generation.get() != gen }

        // Bound untrusted input before any text work or engine round-trips on the binder thread.
        val rawText = (request.charSequenceText ?: "").take(MAX_TEXT_CHARS)
        val caller = CallerTracker.callerPackage(this, request.callerUid)
        // Fail closed: an unresolvable external caller must not bypass the sleep timer.
        if (prefs.isSleepStopped() && !CallerTracker.isSelf(request.callerUid) &&
            !CallerTracker.isSpokenAccessibilityService(this, caller)
        ) {
            fail(callback, cancelled, TextToSpeech.ERROR_SERVICE)
            return
        }
        if (caller != null) prefs.noteSeenApp(caller)
        // A shared-UID caller resolves to no package but is still another app, not this one.
        val isInternalCaller = CallerTracker.isSelf(request.callerUid)

        val appProfile = caller?.let { prefs.appProfiles[it] }

        // Honor a whole-utterance LocaleSpan (e.g. TalkBack's spoken-language switcher).
        val wholeLocale = wholeTextLocale(rawText)
        val reqLang = wholeLocale?.iso3Language() ?: request.language
        val reqCountry = wholeLocale?.iso3Country() ?: request.country

        val basePlan = resolveVoicePlan(
            voices = prefs.voices,
            globalVoiceId = prefs.voiceId,
            appVoiceId = appProfile?.voiceId,
            langOverrideLookup = { locale -> prefs.languageOverrideFor(locale)?.voiceId },
            wholeLocale = wholeLocale,
            reqLang = reqLang,
            reqCountry = reqCountry,
            requestedVoiceName = request.voiceName,
            defaultLocale = GenAiVoices.DEFAULT_LOCALE,
            isInternalCaller = isInternalCaller
        )

        val style = prefs.style(appProfile?.styleId)
        val isExternalCaller = !isInternalCaller
        val rawCallerRate = if ((isExternalCaller && prefs.lockSpeed) || request.speechRate <= 0) 1f else request.speechRate / 100f
        val callerRate = if (isExternalCaller && !prefs.lockSpeed) prefs.scaleCallerRate(rawCallerRate) else rawCallerRate
        val callerPitch = if ((isExternalCaller && prefs.lockPitch) || request.pitch <= 0) 1f else request.pitch / 100f
        val callerVolume = if (isExternalCaller && prefs.lockVolume) 1f else readVolumeParam(request.params)
        val textOpts = prefs.textOptions.applyAppPreset(appProfile?.textPreset ?: TextPreset.INHERIT)

        if (synth.engineVersion != 0L && synth.engineVersion != prefs.engineVersion) {
            cache.clear()
            prefs.engineVersion = synth.engineVersion
        }
        if (cancelled()) return

        val runs = buildSpeechRuns(rawText, basePlan, wholeLocale)
        val output = UtteranceOutput(callback, cancelled)
        var recentRecorded = false
        fun recordOnce(textForRecent: CharSequence) {
            if (!recentRecorded && isExternalCaller) {
                RecentSpeech.record(prefs, textForRecent)
                recentRecorded = true
            }
        }

        val prevPriority = Process.getThreadPriority(Process.myTid())
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) }
        wakeLock.acquire(WAKE_LOCK_MS) // reference-counted; released in finally, bounded by WAKE_LOCK_MS
        val startedAt = SystemClock.elapsedRealtime()
        try {
            var finalResult = PlatformSynth.Result.DONE
            val multiRun = runs.size > 1
            for ((runIdx, run) in runs.withIndex()) {
                if (cancelled()) {
                    finalResult = PlatformSynth.Result.CANCELLED
                    break
                }
                val runPlan = if (runIdx == 0 && run.locale == basePlan.language) {
                    basePlan
                } else {
                    resolveVoicePlan(
                        voices = prefs.voices,
                        globalVoiceId = prefs.voiceId,
                        appVoiceId = appProfile?.voiceId,
                        langOverrideLookup = { locale -> prefs.languageOverrideFor(locale)?.voiceId },
                        wholeLocale = run.locale,
                        reqLang = run.locale.iso3Language(),
                        reqCountry = run.locale.iso3Country(),
                        requestedVoiceName = if (run.locale == basePlan.language) request.voiceName else null,
                        defaultLocale = GenAiVoices.DEFAULT_LOCALE,
                        isInternalCaller = isInternalCaller
                    )
                }
                val language = runPlan.language
                val langOverride = prefs.languageOverrideFor(language)
                val voice = runPlan.firstInstalled { synth.installedVoice(it.name) }

                runPlan.wanted?.let { wanted ->
                    val using = voice?.name?.removeSuffix("-local")
                    if (!using.equals(wanted.name, ignoreCase = true)) downloadLater(wanted)
                }

                val effectiveSpeed = (callerRate * prefs.baseSpeed * style.speed *
                    (langOverride?.speed ?: 1f) * (appProfile?.speed ?: 1f)).coerceIn(0.25f, prefs.maxEffectiveSpeed)
                val effectivePitch = (callerPitch * prefs.basePitch * style.pitch *
                    (langOverride?.pitch ?: 1f) * (appProfile?.pitch ?: 1f)).coerceIn(0.25f, 4f)
                val effectiveVolume = (callerVolume * (prefs.volumePercent / 100f) *
                    (langOverride?.volume ?: 1f) * (appProfile?.volume ?: 1f)).coerceIn(0f, 2f)

                val runRaw = if (!multiRun && run.start == 0 && run.end == rawText.length) {
                    rawText
                } else {
                    rawText.subSequence(run.start, run.end)
                }
                val text = runCatching { TextPipeline.process(runRaw, textOpts, prefs.dictionary, language.toLanguageTag()) }
                    .onFailure { Log.e(TAG, "Text cleanup failed, reading the text as sent", it) }
                    .getOrDefault(runRaw)
                if (text.isBlank()) continue

                val isSingleChar = !multiRun && prefs.levelerEnabled && TextPipeline.isSingleCharacter(text)
                Log.d(
                    TAG,
                    "request ${reqLang}-${reqCountry} ${request.voiceName ?: ""} (caller=${caller ?: "self"}) -> " +
                        "${voice?.name ?: "standard ${language.toLanguageTag()} voice"} speed=$effectiveSpeed vol=$effectiveVolume"
                )

                val hasSpans = text is Spanned && text.getSpans(0, text.length, TtsSpan::class.java).isNotEmpty()
                val key = if (voice != null && prefs.cacheEnabled && !hasSpans) {
                    cache.key(
                        text.toString(),
                        "${voice.name}|${synth.engineVersion}|${style.sentencePauseMs}|${style.paragraphPauseMs}|${textOpts.fingerprint}|${prefs.trimSilence}"
                    )
                } else null
                val cachedClip = key?.let { cache.get(it) }
                val segCallback = output.openSegment(run.start, run.end, text.length)
                val out = PcmProcessor(
                    callback = segCallback,
                    isCancelled = cancelled,
                    speed = effectiveSpeed,
                    pitch = effectivePitch,
                    volume = effectiveVolume,
                    clarity = prefs.clarityPreset,
                    leveler = prefs.levelerEnabled,
                    trimLeadingSilence = prefs.trimSilence && cachedClip == null,
                    isSingleChar = isSingleChar
                )
                if (cachedClip != null) {
                    out.start(cachedClip.sampleRate, cachedClip.channels)
                    out.pcm(cachedClip.pcm)
                    recordOnce(if (multiRun) rawText else text)
                    out.finish(cachedClip.sampleRate)
                    Log.d(TAG, "cache hit, ${voice?.name}, ${SystemClock.elapsedRealtime() - startedAt} ms")
                    emitRunTransitionPause(output, runIdx, runs.lastIndex, runRaw, style, effectiveSpeed)
                    continue
                }

                val maxChunk = if (textOpts.shortChunks) ReadingStyle.SHORT_CHUNK_MAX_CHARS else ReadingStyle.DEFAULT_MAX_CHUNK_CHARS
                val pieces = runCatching {
                    splitForPausesWithRanges(
                        text = text,
                        style = style,
                        splitLineBreaks = style.addsPauses || textOpts.chunkLineBreaks,
                        splitSentences = style.addsPauses || textOpts.chunkSentences,
                        maxChunkChars = maxChunk
                    )
                }.getOrElse { listOf(TextPiece(text, 0, 0, text.length)) }

                finalResult = speak(pieces, voice, language, out, cancelled, key) {
                    recordOnce(if (multiRun) rawText else text)
                }
                if (finalResult == PlatformSynth.Result.FAILED && voice != null && !out.started && !cancelled()) {
                    Log.w(TAG, "GenAI voice ${voice.name} failed, using the standard ${language.toLanguageTag()} voice")
                    synth.forget()
                    finalResult = speak(pieces, null, language, out, cancelled, null) {
                        recordOnce(if (multiRun) rawText else text)
                    }
                }
                if (finalResult != PlatformSynth.Result.DONE) break
                emitRunTransitionPause(output, runIdx, runs.lastIndex, runRaw, style, effectiveSpeed)
            }
            when (finalResult) {
                PlatformSynth.Result.DONE -> if (!cancelled()) output.finish()
                PlatformSynth.Result.FAILED -> fail(callback, cancelled)
                PlatformSynth.Result.CANCELLED -> Unit
            }
        } catch (_: InterruptedIOException) {
            // Stopped by the caller.
        } catch (e: Exception) {
            Log.e(TAG, "Synthesis failed", e)
            fail(callback, cancelled)
        } finally {
            if (wakeLock.isHeld) wakeLock.release()
            runCatching { Process.setThreadPriority(prevPriority) }
        }
    }

    private data class SpeechRun(val start: Int, val end: Int, val locale: Locale)

    private fun buildSpeechRuns(rawText: CharSequence, basePlan: VoicePlan, wholeLocale: Locale?): List<SpeechRun> {
        if (!prefs.scriptAutoSwitch || wholeLocale != null || TextPipeline.looksLikeSsml(rawText)) {
            return listOf(SpeechRun(0, rawText.length, basePlan.language))
        }
        val scriptRuns = ScriptDetection.segment(rawText)
        if (scriptRuns.size <= 1) {
            val single = scriptRuns.firstOrNull()
            val loc = if (single == null || single.isNeutral) {
                basePlan.language
            } else {
                resolveRunLocale(single.script, basePlan.language) ?: basePlan.language
            }
            return listOf(SpeechRun(0, rawText.length, loc))
        }
        val merged = ArrayList<SpeechRun>(scriptRuns.size)
        // GenAI voices read English words themselves, and mixed Indian text is full of them
        // ("मैं office जा रहा हूँ"); a separate English request per word costs Google's ~400 ms
        // start each time and switches voice mid-sentence. Latin inside non-Latin text stays.
        val keepLatin = !ScriptDetection.localeUsesScript(basePlan.language, ScriptDetection.SCRIPT_LATIN) &&
            scriptRuns.any { !it.isNeutral && it.script != ScriptDetection.SCRIPT_LATIN }
        for (sr in scriptRuns) {
            val loc = if (sr.isNeutral || (keepLatin && sr.script == ScriptDetection.SCRIPT_LATIN)) {
                merged.lastOrNull()?.locale ?: basePlan.language
            } else {
                resolveRunLocale(sr.script, basePlan.language) ?: basePlan.language
            }
            val prev = merged.lastOrNull()
            if (prev != null && prev.locale == loc) {
                merged[merged.lastIndex] = prev.copy(end = sr.end)
            } else {
                merged.add(SpeechRun(sr.start, sr.end, loc))
            }
        }
        return merged.ifEmpty { listOf(SpeechRun(0, rawText.length, basePlan.language)) }
    }

    private fun resolveRunLocale(script: String, activeLocale: Locale): Locale? {
        if (ScriptDetection.localeUsesScript(activeLocale, script)) return null
        val scriptPrefs = prefs.scriptLanguages
        val devLocales = deviceLocales()
        val availLocales = prefs.voices.map { it.locale }.distinct()
        val installed = ScriptDetection.resolveLocaleForScript(
            script = script,
            activeLocale = activeLocale,
            scriptLanguages = scriptPrefs,
            deviceLocales = devLocales,
            availableLocales = availLocales,
            isSupported = { loc -> prefs.voiceFor(loc)?.let { synth.installedVoice(it.name) != null } == true }
        )
        if (installed != null) return installed
        return ScriptDetection.resolveLocaleForScript(
            script = script,
            activeLocale = activeLocale,
            scriptLanguages = scriptPrefs,
            deviceLocales = devLocales,
            availableLocales = availLocales,
            isSupported = { loc ->
                synth.isLanguageInstalled(loc) ||
                    availLocales.any { it.language.equals(loc.language, ignoreCase = true) }
            }
        )
    }

    private fun deviceLocales(): List<Locale> {
        val list = resources.configuration.locales
        return List(list.size()) { idx -> list[idx] }
    }

    private fun emitRunTransitionPause(
        output: UtteranceOutput,
        runIdx: Int,
        lastIdx: Int,
        runRaw: CharSequence,
        style: ReadingStyle,
        effectiveSpeed: Float
    ) {
        if (runIdx >= lastIdx || !style.addsPauses) return
        val basePause = when {
            runRaw.endsWith('\n') || runRaw.trimEnd(' ', '\t').endsWith('\n') -> style.paragraphPauseMs
            runRaw.trimEnd(' ', '\t', '"', '\'', ')', ']', '”', '’').lastOrNull()?.let { it in ".!?…।。！？؟" } == true ->
                style.sentencePauseMs
            else -> 0
        }
        val scaledPause = (basePause / effectiveSpeed.coerceAtLeast(0.25f)).toInt()
        if (scaledPause > 0) output.emitSilence(scaledPause)
    }

    /** Downloads [entry] in the background, once per voice while the service runs, if the user allows it. */
    private fun downloadLater(entry: VoiceEntry) {
        if (!prefs.autoDownload || !downloads.add(entry.name)) return
        scope.launch {
            val ok = GenAiVoices.download(entry.locale, entry.name)
            Log.d(TAG, "Background download of ${entry.name}: ${if (ok) "done" else "failed"}")
            if (ok) synth.forget()
        }
    }

    /** Synthesizes each piece in turn, with the style's silence after it, forwarding word range markers. */
    private fun speak(
        pieces: List<TextPiece>,
        voice: Voice?,
        language: Locale,
        out: PcmProcessor,
        cancelled: () -> Boolean,
        key: String?,
        onFirstAudio: () -> Unit
    ): PlatformSynth.Result {
        var sampleRate = 24_000
        var channels = 1
        var keep: ByteArrayOutputStream? = key?.let { ByteArrayOutputStream(64 * 1024) }
        var cacheRate = 0
        var cacheChannels = 0
        var sawRangeEvents = false
        var recorded = false
        val pendingRanges = ArrayList<Triple<Int, Int, Int>>(2)
        fun flushPendingRanges() {
            if (pendingRanges.isEmpty()) return
            for ((frame, s, e) in pendingRanges) {
                out.rangeStart(rawFrame = frame, start = s, end = e)
            }
            pendingRanges.clear()
        }
        // [cache] tracks native engine PCM only; inserted silence must not be baked into cached clips.
        fun emit(bytes: ByteArray, cache: Boolean) {
            out.start(sampleRate, channels)
            flushPendingRanges()
            out.pcm(bytes)
            if (!recorded) {
                // Only record speech whose audio actually reached the callback.
                onFirstAudio()
                recorded = true
            }
            if (!cache) return
            val k = keep ?: return
            // Cache whole 16-bit frames at a single native format; a format change disables caching.
            val frameBytes = channels.coerceIn(1, 2) * 2
            val alignedLen = (bytes.size / frameBytes) * frameBytes
            if (alignedLen == 0) return
            if (k.size() + alignedLen > AudioCache.MAX_ENTRY_BYTES) { keep = null; return }
            k.write(bytes, 0, alignedLen)
        }
        val startedAt = SystemClock.elapsedRealtime()
        var firstAudioMs = -1L
        var lastAudioAt = startedAt
        var maxGapMs = 0L
        var audioBytes = 0L
        var result = PlatformSynth.Result.DONE
        // No piece-count or wall-clock cap: synthesis waits on playback, so a long article takes
        // as long as it takes to hear. PlatformSynth gives up on a piece the engine stalls on.
        for ((index, piece) in pieces.withIndex()) {
            pendingRanges.clear()
            if (index > 0) out.resetLeadingTrim()
            result = synth.synthesize(piece.text, voice, language, cancelled) { event ->
                when (event) {
                    is PlatformSynth.Event.Begin -> {
                        if (event.format != AudioFormat.ENCODING_PCM_16BIT) {
                            throw IllegalStateException("Engine sent audio format ${event.format}, only 16-bit PCM is supported")
                        }
                        if (event.sampleRate <= 0 || event.channels !in 1..2) {
                            throw IllegalStateException("Engine sent invalid audio format ${event.sampleRate} Hz x${event.channels}")
                        }
                        sampleRate = event.sampleRate
                        channels = event.channels
                        // Mixed native formats cannot be stored as one cached clip.
                        if (cacheRate != sampleRate || cacheChannels != channels) {
                            if (cacheRate != 0 && keep != null) keep = null
                            cacheRate = sampleRate
                            cacheChannels = channels
                        }
                    }
                    is PlatformSynth.Event.Audio -> {
                        val now = SystemClock.elapsedRealtime()
                        if (firstAudioMs < 0) {
                            firstAudioMs = now - startedAt
                        } else {
                            maxGapMs = maxOf(maxGapMs, now - lastAudioAt)
                        }
                        lastAudioAt = now
                        audioBytes += event.bytes.size
                        emit(event.bytes, cache = true)
                    }
                    is PlatformSynth.Event.Range -> {
                        sawRangeEvents = true
                        val rStart = piece.localStart + event.start
                        val rEnd = piece.localStart + event.end
                        if (out.started) {
                            out.rangeStart(rawFrame = event.frame, start = rStart, end = rEnd)
                        } else {
                            pendingRanges += Triple(event.frame, rStart, rEnd)
                        }
                    }
                    else -> Unit
                }
            }
            if (result != PlatformSynth.Result.DONE) break
            if (piece.pauseMs > 0 && out.started) {
                val pauseFrames = (sampleRate.toLong() * piece.pauseMs / 1000L).toInt().coerceAtLeast(0)
                if (pauseFrames > 0) emit(ByteArray(pauseFrames * channels * 2), cache = false)
            }
        }
        Log.d(
            TAG, "${voice?.name ?: "default voice"}: $result, ${pieces.size} piece(s), first audio $firstAudioMs ms, " +
                "longest gap $maxGapMs ms, ${if (sampleRate > 0 && channels > 0) audioBytes * 1000 / (sampleRate * 2L * channels) else 0} ms of audio " +
                "in ${SystemClock.elapsedRealtime() - startedAt} ms"
        )
        if (result == PlatformSynth.Result.DONE) {
            out.finish(sampleRate)
            val audio = keep
            if (key != null && !sawRangeEvents && audio != null && !cancelled()) {
                val rawBytes = audio.toByteArray()
                val stored = if (prefs.trimSilence) {
                    LeadingSilenceTrimmer.trimClip(rawBytes, cacheRate.takeIf { it > 0 } ?: sampleRate, cacheChannels.takeIf { it > 0 } ?: channels, trimLead = true, trimTail = true)
                } else rawBytes
                if (stored.isNotEmpty()) cache.put(key, AudioCache.Clip(cacheRate.takeIf { it > 0 } ?: sampleRate, cacheChannels.takeIf { it > 0 } ?: channels, stored))
            }
        }
        return result
    }

    @Suppress("DEPRECATION")
    private fun readVolumeParam(params: Bundle?): Float {
        if (params == null) return 1f
        val v = params.get(TextToSpeech.Engine.KEY_PARAM_VOLUME) ?: return 1f
        val parsed = when (v) {
            is Number -> v.toFloat()
            is String -> v.toFloatOrNull() ?: 1f
            else -> 1f
        }
        return if (parsed.isFinite()) parsed.coerceIn(0f, 1f) else 1f
    }

    private fun wholeTextLocale(cs: CharSequence): Locale? {
        if (cs !is Spanned) return null
        var first = 0
        var last = cs.length
        while (first < last && cs[first].isWhitespace()) first++
        while (last > first && cs[last - 1].isWhitespace()) last--
        if (first == last) return null
        return cs.getSpans(0, cs.length, LocaleSpan::class.java)
            .firstOrNull { it.locale != null && cs.getSpanStart(it) <= first && cs.getSpanEnd(it) >= last }
            ?.locale
    }

    companion object {
        private const val TAG = "GenAiTtsService"
        private const val MAX_TEXT_CHARS = 20_000
        // Only a backstop: the lock is released as soon as the utterance ends.
        private const val WAKE_LOCK_MS = 30 * 60_000L
    }
}
