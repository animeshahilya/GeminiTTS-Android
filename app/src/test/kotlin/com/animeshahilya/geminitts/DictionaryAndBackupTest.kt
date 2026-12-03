package com.animeshahilya.geminitts

import com.animeshahilya.geminitts.data.BackupRestore
import com.animeshahilya.geminitts.data.Dictionary
import com.animeshahilya.geminitts.data.DictionaryRule
import com.animeshahilya.geminitts.data.JsonCodec
import com.animeshahilya.geminitts.data.LanguageOverride
import com.animeshahilya.geminitts.data.RecentSpeech
import com.animeshahilya.geminitts.data.SafeRegex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DictionaryAndBackupTest {

    @Test fun safeRegexRejectsEmptyMatchAndCatastrophicBacktracking() {
        assertNotNull(SafeRegex.validate(".*"))
        assertNotNull(SafeRegex.validate("a*"))
        assertNotNull(SafeRegex.validate("^"))
        assertNotNull(SafeRegex.validate("(a+)+b"))
        assertNotNull(SafeRegex.validate("\\w*\\w*\\w*!"))
        assertNull(SafeRegex.validate("(\\d+)k"))
        assertNull(SafeRegex.validate("colou?r"))
        // Empty matches inside non-empty input used to bypass the probe against "".
        assertNotNull(SafeRegex.validate("\\b"))
        assertNotNull(SafeRegex.validate("(?=OTP)"))
        assertNotNull(SafeRegex.validate("a{0}"))
        assertNotNull(SafeRegex.validate("(?<=xyz)"))
        assertNotNull(SafeRegex.validate("a{1,1000000}b"))
        assertNotNull(SafeRegex.validate("a{1000}b"))
        assertNull(SafeRegex.validate("\\bOTP\\b"))
        // Imported locale tags are canonicalised so UI and service lookups agree.
        assertEquals("en-US", LanguageOverride.fromMap(mapOf("localeTag" to "EN_us"))!!.localeTag)
        // Unbounded symbol lists and literal patterns are rejected/capped at every entry point.
        assertEquals(
            com.animeshahilya.geminitts.data.TextOptions.MAX_SILENCED_SYMBOLS,
            com.animeshahilya.geminitts.data.TextOptions.fromMap(
                mapOf("silencedSymbols" to "x".repeat(5000))
            ).silencedSymbols.length
        )
        assertFalse(DictionaryRule("x".repeat(500), "y").isValid())
        assertFalse(DictionaryRule("ok", "y".repeat(5000)).isValid())
    }

    @Test fun backupNormalisesLanguageTagsAndEscapesSurrogates() {
        val overrides = LanguageOverride.parseMap(
            listOf(mapOf("localeTag" to "en_US", "voiceId" to "star04"))
        )
        assertEquals("en-US", overrides.keys.first())
        assertEquals("star04", overrides.values.first().voiceId)

        val json = JsonCodec.stringify(mapOf("rule" to "a\uD800b"))
        assertFalse(json.contains("\uD800"))
        assertTrue(json.contains("\\ud800"))
        assertEquals("a\uD800b", JsonCodec.parseObject(json)?.get("rule"))
        // A normal surrogate pair (emoji) must survive the escape-and-parse round trip too.
        val emoji = "Hi 😀"
        assertEquals(emoji, JsonCodec.parseObject(JsonCodec.stringify(mapOf("x" to emoji)))?.get("x"))
    }

    @Test fun singleCharacterAndLanguageScopedRules() {
        val d = Dictionary(
            listOf(
                DictionaryRule("s", "ess", isCharacter = true),
                DictionaryRule("क्", "क हलन्त", isCharacter = true),
                DictionaryRule("resume", "rezoomay", language = "en"),
                DictionaryRule("Cat", "feline", caseSensitive = true)
            )
        )
        assertEquals("ess", d.apply("s", "en-US").toString())
        assertEquals("say", d.apply("say", "en-US").toString())
        assertEquals("क हलन्त", d.apply("क्", "hi-IN").toString())
        assertEquals("rezoomay", d.apply("resume", "en-US").toString())
        assertEquals("resume", d.apply("resume", "fr-FR").toString())
        assertEquals("feline and cat", d.apply("Cat and cat", "en-US").toString())
    }

    @Test fun jsonCodecAndNvdaDicRoundTrip() {
        val raw = JsonCodec.stringify(mapOf("a" to 1, "b" to listOf("x\"y", true, null)))
        val parsed = JsonCodec.parseObject(raw)
        assertNotNull(parsed)
        assertEquals(1L, parsed!!["a"])

        val dic = """
            	# comment with BOM
            GIF	jif	0	2
            (\d+)k	${'$'}1 thousand	0	1
            (\d+)m	\1 million	0	1
            foo	bar	1	0
        """.trimIndent().let { "\uFEFF" + it }
        val rules = BackupRestore.parseNvdaDic(dic)
        assertEquals(4, rules.size)
        assertTrue(rules[0].wholeWord && !rules[0].caseSensitive)
        assertTrue(rules[1].isRegex)
        assertTrue(rules[2].isRegex)
        assertTrue(rules[3].caseSensitive && !rules[3].wholeWord)

        val dict = Dictionary(rules)
        assertEquals("5 million", dict.apply("5m", "en-US").toString())

        // TtsSpan ranges are protected from dictionary rewrites (on JVM only unedited Spanned avoids Android stub).
        val protectedOnly = FakeSpanned.withTtsSpan("5m", 0, 2)
        assertEquals("5m", dict.apply(protectedOnly, "en-US").toString())

        val mixed = FakeSpanned.withTtsSpan("GIF 5m", 4, 6)
        val ed = com.animeshahilya.geminitts.data.SpanEditor(mixed)
        org.junit.Assert.assertFalse(ed.hasTtsSpanOverlap(0, 3))
        assertTrue(ed.hasTtsSpanOverlap(4, 6))

        val exported = BackupRestore.formatNvdaDic(rules)
        val reimported = BackupRestore.parseNvdaDic(exported)
        assertEquals(rules, reimported)
    }

    @Test fun recentSpeechBeforeCutoffAndSpokenSpellTokens() {
        RecentSpeech.clear()
        assertTrue(RecentSpeech.items(nowMs = 2000L, beforeMs = 1500L).isEmpty())
        assertEquals("capital A", com.animeshahilya.geminitts.ui.RecentSpeechActivity.spokenSpellToken("A"))
        assertEquals("a", com.animeshahilya.geminitts.ui.RecentSpeechActivity.spokenSpellToken("a"))
        assertEquals("dot", com.animeshahilya.geminitts.ui.RecentSpeechActivity.spokenSpellToken("."))
        assertEquals("underscore", com.animeshahilya.geminitts.ui.RecentSpeechActivity.spokenSpellToken("_"))
        assertEquals("at", com.animeshahilya.geminitts.ui.RecentSpeechActivity.spokenSpellToken("@"))

        val badFloatMap = mapOf<String, Any?>("localeTag" to "en-US", "speed" to "NaN", "pitch" to Double.NaN)
        val lo = com.animeshahilya.geminitts.data.LanguageOverride.fromMap(badFloatMap)
        assertNotNull(lo)
        assertTrue(lo!!.speed.isFinite() && lo.pitch.isFinite())
        assertEquals(1f, lo.speed, 0.001f)

        assertEquals("space", com.animeshahilya.geminitts.ui.RecentSpeechActivity.spokenSpellToken(" "))
        assertEquals("new line", com.animeshahilya.geminitts.ui.RecentSpeechActivity.spokenSpellToken("\r\n"))
        assertEquals("tab", com.animeshahilya.geminitts.ui.RecentSpeechActivity.spokenSpellToken("\t"))
        assertEquals("caret", com.animeshahilya.geminitts.ui.RecentSpeechActivity.spokenSpellToken("^"))
        assertEquals("rupee", com.animeshahilya.geminitts.ui.RecentSpeechActivity.spokenSpellToken("₹"))
        assertEquals("capital É", com.animeshahilya.geminitts.ui.RecentSpeechActivity.spokenSpellToken("É"))

        val preset = com.animeshahilya.geminitts.data.VoicePreset.fromMap(
            mapOf("name" to "Test", "styleId" to "invalid_style")
        )
        assertEquals(com.animeshahilya.geminitts.data.ReadingStyle.STANDARD, preset?.styleId)

        val dicWithCr = BackupRestore.formatNvdaDic(listOf(DictionaryRule("a\rb", "c\rd")))
        org.junit.Assert.assertFalse('\r' in dicWithCr)
    }

    @Test fun safeRegexRejectsOpenEndedRepeatAfterGroup() {
        assertNotNull(SafeRegex.validate("(a|a){1,}X"))
        assertNotNull(SafeRegex.validate("(a|a){1,}"))
        assertNotNull(SafeRegex.validate("a{1,}a{1,}"))
        assertNull(SafeRegex.validate("a{1,}X"))
        assertNull(SafeRegex.validate("a{1,3}X"))
    }
}