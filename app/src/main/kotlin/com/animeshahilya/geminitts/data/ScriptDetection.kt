package com.animeshahilya.geminitts.data

import android.text.Spanned
import android.text.style.TtsSpan
import java.util.Locale

/**
 * Splits mixed-script text into contiguous language-homogeneous runs using [Character.UnicodeScript]
 * while preserving exact raw UTF-16 character offsets for `SynthesisCallback.rangeStart` and `TtsSpan`s.
 */
object ScriptDetection {

    /** A contiguous range `[start, end)` in the caller's raw text assigned to [script]. */
    data class ScriptRun(
        val start: Int,
        val end: Int,
        val script: String,
        val isNeutral: Boolean = false
    )

    /** Shared scripts configured in Languages UI (multiple major languages share these scripts). */
    val SHARED_SCRIPTS: List<String> = listOf(
        SCRIPT_LATIN,
        SCRIPT_CYRILLIC,
        SCRIPT_ARABIC,
        SCRIPT_DEVANAGARI,
        SCRIPT_HAN,
        SCRIPT_BENGALI
    )

    const val SCRIPT_LATIN = "LATIN"
    const val SCRIPT_JAPANESE = "JAPANESE"
    const val SCRIPT_HAN = "HAN"
    const val SCRIPT_CYRILLIC = "CYRILLIC"
    const val SCRIPT_ARABIC = "ARABIC"
    const val SCRIPT_DEVANAGARI = "DEVANAGARI"
    const val SCRIPT_BENGALI = "BENGALI"

    private val OPENING_PUNCT_RE = Regex("""[\(\[\{"'«„“‘「『（【]+$""")
    private val URL_OR_EMAIL_RE = Regex(
        """(?i)(?:https?://\S+|www\.\S+|[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,})"""
    )

    /**
     * Fallback locale candidates per canonical script when no user override or device locale matches.
     * Multiple candidates per script allow picking whichever voice/language the active engine has.
     */
    private val DEFAULT_LOCALES_FOR_SCRIPT: Map<String, List<String>> = mapOf(
        SCRIPT_LATIN to listOf("en-US", "en-GB", "en-IN", "en-AU", "es-ES", "fr-FR", "de-DE"),
        SCRIPT_DEVANAGARI to listOf("hi-IN", "mr-IN", "ne-NP"),
        SCRIPT_BENGALI to listOf("bn-BD", "bn-IN"),
        "TAMIL" to listOf("ta-IN"),
        "TELUGU" to listOf("te-IN"),
        "KANNADA" to listOf("kn-IN"),
        "MALAYALAM" to listOf("ml-IN"),
        "GUJARATI" to listOf("gu-IN"),
        "GURMUKHI" to listOf("pa-IN"),
        "ORIYA" to listOf("or-IN"),
        "SINHALA" to listOf("si-LK"),
        SCRIPT_JAPANESE to listOf("ja-JP"),
        SCRIPT_HAN to listOf("zh-CN", "zh-TW", "cmn-CN", "cmn-TW"),
        "HANGUL" to listOf("ko-KR"),
        SCRIPT_CYRILLIC to listOf("ru-RU", "uk-UA", "bg-BG"),
        SCRIPT_ARABIC to listOf("ar-XA", "ar-SA", "ar-EG", "ur-PK", "fa-IR"),
        "HEBREW" to listOf("he-IL", "iw-IL"),
        "THAI" to listOf("th-TH"),
        "GREEK" to listOf("el-GR"),
        "KHMER" to listOf("km-KH"),
        "LAO" to listOf("lo-LA"),
        "MYANMAR" to listOf("my-MM"),
        "ETHIOPIC" to listOf("am-ET"),
        "GEORGIAN" to listOf("ka-GE"),
        "ARMENIAN" to listOf("hy-AM")
    )

    /** Primary canonical script usually written in an ISO-639 language code. */
    private val LANGUAGE_PRIMARY_SCRIPT: Map<String, String> = mapOf(
        // Latin
        "en" to SCRIPT_LATIN, "es" to SCRIPT_LATIN, "fr" to SCRIPT_LATIN, "de" to SCRIPT_LATIN,
        "it" to SCRIPT_LATIN, "pt" to SCRIPT_LATIN, "nl" to SCRIPT_LATIN, "pl" to SCRIPT_LATIN,
        "tr" to SCRIPT_LATIN, "vi" to SCRIPT_LATIN, "id" to SCRIPT_LATIN, "ms" to SCRIPT_LATIN,
        "fil" to SCRIPT_LATIN, "tl" to SCRIPT_LATIN, "sv" to SCRIPT_LATIN, "da" to SCRIPT_LATIN,
        "nb" to SCRIPT_LATIN, "no" to SCRIPT_LATIN, "fi" to SCRIPT_LATIN, "cs" to SCRIPT_LATIN,
        "sk" to SCRIPT_LATIN, "ro" to SCRIPT_LATIN, "hu" to SCRIPT_LATIN, "hr" to SCRIPT_LATIN,
        "ca" to SCRIPT_LATIN, "sw" to SCRIPT_LATIN, "af" to SCRIPT_LATIN, "et" to SCRIPT_LATIN,
        "lv" to SCRIPT_LATIN, "lt" to SCRIPT_LATIN, "sl" to SCRIPT_LATIN, "sq" to SCRIPT_LATIN,
        "is" to SCRIPT_LATIN, "cy" to SCRIPT_LATIN, "ga" to SCRIPT_LATIN, "jv" to SCRIPT_LATIN,
        "su" to SCRIPT_LATIN,
        // Indic
        "hi" to SCRIPT_DEVANAGARI, "mr" to SCRIPT_DEVANAGARI, "ne" to SCRIPT_DEVANAGARI,
        "sa" to SCRIPT_DEVANAGARI,
        "bn" to SCRIPT_BENGALI, "as" to SCRIPT_BENGALI,
        "ta" to "TAMIL", "te" to "TELUGU", "kn" to "KANNADA", "ml" to "MALAYALAM",
        "gu" to "GUJARATI", "pa" to "GURMUKHI", "or" to "ORIYA", "si" to "SINHALA",
        // CJK
        "ja" to SCRIPT_JAPANESE, "zh" to SCRIPT_HAN, "cmn" to SCRIPT_HAN, "yue" to SCRIPT_HAN,
        "ko" to "HANGUL",
        // Cyrillic / Arabic / Others
        "ru" to SCRIPT_CYRILLIC, "uk" to SCRIPT_CYRILLIC, "bg" to SCRIPT_CYRILLIC,
        "sr" to SCRIPT_CYRILLIC, "mk" to SCRIPT_CYRILLIC, "be" to SCRIPT_CYRILLIC,
        "kk" to SCRIPT_CYRILLIC, "ky" to SCRIPT_CYRILLIC,
        "ar" to SCRIPT_ARABIC, "ur" to SCRIPT_ARABIC, "fa" to SCRIPT_ARABIC, "ps" to SCRIPT_ARABIC,
        "he" to "HEBREW", "iw" to "HEBREW",
        "th" to "THAI", "el" to "GREEK", "km" to "KHMER", "lo" to "LAO", "my" to "MYANMAR",
        "am" to "ETHIOPIC", "ka" to "GEORGIAN", "hy" to "ARMENIAN"
    )

    /** Classifies one Unicode code point into a canonical script name, or null if neutral/punctuation. */
    fun scriptOfCodePoint(cp: Int): String? {
        if (isFancyLatinCodePoint(cp)) return SCRIPT_LATIN
        // Japanese prolonged sound mark is technically COMMON in Unicode, but always belongs to Japanese.
        if (cp == 0x30FC) return SCRIPT_JAPANESE
        return when (val s = Character.UnicodeScript.of(cp)) {
            Character.UnicodeScript.COMMON,
            Character.UnicodeScript.INHERITED,
            Character.UnicodeScript.UNKNOWN -> null
            Character.UnicodeScript.HIRAGANA,
            Character.UnicodeScript.KATAKANA -> SCRIPT_JAPANESE
            else -> s.name
        }
    }

    /** Segments [text] into script-homogeneous runs, preserving raw offsets and atomic spans/URLs. */
    fun segment(text: CharSequence): List<ScriptRun> {
        if (text.isEmpty()) return emptyList()
        val protectedRanges = collectProtectedRanges(text)
        val rawRuns = ArrayList<ScriptRun>()

        var runStart = 0
        var activeScript: String? = null
        var i = 0
        while (i < text.length) {
            val protectedEnd = protectedEndAt(protectedRanges, i)
            val tokenEnd: Int
            val tokenScript: String?
            if (protectedEnd > i) {
                tokenEnd = protectedEnd
                tokenScript = dominantScript(text, i, protectedEnd)
            } else {
                val cp = Character.codePointAt(text, i)
                tokenEnd = i + Character.charCount(cp)
                tokenScript = if (isStrongLetterOrMark(cp)) scriptOfCodePoint(cp) else null
            }

            if (tokenScript == null || tokenScript == activeScript) {
                i = tokenEnd
                continue
            }

            if (activeScript == null) {
                // Defer leading neutrals until we learn the first concrete script.
                activeScript = tokenScript
            } else {
                val splitAt = adjustSplitBeforeOpeningPunct(text, runStart, i)
                if (splitAt > runStart) {
                    rawRuns.add(ScriptRun(runStart, splitAt, activeScript))
                }
                runStart = splitAt
                activeScript = tokenScript
            }
            i = tokenEnd
        }

        val finalScript = activeScript
        if (runStart < text.length) {
            if (finalScript == null) {
                rawRuns.add(ScriptRun(runStart, text.length, "", isNeutral = true))
            } else {
                rawRuns.add(ScriptRun(runStart, text.length, finalScript))
            }
        }

        return mergeAdjacentJapaneseHan(rawRuns)
    }

    /** Returns true when [locale] natively reads text written in [script]. */
    fun localeUsesScript(locale: Locale, script: String): Boolean {
        if (script.isEmpty()) return true
        val explicitScript = locale.script.uppercase(Locale.ROOT)
        if (explicitScript.isNotEmpty()) {
            return when (explicitScript) {
                "LATN" -> script == SCRIPT_LATIN
                "CYRL" -> script == SCRIPT_CYRILLIC
                "ARAB" -> script == SCRIPT_ARABIC
                "DEVA" -> script == SCRIPT_DEVANAGARI
                "BENG" -> script == SCRIPT_BENGALI
                "HANS", "HANT", "HANI" -> script == SCRIPT_HAN
                "JPAN", "HIRA", "KANA" -> script == SCRIPT_JAPANESE || script == SCRIPT_HAN
                "KORE", "HANG" -> script == "HANGUL"
                else -> false
            }
        }
        val lang = locale.language.lowercase(Locale.ROOT)
        val primary = LANGUAGE_PRIMARY_SCRIPT[lang] ?: return false
        if (primary == script) return true
        // Japanese voices handle standalone Kanji (HAN) runs seamlessly.
        return primary == SCRIPT_JAPANESE && script == SCRIPT_HAN
    }

    /**
     * Resolves which [Locale] should speak a run in [script] when the active utterance locale is
     * [activeLocale]. Returns `null` (meaning keep [activeLocale]) if [activeLocale] already reads
     * [script] or no supported fallback locale exists.
     */
    fun resolveLocaleForScript(
        script: String,
        activeLocale: Locale,
        scriptLanguages: Map<String, String>,
        deviceLocales: List<Locale>,
        availableLocales: List<Locale>,
        isSupported: (Locale) -> Boolean
    ): Locale? {
        if (script.isEmpty() || localeUsesScript(activeLocale, script)) return null

        // 1. User per-script preference (allow configured Latin sub-variant if activeLocale is Latin too).
        scriptLanguages[script]?.takeIf { it.isNotBlank() }?.let { tag ->
            val candidate = Locale.forLanguageTag(tag)
            if (candidate.language.isNotBlank() && isSupported(candidate)) return candidate
        }

        // 2. Device locale list in user priority order.
        for (deviceLoc in deviceLocales) {
            if (localeUsesScript(deviceLoc, script) && isSupported(deviceLoc)) {
                return deviceLoc
            }
        }

        // 3. Installed/available engine locales matching the script.
        for (avail in availableLocales) {
            if (localeUsesScript(avail, script) && isSupported(avail)) {
                return avail
            }
        }

        // 4. Built-in default locale fallback table.
        val fallbacks = DEFAULT_LOCALES_FOR_SCRIPT[script].orEmpty()
        for (tag in fallbacks) {
            val candidate = Locale.forLanguageTag(tag)
            if (isSupported(candidate)) return candidate
        }
        return null
    }

    /** Returns default fallback locale tags for configuring a script in UI. */
    fun candidateTagsForScript(script: String): List<String> =
        DEFAULT_LOCALES_FOR_SCRIPT[script].orEmpty()

    private fun mergeAdjacentJapaneseHan(runs: List<ScriptRun>): List<ScriptRun> {
        if (runs.size <= 1) return runs
        val tagged = runs.map { it }.toMutableList()
        for (idx in tagged.indices) {
            if (tagged[idx].script == SCRIPT_HAN) {
                val prevIsJp = idx > 0 && tagged[idx - 1].script == SCRIPT_JAPANESE
                val nextIsJp = idx + 1 < tagged.size && tagged[idx + 1].script == SCRIPT_JAPANESE
                if (prevIsJp || nextIsJp) {
                    tagged[idx] = tagged[idx].copy(script = SCRIPT_JAPANESE)
                }
            }
        }
        val merged = ArrayList<ScriptRun>(tagged.size)
        for (run in tagged) {
            val prev = merged.lastOrNull()
            if (prev != null && !prev.isNeutral && !run.isNeutral && prev.script == run.script) {
                merged[merged.lastIndex] = prev.copy(end = run.end)
            } else {
                merged.add(run)
            }
        }
        return merged
    }

    private fun adjustSplitBeforeOpeningPunct(text: CharSequence, runStart: Int, boundary: Int): Int {
        if (boundary <= runStart) return boundary
        val tail = text.subSequence(runStart, boundary)
        val match = OPENING_PUNCT_RE.find(tail) ?: return boundary
        val candidate = runStart + match.range.first
        return if (candidate > runStart) candidate else boundary
    }

    private fun collectProtectedRanges(text: CharSequence): List<IntRange> {
        val ranges = ArrayList<IntRange>()
        if (text is Spanned) {
            val spans = text.getSpans(0, text.length, TtsSpan::class.java)
            for (span in spans) {
                val s = text.getSpanStart(span)
                val e = text.getSpanEnd(span)
                if (s in 0 until e && e <= text.length) ranges.add(s until e)
            }
        }
        for (m in URL_OR_EMAIL_RE.findAll(text)) {
            if (!m.range.isEmpty()) ranges.add(m.range)
        }
        if (ranges.size <= 1) return ranges
        ranges.sortBy { it.first }
        val merged = ArrayList<IntRange>(ranges.size)
        for (r in ranges) {
            val prev = merged.lastOrNull()
            if (prev != null && r.first <= prev.last + 1) {
                merged[merged.lastIndex] = prev.first..maxOf(prev.last, r.last)
            } else {
                merged.add(r)
            }
        }
        return merged
    }

    private fun protectedEndAt(ranges: List<IntRange>, index: Int): Int {
        for (r in ranges) {
            if (index in r) return r.last + 1
            if (r.first > index) break
        }
        return -1
    }

    private fun dominantScript(text: CharSequence, start: Int, end: Int): String? {
        val counts = HashMap<String, Int>()
        var i = start
        while (i < end) {
            val cp = Character.codePointAt(text, i)
            i += Character.charCount(cp)
            if (isStrongLetterOrMark(cp)) {
                val s = scriptOfCodePoint(cp)
                if (s != null) counts[s] = (counts[s] ?: 0) + 1
            }
        }
        return counts.maxByOrNull { it.value }?.key
    }

    private fun isStrongLetterOrMark(cp: Int): Boolean {
        if (isFancyLatinCodePoint(cp)) return true
        return Character.isLetter(cp)
    }

    private fun isFancyLatinCodePoint(cp: Int): Boolean =
        (cp in 0x1D400..0x1D6A3) || // Mathematical Bold/Italic/Script/Fraktur/Monospace/Sans-serif Latin
            (cp in 0xFF21..0xFF3A) || // Fullwidth Latin capital
            (cp in 0xFF41..0xFF5A) || // Fullwidth Latin small
            isLetterlikeLatinCodePoint(cp)

    private fun isLetterlikeLatinCodePoint(cp: Int): Boolean = when (cp) {
        0x2102, 0x210D, 0x2115, 0x2119, 0x211A, 0x211D, 0x2124,
        0x210E, 0x212C, 0x2130, 0x2131, 0x210B, 0x2110, 0x2112,
        0x2133, 0x211B, 0x212F, 0x210A, 0x2134, 0x212D, 0x210C,
        0x2111, 0x211C, 0x2128 -> true
        else -> false
    }
}
