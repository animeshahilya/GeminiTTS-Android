package com.animeshahilya.geminitts.ui.main

import android.app.Application
import android.content.SharedPreferences
import android.net.Uri
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.animeshahilya.geminitts.audio.ClarityPreset
import com.animeshahilya.geminitts.data.AppProfile
import com.animeshahilya.geminitts.data.AudioCache
import com.animeshahilya.geminitts.data.BackupRestore
import com.animeshahilya.geminitts.data.Dictionary
import com.animeshahilya.geminitts.data.DictionaryRule
import com.animeshahilya.geminitts.data.GenAiVoices
import com.animeshahilya.geminitts.data.LanguageOverride
import com.animeshahilya.geminitts.data.ReadingStyle
import com.animeshahilya.geminitts.data.RecentSpeech
import com.animeshahilya.geminitts.data.SafeRegex
import com.animeshahilya.geminitts.data.SampleTexts
import com.animeshahilya.geminitts.data.TextOptions
import com.animeshahilya.geminitts.data.TextPipeline
import com.animeshahilya.geminitts.data.TtsPrefs
import com.animeshahilya.geminitts.data.VoicePreset
import com.animeshahilya.geminitts.data.label
import com.animeshahilya.geminitts.data.voiceId
import com.animeshahilya.geminitts.data.withTtsAttribution
import com.animeshahilya.geminitts.engine.PlatformSynth
import com.animeshahilya.geminitts.service.CallerTracker
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.texttospeech.VoiceInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/** If the engine never calls back after a successful speak(), release the UI anyway. */
private const val UTTERANCE_TIMEOUT_MS = 20_000L

sealed interface ModelStatus {
    data object Checking : ModelStatus
    data object Ready : ModelStatus
    data object NeedsDownload : ModelStatus
    data class Downloading(val bytes: Long) : ModelStatus
    data class Unavailable(val reason: String) : ModelStatus
}

data class VoiceChoice(val id: String, val gender: String)

data class LanguageRow(val locale: Locale, val status: ModelStatus = ModelStatus.Checking)

data class AppEntry(val packageName: String, val label: String, val isScreenReader: Boolean)

data class UiState(
    val loading: Boolean = true,
    val error: String? = null,
    val ttsInitFailed: Boolean = false,
    val statusMessage: String? = null,
    /** Monotonic id: lets the UI re-show identical messages and ignore stale dismissals. */
    val statusMessageId: Long = 0L,
    val voices: List<VoiceChoice> = emptyList(),
    val selectedVoice: String? = null,
    val previewingVoiceId: String? = null,
    val languages: List<LanguageRow> = emptyList(),
    val languageOverrides: Map<String, LanguageOverride> = emptyMap(),
    val appProfiles: Map<String, AppProfile> = emptyMap(),
    val knownApps: List<AppEntry> = emptyList(),
    val presets: List<VoicePreset> = emptyList(),
    val activePresetName: String? = null,
    val testLocale: Locale = GenAiVoices.DEFAULT_LOCALE,
    val isDefaultEngine: Boolean = true,
    val speaking: Boolean = false,
    val firstAudioMs: Long? = null,
    val totalMs: Long? = null,
    val styleId: String = ReadingStyle.STANDARD,
    val customStyle: ReadingStyle = ReadingStyle.custom(1f, 1f, 0, 0),
    val baseSpeed: Float = 1f,
    val unlockHigherRate: Boolean = false,
    val boostCallerRateScale: Boolean = false,
    val basePitch: Float = 1f,
    val volumePercent: Int = 100,
    val lockSpeed: Boolean = false,
    val lockPitch: Boolean = false,
    val lockVolume: Boolean = false,
    val clarityPreset: ClarityPreset = ClarityPreset.OFF,
    val levelerEnabled: Boolean = false,
    val trimSilence: Boolean = true,
    val textOptions: TextOptions = TextOptions(),
    val rules: List<DictionaryRule> = emptyList(),
    val cacheEnabled: Boolean = true,
    val autoDownload: Boolean = true,
    val scriptAutoSwitch: Boolean = true,
    val scriptLanguages: Map<String, String> = emptyMap(),
    val cachedPhrases: Int = 0,
    val cachedBytes: Long = 0,
    val sleepStopAtMs: Long = 0L,
    val recentSpeechEnabled: Boolean = false,
    val recentSpeechCount: Int = 0
)

class MainScreenViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    private val prefs = TtsPrefs(application)
    private val cache = AudioCache.get(application)
    private val client = GenAiVoices.client()
    private val google = PlatformSynth(application)
    private var allVoices: List<VoiceInfo> = emptyList()

    private val _state = MutableStateFlow(buildInitialState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var startedAt = 0L
    private val statusSeq = AtomicLong(0L)
    private var firstAudioSeen = false
    private var utteranceSeq = 0L
    private var statusJob: Job? = null
    @Volatile private var activeUtteranceId: String? = null
    private val utteranceLock = Any()
    @Volatile private var activeIsTest = false
    @Volatile private var ttsReady = false
    @Volatile private var pendingTtsAction: Runnable? = null
    @Volatile private var stopGeneration = 0L
    @Volatile private var latestRequestId = 0L
    @Volatile private var utteranceTimeout: Job? = null
    private val tts: TextToSpeech = TextToSpeech(application.withTtsAttribution(), { status ->
        ttsReady = status == TextToSpeech.SUCCESS
        if (!ttsReady) {
            pendingTtsAction = null
            activeUtteranceId = null
            utteranceTimeout?.cancel()
        }
        _state.update { it.copy(ttsInitFailed = !ttsReady) }
        refreshEngineCheck()
        if (ttsReady) {
            val action = synchronized(this) { pendingTtsAction.also { pendingTtsAction = null } }
            action?.run()
        } else {
            // No init callback will ever complete a queued utterance: clear it and the stale state.
            pendingTtsAction = null
            activeUtteranceId = null
            _state.update { it.copy(speaking = false, previewingVoiceId = null) }
        }
    }, application.packageName).apply {
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onAudioAvailable(id: String?, audio: ByteArray?) {
                if (id != null && id == activeUtteranceId && activeIsTest && !firstAudioSeen) {
                    firstAudioSeen = true
                    _state.update { it.copy(firstAudioMs = SystemClock.elapsedRealtime() - startedAt) }
                }
            }
            override fun onDone(id: String?) {
                if (id != null && id == activeUtteranceId) finished(id, activeIsTest)
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id != null && id == activeUtteranceId) finished(id, false)
            }
            override fun onStop(id: String?, interrupted: Boolean) {
                if (id != null && id == activeUtteranceId) finished(id, false)
            }
        })
    }

    // Quick Settings tiles write the same preferences without pausing this Activity.
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        refreshEngineCheck()
        refreshRecentSpeechCount()
    }

    init {
        prefs.addListener(prefsListener)
        refreshCacheStats()
        viewModelScope.launch {
            allVoices = try {
                GenAiVoices.fetch(app, client)
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.localizedMessage ?: "ML Kit error") }
                return@launch
            }
            if (allVoices.isEmpty()) {
                _state.update { it.copy(loading = false, error = "This phone has no on-device GenAI voices.") }
                return@launch
            }
            val choices = allVoices.distinctBy { voiceId(it.name) }
                .map { VoiceChoice(voiceId(it.name), it.gender.name.lowercase()) }
                .sortedBy { it.id }
            val locales = allVoices.map { it.locale }.distinct().sortedBy { it.label() }
            val system = Locale.getDefault()
            _state.update {
                it.copy(
                    loading = false,
                    voices = choices,
                    selectedVoice = prefs.voiceId?.takeIf { id -> choices.any { c -> c.id == id } } ?: choices.first().id,
                    languages = locales.map { locale -> LanguageRow(locale) },
                    // Pixels add Regional-preference extensions (en-US-u-mu-celsius), so compare language and country only.
                    testLocale = locales.firstOrNull { l -> l.language == system.language && l.country == system.country }
                        ?: locales.firstOrNull { l -> l.language == system.language }
                        ?: locales.firstOrNull { l -> l == GenAiVoices.DEFAULT_LOCALE } ?: locales.first()
                )
            }
            launchStatusCheck()
        }
    }

    private fun launchStatusCheck() {
        statusJob?.cancel()
        statusJob = viewModelScope.launch { checkAllStatus() }
    }

    private fun buildInitialState() = UiState(
        rules = prefs.rules,
        cacheEnabled = prefs.cacheEnabled,
        autoDownload = prefs.autoDownload,
        scriptAutoSwitch = prefs.scriptAutoSwitch,
        scriptLanguages = prefs.scriptLanguages,
        styleId = prefs.styleId,
        customStyle = prefs.customStyle,
        baseSpeed = prefs.baseSpeed,
        unlockHigherRate = prefs.unlockHigherRate,
        boostCallerRateScale = prefs.boostCallerRateScale,
        basePitch = prefs.basePitch,
        volumePercent = prefs.volumePercent,
        lockSpeed = prefs.lockSpeed,
        lockPitch = prefs.lockPitch,
        lockVolume = prefs.lockVolume,
        clarityPreset = prefs.clarityPreset,
        levelerEnabled = prefs.levelerEnabled,
        trimSilence = prefs.trimSilence,
        textOptions = prefs.textOptions,
        languageOverrides = prefs.languageOverrides,
        appProfiles = prefs.appProfiles,
        presets = prefs.presets,
        activePresetName = prefs.currentPresetName(),
        sleepStopAtMs = prefs.sleepStopAt(),
        recentSpeechEnabled = prefs.recentSpeechEnabled,
        recentSpeechCount = RecentSpeech.items().size
    )

    private fun voiceIn(locale: Locale): VoiceInfo? {
        val inLocale = allVoices.filter { it.locale == locale }
        val choice = prefs.languageOverrideFor(locale)?.voiceId ?: _state.value.selectedVoice
        return inLocale.firstOrNull { voiceId(it.name) == choice } ?: inLocale.firstOrNull()
    }

    private fun setStatus(locale: Locale, status: ModelStatus) = _state.update { s ->
        s.copy(languages = s.languages.map { if (it.locale == locale) it.copy(status = status) else it })
    }

    private suspend fun checkAllStatus() = coroutineScope {
        google.forget()
        // One ML Kit round trip per language takes about 120 ms; asking all at once fills the list in one.
        // The first check runs alone so the engine's voice list is read once, not once per language.
        var primed = false
        for (row in _state.value.languages) {
            val voice = voiceIn(row.locale) ?: continue
            if (!primed) {
                setStatus(row.locale, statusOf(voice))
                primed = true
            } else {
                launch { setStatus(row.locale, statusOf(voice)) }
            }
        }
    }

    private suspend fun statusOf(voice: VoiceInfo): ModelStatus {
        if (withContext(Dispatchers.IO) { google.installedVoice(voice.name) } != null) return ModelStatus.Ready
        return try {
            when (withContext(Dispatchers.IO) { client.checkStatus(voice) }) {
                FeatureStatus.AVAILABLE -> ModelStatus.Unavailable("downloaded, but Google can't use it yet")
                FeatureStatus.DOWNLOADABLE -> ModelStatus.NeedsDownload
                FeatureStatus.DOWNLOADING -> ModelStatus.Downloading(0)
                else -> ModelStatus.Unavailable("not available on this phone")
            }
        } catch (e: Exception) {
            ModelStatus.Unavailable(e.localizedMessage ?: "status check failed")
        }
    }

    fun voicesInLocale(locale: Locale): List<VoiceChoice> {
        val inLocale = allVoices.filter { it.locale == locale }
            .distinctBy { voiceId(it.name) }
            .map { VoiceChoice(voiceId(it.name), it.gender.name.lowercase()) }
            .sortedBy { it.id }
        return inLocale.ifEmpty { _state.value.voices }
    }

    fun selectVoice(id: String) {
        prefs.voiceId = id
        _state.update { it.copy(selectedVoice = id, activePresetName = prefs.currentPresetName()) }
        launchStatusCheck()
    }

    fun previewVoice(id: String) {
        if (_state.value.ttsInitFailed) return
        if (_state.value.previewingVoiceId == id) {
            stop()
            return
        }
        val locale = _state.value.testLocale
        val targetEntry = prefs.voicesFor(locale, id).firstOrNull { it.id == id }
            ?: prefs.voicesAnyLanguage(id).firstOrNull { it.id == id }
            ?: prefs.voicesFor(locale, id).firstOrNull()
        val effectiveLocale = targetEntry?.locale ?: locale
        startedAt = SystemClock.elapsedRealtime()
        firstAudioSeen = false
        _state.update { it.copy(speaking = true, previewingVoiceId = id, firstAudioMs = null, totalMs = null) }
        speakWhenReady(effectiveLocale, targetEntry?.name, SampleTexts.forLocale(effectiveLocale), "preview_$id")
    }

    fun download(locale: Locale) {
        val voice = voiceIn(locale) ?: return
        viewModelScope.launch {
            setStatus(locale, ModelStatus.Downloading(0))
            try {
                client.download(voice).collect { status ->
                    when (status) {
                        is DownloadStatus.DownloadProgress -> setStatus(locale, ModelStatus.Downloading(status.totalBytesDownloaded))
                        is DownloadStatus.DownloadCompleted -> {
                            google.forget()
                            setStatus(locale, statusOf(voice))
                        }
                        is DownloadStatus.DownloadFailed ->
                            setStatus(locale, ModelStatus.Unavailable(status.e.localizedMessage ?: "Download failed"))
                        else -> Unit
                    }
                }
            } catch (e: Exception) {
                setStatus(locale, ModelStatus.Unavailable(e.localizedMessage ?: "Download failed"))
            }
        }
    }

    fun setStyle(id: String) {
        prefs.styleId = id
        _state.update { it.copy(styleId = id, activePresetName = prefs.currentPresetName()) }
    }

    fun setCustomStyle(style: ReadingStyle) {
        prefs.customStyle = style
        _state.update { it.copy(customStyle = style, activePresetName = prefs.currentPresetName()) }
    }

    fun setBaseSpeed(v: Float) {
        prefs.baseSpeed = v
        _state.update { it.copy(baseSpeed = prefs.baseSpeed, activePresetName = prefs.currentPresetName()) }
    }

    fun setUnlockHigherRate(enabled: Boolean) {
        prefs.unlockHigherRate = enabled
        _state.update {
            it.copy(
                unlockHigherRate = enabled,
                baseSpeed = prefs.baseSpeed,
                activePresetName = prefs.currentPresetName()
            )
        }
    }

    fun setBoostCallerRateScale(enabled: Boolean) {
        prefs.boostCallerRateScale = enabled
        _state.update { it.copy(boostCallerRateScale = enabled) }
    }

    fun setScriptAutoSwitch(enabled: Boolean) {
        prefs.scriptAutoSwitch = enabled
        _state.update { it.copy(scriptAutoSwitch = enabled) }
    }

    fun setScriptLanguage(script: String, localeTag: String?) {
        prefs.setScriptLanguage(script, localeTag)
        _state.update { it.copy(scriptLanguages = prefs.scriptLanguages) }
    }

    fun setBasePitch(v: Float) {
        prefs.basePitch = v
        _state.update { it.copy(basePitch = prefs.basePitch, activePresetName = prefs.currentPresetName()) }
    }

    fun setVolumePercent(v: Int) {
        prefs.volumePercent = v
        _state.update { it.copy(volumePercent = prefs.volumePercent, activePresetName = prefs.currentPresetName()) }
    }

    fun setLockSpeed(v: Boolean) {
        prefs.lockSpeed = v
        _state.update { it.copy(lockSpeed = v, activePresetName = prefs.currentPresetName()) }
    }

    fun setLockPitch(v: Boolean) {
        prefs.lockPitch = v
        _state.update { it.copy(lockPitch = v, activePresetName = prefs.currentPresetName()) }
    }

    fun setLockVolume(v: Boolean) {
        prefs.lockVolume = v
        _state.update { it.copy(lockVolume = v, activePresetName = prefs.currentPresetName()) }
    }

    fun setClarity(preset: ClarityPreset) {
        prefs.clarityPreset = preset
        _state.update { it.copy(clarityPreset = preset, activePresetName = prefs.currentPresetName()) }
    }

    fun setLeveler(enabled: Boolean) {
        prefs.levelerEnabled = enabled
        _state.update { it.copy(levelerEnabled = enabled, activePresetName = prefs.currentPresetName()) }
    }

    fun setTrimSilence(enabled: Boolean) {
        prefs.trimSilence = enabled
        _state.update { it.copy(trimSilence = enabled) }
    }

    fun updateTextOptions(transform: (TextOptions) -> TextOptions) {
        val next = transform(_state.value.textOptions)
        prefs.textOptions = next
        _state.update { it.copy(textOptions = next, activePresetName = prefs.currentPresetName()) }
    }

    fun previewTextTransform(input: String, useDictionaryOnly: Boolean = false): String {
        val lang = _state.value.testLocale.toLanguageTag()
        return if (useDictionaryOnly) {
            prefs.dictionary.apply(input, lang).toString()
        } else {
            TextPipeline.process(input, _state.value.textOptions, prefs.dictionary, lang).toString()
        }
    }

    fun setLanguageOverride(override: LanguageOverride) {
        prefs.setLanguageOverride(override)
        _state.update { it.copy(languageOverrides = prefs.languageOverrides) }
        launchStatusCheck()
    }

    fun setAppProfile(profile: AppProfile) {
        prefs.setAppProfile(profile)
        _state.update { it.copy(appProfiles = prefs.appProfiles) }
        refreshApps()
    }

    fun refreshApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val seen = prefs.seenApps
            val profiles = prefs.appProfiles.keys
            val discovered = CallerTracker.discoverableApps(app)
            val spokenPkgs = CallerTracker.spokenAccessibilityPackages(app)
            val merged = LinkedHashMap<String, AppEntry>()
            for ((pkg, label) in discovered) {
                merged[pkg] = AppEntry(pkg, label, pkg in spokenPkgs)
            }
            for (pkg in seen + profiles) {
                if (pkg !in merged) {
                    merged[pkg] = AppEntry(pkg, CallerTracker.appLabel(app, pkg), pkg in spokenPkgs)
                }
            }
            val sorted = merged.values.sortedWith(compareBy({ !it.isScreenReader }, { it.packageName !in profiles }, { it.label.lowercase() }))
            _state.update { it.copy(knownApps = sorted) }
        }
    }

    /** Publishes a fresh id even when the text is unchanged, so every occurrence is shown. */
    private fun setStatusMessage(text: String) {
        val id = statusSeq.incrementAndGet()
        _state.update { it.copy(statusMessage = text, statusMessageId = id) }
    }

    fun savePreset(name: String) {
        val saved = prefs.savePreset(name) ?: return
        val id = statusSeq.incrementAndGet()
        val message = "Saved preset '${saved.name}'."
        _state.update {
            it.copy(presets = prefs.presets, activePresetName = saved.name, statusMessage = message, statusMessageId = id)
        }
    }

    fun applyPreset(preset: VoicePreset) {
        val targetVoice = preset.voiceId ?: _state.value.voices.firstOrNull()?.id
        val voiceChanged = targetVoice != _state.value.selectedVoice
        prefs.applyPreset(preset)
        syncPrefsToState("Applied preset '${preset.name}'.")
        if (voiceChanged) launchStatusCheck()
    }

    /** Null means "keep the current message"; resolving it inside update avoids a snackbar race. */
    private fun syncPrefsToState(message: String? = null) {
        val messageId = if (message != null) statusSeq.incrementAndGet() else null
        _state.update { current ->
            val resolvedVoice = prefs.voiceId?.takeIf { id ->
                current.voices.isEmpty() || current.voices.any { it.id == id }
            } ?: current.voices.firstOrNull()?.id ?: current.selectedVoice
            buildInitialState().copy(
                loading = current.loading,
                error = current.error,
                voices = current.voices,
                selectedVoice = resolvedVoice,
                languages = current.languages,
                knownApps = current.knownApps,
                testLocale = current.testLocale,
                isDefaultEngine = current.isDefaultEngine,
                speaking = current.speaking,
                previewingVoiceId = current.previewingVoiceId,
                firstAudioMs = current.firstAudioMs,
                totalMs = current.totalMs,
                cachedPhrases = current.cachedPhrases,
                cachedBytes = current.cachedBytes,
                ttsInitFailed = current.ttsInitFailed,
                statusMessage = message ?: current.statusMessage,
                statusMessageId = messageId ?: current.statusMessageId
            )
        }
    }

    fun deletePreset(name: String) {
        prefs.deletePreset(name)
        _state.update { it.copy(presets = prefs.presets, activePresetName = prefs.currentPresetName()) }
    }

    fun armSleepTimer(minutes: Int) {
        val at = if (minutes <= 0) { prefs.clearSleepTimer(); 0L } else prefs.armSleepTimer(minutes)
        val id = statusSeq.incrementAndGet()
        val message = if (at == 0L) "Sleep timer turned off." else "Reading apps will pause in $minutes minutes."
        _state.update { it.copy(sleepStopAtMs = at, statusMessage = message, statusMessageId = id) }
    }

    fun setRecentSpeechEnabled(enabled: Boolean) {
        prefs.recentSpeechEnabled = enabled
        if (!enabled) RecentSpeech.clear()
        _state.update {
            it.copy(recentSpeechEnabled = enabled, recentSpeechCount = RecentSpeech.items().size)
        }
    }

    fun refreshRecentSpeechCount() {
        _state.update { it.copy(recentSpeechCount = RecentSpeech.items().size) }
    }

    fun setTestLocale(locale: Locale) = _state.update { it.copy(testLocale = locale) }

    fun speak(text: String) {
        if (text.isBlank() || _state.value.ttsInitFailed) return
        startedAt = SystemClock.elapsedRealtime()
        firstAudioSeen = false
        _state.update { it.copy(speaking = true, previewingVoiceId = null, firstAudioMs = null, totalMs = null) }
        val locale = _state.value.testLocale
        val targetVoice = prefs.voiceFor(locale)?.name
        speakWhenReady(locale, targetVoice, text, "test")
    }

    private fun speakWhenReady(locale: Locale, voiceName: String?, text: String, utteranceId: String) {
        val requestId = ++latestRequestId
        val uniqueId = "${utteranceId}_${++utteranceSeq}"
        val isTest = utteranceId == "test"
        val queuedGeneration = stopGeneration
        // Clear the previous utterance at request time, not when a deferred action finally runs:
        // a late audio callback from the old utterance must not be timed as the new one.
        activeUtteranceId = null
        utteranceTimeout?.cancel()
        if (_state.value.ttsInitFailed) {
            pendingTtsAction = null
            _state.update { it.copy(speaking = false, previewingVoiceId = null, totalMs = null) }
            return
        }
        val action = Runnable {
            // A stop or a newer request must cancel this deferred action.
            if (stopGeneration != queuedGeneration || requestId != latestRequestId) return@Runnable
            activeUtteranceId = uniqueId
            activeIsTest = isTest
            val ttsVoice = voiceName?.let { name ->
                runCatching { tts.voices?.firstOrNull { it.name == name } }.getOrNull()
            }
            tts.language = locale
            if (ttsVoice != null) tts.voice = ttsVoice
            tts.setSpeechRate(1f)
            tts.setPitch(1f)
            // Re-check immediately before the remote call: Stop may have landed during setup.
            if (stopGeneration != queuedGeneration || requestId != latestRequestId) return@Runnable
            val started = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, uniqueId)
            if (started != TextToSpeech.SUCCESS) {
                finished(uniqueId, false)
            } else {
                // A hung engine that never calls back must not leave the UI stuck on "speaking".
                utteranceTimeout = viewModelScope.launch {
                    delay(UTTERANCE_TIMEOUT_MS)
                    finished(uniqueId, false)
                }
            }
        }
        if (ttsReady) action.run() else pendingTtsAction = action
    }

    fun stop() {
        stopGeneration++
        latestRequestId++
        utteranceTimeout?.cancel()
        pendingTtsAction = null
        activeUtteranceId = null
        activeIsTest = false
        tts.stop()
        _state.update {
            it.copy(speaking = false, previewingVoiceId = null, firstAudioMs = null, totalMs = null)
        }
    }

    private fun finished(id: String, completed: Boolean) {
        // Only the first terminal callback for an utterance may publish timing.
        synchronized(utteranceLock) {
            if (activeUtteranceId != id) return
            activeUtteranceId = null
        }
        utteranceTimeout?.cancel()
        _state.update {
            it.copy(
                speaking = false,
                previewingVoiceId = null,
                totalMs = if (completed) SystemClock.elapsedRealtime() - startedAt else null
            )
        }
        refreshCacheStats()
    }

    fun refreshEngineCheck() {
        syncPrefsToState()
        _state.update { it.copy(isDefaultEngine = tts.defaultEngine == app.packageName) }
    }

    fun setAutoDownload(enabled: Boolean) {
        prefs.autoDownload = enabled
        _state.update { it.copy(autoDownload = enabled) }
    }

    fun setCacheEnabled(enabled: Boolean) {
        prefs.cacheEnabled = enabled
        _state.update { it.copy(cacheEnabled = enabled) }
    }

    fun clearCache() {
        cache.clear()
        _state.update { it.copy(cachedPhrases = 0, cachedBytes = 0) }
    }

    private fun refreshCacheStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val (count, bytes) = cache.stats()
            _state.update { it.copy(cachedPhrases = count, cachedBytes = bytes) }
        }
    }

    /** Adds or replaces a dictionary rule, or returns a human-readable validation error. */
    fun saveRule(existing: DictionaryRule?, updatedRule: DictionaryRule): String? {
        val p = updatedRule.pattern.trim()
        if (p.isEmpty()) return "Enter the word or pattern to replace."
        if (p.length > SafeRegex.MAX_PATTERN) return "Pattern is too long (max ${SafeRegex.MAX_PATTERN} characters)."
        if (updatedRule.replacement.length > DictionaryRule.MAX_REPLACEMENT) {
            return "Replacement is too long (max ${DictionaryRule.MAX_REPLACEMENT} characters)."
        }
        if (updatedRule.isRegex) {
            SafeRegex.validate(p)?.let { return it }
        }
        val clean = updatedRule.copy(pattern = p, language = updatedRule.language.trim())
        if (!clean.isValid()) return "Dictionary rule is invalid."
        // Remove exactly the rule being edited; equal-looking entries in another scope must survive.
        val baseList = _state.value.rules.filterNot { it === existing }
        val next = baseList.filterNot { it.conflictsWith(clean) } + clean
        prefs.rules = next
        _state.update { it.copy(rules = next) }
        return null
    }

    fun removeRule(rule: DictionaryRule) {
        val updated = _state.value.rules.filterNot { it === rule }
        prefs.rules = updated
        _state.update { it.copy(rules = updated) }
    }

    private fun writeTextToUri(uri: Uri, successMessage: String, generate: () -> String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val content = generate()
                app.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(content) }
                    ?: error("Could not open file for writing.")
            }.onSuccess {
                setStatusMessage(successMessage)
            }.onFailure { e ->
                setStatusMessage("Export failed: ${e.localizedMessage}")
            }
        }
    }

    fun exportBackupToUri(uri: Uri) =
        writeTextToUri(uri, "Settings and dictionary exported.") { BackupRestore.exportBackupJson(prefs) }

    private fun readBoundedText(uri: Uri, maxChars: Int = BackupRestore.MAX_IMPORT_CHARS): String {
        val stream = app.contentResolver.openInputStream(uri)?.buffered() ?: error("Could not read selected file.")
        return stream.use { input ->
            // Windows Notepad may save as UTF-16; its byte-order mark says which kind.
            input.mark(2)
            val b0 = input.read()
            val b1 = input.read()
            input.reset()
            val charset = when {
                b0 == 0xFF && b1 == 0xFE -> Charsets.UTF_16LE
                b0 == 0xFE && b1 == 0xFF -> Charsets.UTF_16BE
                else -> Charsets.UTF_8
            }
            if (charset != Charsets.UTF_8) input.skip(2)
            input.bufferedReader(charset).use { reader ->
                val sb = StringBuilder()
                val buf = CharArray(8192)
                while (true) {
                    val n = reader.read(buf)
                    if (n <= 0) break
                    if (sb.length + n > maxChars) error("Selected file exceeds 5 MB limit.")
                    sb.append(buf, 0, n)
                }
                sb.toString()
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val raw = readBoundedText(uri)
                BackupRestore.importBackupJson(prefs, raw)
            }.onSuccess { result ->
                val msg = if (result.skippedRules > 0) {
                    "Backup restored (${result.ruleCount} rules; ${result.skippedRules} invalid skipped)."
                } else {
                    "Backup restored (${result.ruleCount} dictionary rules)."
                }
                syncPrefsToState(msg)
                refreshApps()
                withContext(Dispatchers.Main) { launchStatusCheck() }
            }.onFailure { e ->
                setStatusMessage("Import failed: ${e.localizedMessage}")
            }
        }
    }

    fun exportNvdaDicToUri(uri: Uri) =
        writeTextToUri(uri, "NVDA .dic dictionary exported.") { BackupRestore.formatNvdaDic(prefs.rules) }

    fun importNvdaDicFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val raw = readBoundedText(uri)
                val imported = BackupRestore.parseNvdaDic(raw)
                val merged = prefs.rules.filterNot { existing -> imported.any { it.conflictsWith(existing) } } + imported
                prefs.rules = merged
                imported.size
            }.onSuccess { count ->
                val id = statusSeq.incrementAndGet()
                _state.update {
                    it.copy(rules = prefs.rules, statusMessage = "Imported $count rules from .dic.", statusMessageId = id)
                }
            }.onFailure { e ->
                setStatusMessage("Import failed: ${e.localizedMessage}")
            }
        }
    }

    /** A snackbar that finishes late must not erase a newer message. */
    fun clearStatusMessage(id: Long) = _state.update {
        if (it.statusMessageId == id) it.copy(statusMessage = null) else it
    }

    override fun onCleared() {
        prefs.removeListener(prefsListener)
        pendingTtsAction = null
        tts.shutdown()
        google.shutdown()
        client.close()
    }
}
