package com.animeshahilya.geminitts

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import com.animeshahilya.geminitts.audio.StreamingResampler
import com.animeshahilya.geminitts.audio.UtteranceOutput
import com.animeshahilya.geminitts.data.BackupRestore
import com.animeshahilya.geminitts.data.Dictionary
import com.animeshahilya.geminitts.data.GenAiVoices
import com.animeshahilya.geminitts.data.PunctuationMode
import com.animeshahilya.geminitts.data.ReadingStyle
import com.animeshahilya.geminitts.data.ScriptDetection
import com.animeshahilya.geminitts.data.TestPassages
import com.animeshahilya.geminitts.data.TextOptions
import com.animeshahilya.geminitts.data.TextPipeline
import com.animeshahilya.geminitts.data.TtsPrefs
import com.animeshahilya.geminitts.data.VoicePreset
import com.animeshahilya.geminitts.data.splitForPausesWithRanges
import com.animeshahilya.geminitts.ui.main.PercentageInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class StarlingFeaturesTest {

    private fun sinePcm16(rate: Int, channels: Int, seconds: Double, freqHz: Double = 440.0): ByteArray {
        val frames = (rate * seconds).toInt()
        val out = ByteArray(frames * channels * 2)
        var b = 0
        for (i in 0 until frames) {
            val s = (sin(2.0 * PI * freqHz * i / rate) * 12000.0).toInt().coerceIn(-32768, 32767)
            for (c in 0 until channels) {
                out[b++] = (s and 0xFF).toByte()
                out[b++] = ((s ushr 8) and 0xFF).toByte()
            }
        }
        return out
    }

    @Test fun streamingResamplerUpsamplesDownsamplesAndAdaptsChannels() {
        val mono16k = sinePcm16(16_000, 1, 0.5)
        val up = StreamingResampler(16_000, 24_000, 1)
        val outUp = ByteArrayOutputStream()
        mono16k.toList().chunked(322).forEach { chunk ->
            outUp.write(up.process(chunk.toByteArray()))
        }
        outUp.write(up.flush())
        val upFrames = outUp.size() / 2
        assertTrue("Expected ~12000 frames, got $upFrames", upFrames in 11980..12020)

        val stereo44k = sinePcm16(44_100, 2, 0.25)
        val down = StreamingResampler(44_100, 24_000, 2)
        val outDown = ByteArrayOutputStream()
        outDown.write(down.process(stereo44k))
        outDown.write(down.flush())
        val downFrames = outDown.size() / 4
        assertTrue("Expected ~6000 stereo frames, got $downFrames", downFrames in 5980..6020)

        val peakMax = byteArrayOf(0xFF.toByte(), 0x7F, 0xFF.toByte(), 0x7F)
        val mono = StreamingResampler.adaptChannels(peakMax, 2, 1)
        assertEquals(2, mono.size)
        val decoded = (mono[1].toInt() shl 8) or (mono[0].toInt() and 0xFF)
        assertEquals(32767, decoded)

        val backStereo = StreamingResampler.adaptChannels(mono, 1, 2)
        assertEquals(4, backStereo.size)
        assertEquals(mono[0], backStereo[0])
        assertEquals(mono[1], backStereo[1])
        assertEquals(mono[0], backStereo[2])
        assertEquals(mono[1], backStereo[3])
    }

    @Test fun utteranceOutputLocksFormatOnceAndMapsRangeStartMonotonically() {
        val ranges = mutableListOf<Triple<Int, Int, Int>>()
        var startCount = 0
        var doneCount = 0
        var lockedRate = 0
        var lockedCh = 0
        var totalBytes = 0

        val outer = object : SynthesisCallback {
            override fun getMaxBufferSize() = 4096
            override fun start(sampleRateInHz: Int, audioFormat: Int, channelCount: Int): Int {
                assertEquals(AudioFormat.ENCODING_PCM_16BIT, audioFormat)
                startCount++
                lockedRate = sampleRateInHz
                lockedCh = channelCount
                return 0
            }
            override fun audioAvailable(buffer: ByteArray, offset: Int, length: Int): Int {
                totalBytes += length
                return 0
            }
            override fun done(): Int { doneCount++; return 0 }
            override fun error() {}
            override fun error(errorCode: Int) {}
            override fun hasStarted() = startCount > 0
            override fun hasFinished() = doneCount > 0
            override fun rangeStart(markerInFrames: Int, start: Int, end: Int) {
                ranges += Triple(markerInFrames, start, end)
            }
        }

        val utt = UtteranceOutput(outer) { false }
        val seg1 = utt.openSegment(rawStart = 0, rawEnd = 5, processedLen = 5)
        seg1.start(24_000, AudioFormat.ENCODING_PCM_16BIT, 1)
        seg1.rangeStart(1200, 0, 5)
        seg1.audioAvailable(ByteArray(4800), 0, 4800) // 2400 frames = 0.1s at 24kHz
        seg1.done()

        // Second segment arrives in 22.05 kHz stereo and speaks raw chars [6..12].
        val seg2 = utt.openSegment(rawStart = 6, rawEnd = 12, processedLen = 6)
        seg2.start(22_050, AudioFormat.ENCODING_PCM_16BIT, 2)
        seg2.audioAvailable(sinePcm16(22_050, 2, 0.2), 0, (22_050 * 0.2).toInt() * 4)
        seg2.rangeStart(11_025, 2, 6) // 0.5s in 22.05kHz -> ~12000 frames in 24kHz + 2400 base
        seg2.done()

        utt.finish()

        assertEquals(1, startCount)
        assertEquals(1, doneCount)
        assertEquals(24_000, lockedRate)
        assertEquals(1, lockedCh)
        assertEquals(2, ranges.size)
        assertEquals(Triple(1200, 0, 5), ranges[0])
        assertTrue(ranges[1].first >= ranges[0].first)
        assertEquals(14_400, ranges[1].first)
        assertEquals(8, ranges[1].second)
        assertEquals(12, ranges[1].third)
        // 0.1s (4800B) + 0.2s resampled (~9600B)
        assertTrue("totalBytes=$totalBytes", abs(totalBytes - 14_400) <= 64)
    }

    @Test fun scriptDetectionSplitsPreservingOffsetsQuotesJapaneseAndSpans() {
        val mixed = "1. Hello (नमस्ते) café"
        val runs = ScriptDetection.segment(mixed)
        assertEquals(3, runs.size)
        assertEquals("LATIN", runs[0].script)
        assertEquals("1. Hello ", mixed.substring(runs[0].start, runs[0].end))
        assertEquals("DEVANAGARI", runs[1].script)
        assertEquals("(नमस्ते) ", mixed.substring(runs[1].start, runs[1].end))
        assertEquals("LATIN", runs[2].script)
        assertEquals("café", mixed.substring(runs[2].start, runs[2].end))

        // Fancy Unicode keeps surrogate UTF-16 offsets intact without pre-normalization.
        val fancy = "𝐇𝐞𝐥𝐥𝐨 दुनिया"
        val fancyRuns = ScriptDetection.segment(fancy)
        assertEquals(2, fancyRuns.size)
        assertEquals("LATIN", fancyRuns[0].script)
        assertEquals("𝐇𝐞𝐥𝐥𝐨 ", fancy.substring(fancyRuns[0].start, fancyRuns[0].end))
        assertEquals("DEVANAGARI", fancyRuns[1].script)
        assertEquals("दुनिया", fancy.substring(fancyRuns[1].start, fancyRuns[1].end))

        // Japanese Kanji + Hiragana + Katakana merges into a single JAPANESE run.
        val jp = "東京に行きますコーヒー"
        val jpRuns = ScriptDetection.segment(jp)
        assertEquals(1, jpRuns.size)
        assertEquals(ScriptDetection.SCRIPT_JAPANESE, jpRuns[0].script)

        // TtsSpan is never split internally across scripts.
        val spanned = FakeSpanned.withTtsSpan("Code AB-नमस्ते end", 5, 14)
        val spanRuns = ScriptDetection.segment(spanned)
        val coveringSpan = spanRuns.first { 5 in it.start until it.end }
        assertTrue(coveringSpan.start <= 5 && coveringSpan.end >= 14)

        val latinDominantSpan = FakeSpanned.withTtsSpan("Code English-हिन्दी end", 5, 19)
        assertEquals(1, ScriptDetection.segment(latinDominantSpan).size)

        // URL is never split across scripts.
        val urlText = "Open https://example.com/path/नमस्ते now"
        val urlRuns = ScriptDetection.segment(urlText)
        assertEquals(1, urlRuns.size)

        // Neutral only.
        val neutral = ScriptDetection.segment("12345 :)")
        assertEquals(1, neutral.size)
        assertTrue(neutral[0].isNeutral)
    }

    @Test fun scriptResolutionFollowsPriorityAndRespectsMatchingActiveLocale() {
        // French already uses LATIN, so LATIN runs do not switch to user's English LATIN default.
        assertNull(
            ScriptDetection.resolveLocaleForScript(
                script = ScriptDetection.SCRIPT_LATIN,
                activeLocale = Locale.forLanguageTag("fr-FR"),
                scriptLanguages = mapOf("LATIN" to "en-US"),
                deviceLocales = listOf(Locale.US),
                availableLocales = listOf(Locale.US, Locale.FRANCE),
                isSupported = { true }
            )
        )

        // Non-Latin active locale switches LATIN to user's preferred en-GB over device US fallback.
        assertEquals(
            Locale.UK,
            ScriptDetection.resolveLocaleForScript(
                script = ScriptDetection.SCRIPT_LATIN,
                activeLocale = Locale.forLanguageTag("hi-IN"),
                scriptLanguages = mapOf("LATIN" to "en-GB"),
                deviceLocales = listOf(Locale.US),
                availableLocales = listOf(Locale.US, Locale.UK),
                isSupported = { true }
            )
        )

        // Japanese natively accepts HAN without switching to Chinese.
        assertTrue(ScriptDetection.localeUsesScript(Locale.JAPAN, ScriptDetection.SCRIPT_HAN))
    }

    @Test fun speakAllPunctuationAndSsmlOptionsWorkCleanly() {
        val emptyDict = Dictionary(emptyList())
        val allPunctOpts = TextOptions(punctuationMode = PunctuationMode.SPEAK_ALL)
        val spoken = TextPipeline.process("Hello, world! (a.b)", allPunctOpts, emptyDict).toString()
        assertEquals(
            "Hello comma world exclamation mark left parenthesis a dot b right parenthesis",
            spoken
        )
        assertEquals("dot", TextPipeline.process(".", allPunctOpts, emptyDict).toString())

        // interpretSsml = true strips blocking <audio> tags and keeps XML intact.
        val ssmlInput = "<speak><audio src=\"https://example.com/a.mp3\"/>Hi <break time=\"200ms\"/> there!</speak>"
        val cleanSsml = TextPipeline.process(ssmlInput, TextOptions(interpretSsml = true, cleanMarkdown = true, silenceSymbols = true, punctuationMode = PunctuationMode.SPEAK_ALL), emptyDict).toString()
        assertFalse(cleanSsml.contains("<audio"))
        assertTrue(cleanSsml.startsWith("<speak>"))
        assertTrue(cleanSsml.contains("<break time=\"200ms\"/>"))
        assertFalse(cleanSsml.contains("less than"))

        // interpretSsml = false breaks <speak root so literal text/tags speak.
        val literalSsml = TextPipeline.process("<speak>Hello</speak>", TextOptions(interpretSsml = false), emptyDict).toString()
        assertTrue(literalSsml.startsWith("< speak>"))
    }

    @Test fun closingQuotesAndGranularChunkingToggles() {
        val paused = ReadingStyle.custom(1f, 1f, sentencePauseMs = 250, paragraphPauseMs = 600)
        val quoteSplit = splitForPausesWithRanges("She said, \"Hello.\" Then she left.", paused)
        assertEquals(listOf("She said, \"Hello.\"", "Then she left."), quoteSplit.map { it.text.toString() })

        val standard = ReadingStyle.PRESETS.first()
        val lineChunks = splitForPausesWithRanges("Line one\nLine two", standard, splitLineBreaks = true, splitSentences = false)
        assertEquals(listOf("Line one", "Line two"), lineChunks.map { it.text.toString() })
        assertEquals(listOf(0 to 8, 9 to 17), lineChunks.map { it.localStart to it.localEnd })

        val shortText = "word ".repeat(60)
        val capped = splitForPausesWithRanges(shortText, standard, maxChunkChars = ReadingStyle.SHORT_CHUNK_MAX_CHARS)
        assertTrue(capped.size >= 3)
        assertTrue(capped.all { it.text.length <= ReadingStyle.SHORT_CHUNK_MAX_CHARS })

        // Active SSML up to 3800 chars is not split mid-tag.
        val ssml = "<speak>One.\n" + "Sentence. ".repeat(200) + "Two.</speak>"
        assertTrue(ssml.length in 1500..ReadingStyle.SSML_MAX_UNSPLIT_CHARS)
        val keptSsml = splitForPausesWithRanges(ssml, paused, splitLineBreaks = true, splitSentences = true)
        assertEquals(1, keptSsml.size)
        assertEquals(ssml, keptSsml[0].text.toString())

        // Leading numbered list markers stay attached to their item text.
        val numberedList = splitForPausesWithRanges("1. First item. 2. Second item.", paused)
        assertEquals(listOf("1. First item.", "2. Second item."), numberedList.map { it.text.toString() })

        // Letterlike Unicode symbols belong to LATIN so "ℂ++ दुनिया" splits cleanly.
        val letterlike = ScriptDetection.segment("ℂ++ दुनिया")
        assertEquals(2, letterlike.size)
        assertEquals(ScriptDetection.SCRIPT_LATIN, letterlike[0].script)
        assertEquals(ScriptDetection.SCRIPT_DEVANAGARI, letterlike[1].script)
    }

    @Test fun percentageInputParsesLocalesAndRanges() {
        assertEquals(1.50f, PercentageInput.parseFactor("150%", 0.5f, 6f)!!, 0.001f)
        assertEquals(1.75f, PercentageInput.parseFactor("1.75x", 0.5f, 6f)!!, 0.001f)
        assertEquals(2.00f, PercentageInput.parseFactor("2×", 0.5f, 6f)!!, 0.001f)
        assertEquals(1.75f, PercentageInput.parseFactor("1,75x", 0.5f, 6f, Locale.GERMANY)!!, 0.001f)
        assertEquals(4.50f, PercentageInput.parseFactor("450", 0.5f, 6f)!!, 0.001f)
        assertEquals(5.00f, PercentageInput.parseFactor("5", 0.5f, 6f)!!, 0.001f)
        assertNull(PercentageInput.parseFactor("601%", 0.5f, 6f))
        assertNull(PercentageInput.parseFactor("abc", 0.5f, 6f))
        assertEquals(135, PercentageInput.parsePercent("135%", 25, 200))
        assertNull(PercentageInput.parsePercent("205", 25, 200))
        assertNull(PercentageInput.parsePercent("-10", 25, 200))
    }

    @Test fun testPassagesCoverAllGenAiLocalesAndCycle() {
        for (locale in GenAiVoices.LOCALES) {
            val passages = TestPassages.passagesFor(locale)
            assertTrue("Expected multiple passages for $locale", passages.size >= 3)
            assertTrue(TestPassages.isBuiltInSample(TestPassages.sampleFor(locale, 0)))
            assertNotEquals(TestPassages.sampleFor(locale, 0), TestPassages.sampleFor(locale, 1))
        }
        assertFalse(TestPassages.isBuiltInSample("User custom typed utterance."))
    }

    @Test fun textOptionsAndTurboPresetRoundTripCleanly() {
        val opts = TextOptions(
            punctuationMode = PunctuationMode.SPEAK_ALL,
            interpretSsml = false,
            chunkLineBreaks = true,
            chunkSentences = true,
            shortChunks = true
        )
        val restored = TextOptions.fromMap(opts.toMap())
        assertEquals(opts, restored)
        assertNotEquals(TextOptions().fingerprint, opts.fingerprint)

        val preset = VoicePreset.fromMap(
            mapOf(
                "name" to "Turbo",
                "baseSpeed" to 5.5f,
                "unlockHigherRate" to true,
                "boostCallerRateScale" to true,
                "basePitch" to 1f,
                "volumePercent" to 100
            )
        )!!
        assertEquals(5.5f, preset.baseSpeed, 0.001f)
        assertTrue(preset.unlockHigherRate)
        assertTrue(preset.boostCallerRateScale)
        val roundTripped = VoicePreset.fromMap(preset.toMap())!!
        assertEquals(preset, roundTripped)

        // Legacy backup without unlockHigherRate still unlocks when baseSpeed > 3.5x.
        val legacyTurbo = VoicePreset.fromMap(mapOf("name" to "LegacyTurbo", "baseSpeed" to 4.2f))!!
        assertTrue(legacyTurbo.unlockHigherRate)

        val capped = VoicePreset.fromMap(mapOf("name" to "Max", "baseSpeed" to 99f))!!
        assertEquals(TtsPrefs.TURBO_BASE_SPEED_MAX, capped.baseSpeed, 0.001f)
        assertEquals(64, BackupRestore.MAX_SCRIPT_LANGUAGES)
    }

    @Test fun selfClosingAudioDoesNotSwallowTextBeforeLaterAudioTagAndEmitSilenceWorks() {
        val emptyDict = Dictionary(emptyList())
        val ssml = "<speak><audio src=\"a.mp3\"/>Hi <audio src=\"b.mp3\">alt</audio>bye</speak>"
        val clean = TextPipeline.process(ssml, TextOptions(interpretSsml = true), emptyDict).toString()
        assertFalse(clean.contains("<audio"))
        assertTrue("Expected 'Hi' to survive self-closing audio tag: $clean", clean.contains("Hi"))
        assertTrue("Expected 'bye' to survive: $clean", clean.contains("bye"))

        var bytes = 0
        var doneCount = 0
        val out = UtteranceOutput(object : SynthesisCallback {
            override fun getMaxBufferSize() = 4096
            override fun start(sampleRateInHz: Int, audioFormat: Int, channelCount: Int) = 0
            override fun audioAvailable(buffer: ByteArray, offset: Int, length: Int): Int {
                bytes += length; return 0
            }
            override fun done(): Int { doneCount++; return 0 }
            override fun error() {}
            override fun error(errorCode: Int) {}
            override fun hasStarted() = true
            override fun hasFinished() = doneCount > 0
            override fun rangeStart(markerInFrames: Int, start: Int, end: Int) {}
        }) { false }
        val seg = out.openSegment(0, 2, 2)
        seg.start(24_000, AudioFormat.ENCODING_PCM_16BIT, 1)
        seg.audioAvailable(ByteArray(4800), 0, 4800)
        seg.done()
        out.emitSilence(100) // +2400 frames = +4800 bytes
        out.finish()
        assertEquals(1, doneCount)
        assertEquals(9600, bytes)
    }
}
