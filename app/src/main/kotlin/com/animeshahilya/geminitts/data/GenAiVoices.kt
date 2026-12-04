package com.animeshahilya.geminitts.data

import android.content.Context
import android.os.Build
import android.util.Log
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.texttospeech.SpeechSynthesis
import com.google.mlkit.genai.texttospeech.SpeechSynthesizer
import com.google.mlkit.genai.texttospeech.VoiceInfo
import com.google.mlkit.genai.texttospeech.speechSynthesizerOptions
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * ML Kit is only used to find out which on-device GenAI voices exist and to download them.
 * Speaking goes through [com.animeshahilya.geminitts.engine.PlatformSynth].
 */
object GenAiVoices {

    /** Used until the voices are known. */
    val DEFAULT_LOCALE: Locale = Locale.US

    /** The languages Google documents for the GenAI voices. */
    val LOCALES: List<Locale> = (
        "ar-XA da-DK de-DE en-GB en-US es-ES es-US fr-CA fr-FR hi-IN id-ID it-IT ja-JP ko-KR " +
            "nb-NO nl-NL pl-PL pt-BR ru-RU sv-SE tr-TR"
        ).split(' ').map(Locale::forLanguageTag)

    fun client(): SpeechSynthesizer = SpeechSynthesis.getClient(speechSynthesizerOptions(DEFAULT_LOCALE) {})

    /** Lists the voices of every language and stores them in [TtsPrefs] for the service. */
    suspend fun fetch(context: Context, client: SpeechSynthesizer): List<VoiceInfo> {
        // Each language is its own ML Kit round trip (about 150 ms on a Pixel 11 Pro); ask for all at once.
        val voices = coroutineScope {
            LOCALES.map { locale ->
                async {
                    try {
                        client.getSupportedVoices(locale)
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        Log.w(TAG, "No voices for ${locale.toLanguageTag()}", e)
                        emptyList()
                    }
                }
            }.awaitAll()
        }.flatten().distinctBy { it.name to it.locale }
        if (voices.isNotEmpty()) {
            TtsPrefs(context).voices = voices.map { VoiceEntry(it.name, it.locale, it.gender.name.lowercase()) }
        }
        return voices
    }

    /**
     * Refreshes the stored list with a short-lived client, then asks ML Kit for the status of each language's
     * chosen voice, as the app's screen does. On the S25 Ultra the voices only spoke after the app had been
     * opened, so the service repeats the app's ML Kit calls when it starts.
     */
    suspend fun refresh(context: Context) {
        try {
            client().use { client ->
                val voices = fetch(context, client)
                val prefs = TtsPrefs(context)
                coroutineScope {
                    for (locale in voices.map { it.locale }.distinct()) {
                        val name = prefs.voiceFor(locale)?.name ?: continue
                        val voice = voices.firstOrNull { it.name == name } ?: continue
                        launch {
                            val status = runCatching { client.checkStatus(voice) }.getOrNull()
                            Log.d(TAG, "${voice.name}: status $status")
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not list GenAI voices", e)
        }
    }

    /** Downloads the voice called [name] in [locale] with a short-lived client; true once it is on the phone. */
    suspend fun download(locale: Locale, name: String): Boolean = try {
        client().use { client ->
            val voice = client.getSupportedVoices(locale).firstOrNull { it.name == name } ?: return false
            var done = false
            client.download(voice).collect { status ->
                when (status) {
                    is DownloadStatus.DownloadCompleted -> done = true
                    is DownloadStatus.DownloadFailed -> Log.w(TAG, "Download of $name failed", status.e)
                    else -> Unit
                }
            }
            done || client.checkStatus(voice) == FeatureStatus.AVAILABLE
        }
    } catch (e: Exception) {
        Log.w(TAG, "Download of $name failed", e)
        false
    }

    private const val TAG = "GenAiVoices"
}

internal const val TTS_ATTRIBUTION_TAG = "tts_playback"

/** Tags audio/TTS contexts with the manifest-declared [TTS_ATTRIBUTION_TAG] on Android 12+. */
fun Context.withTtsAttribution(): Context =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) createAttributionContext(TTS_ATTRIBUTION_TAG)
    else this
