package com.animeshahilya.geminitts.data

import android.text.Spanned
import android.text.style.TtsSpan

private val TITLES = setOf(
    "Dr", "Mr", "Mrs", "Ms", "St", "Sr", "Jr", "Prof", "Gen", "Rev", "Hon",
    "Inc", "Ltd", "Co", "No", "Ave", "Rd", "Mt", "Ft", "Blvd", "Ste", "Apt",
    "Jan", "Feb", "Mar", "Apr", "Jun", "Jul", "Aug", "Sep", "Sept", "Oct", "Nov", "Dec",
    "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun", "vs", "etc", "e.g", "i.e"
)

/**
 * How text is read, on top of what the app asks for: a speed and pitch factor (multiplied with the
 * caller's rate and pitch) and extra silence after sentences and paragraphs. One style applies to
 * every app, voice and language.
 */
data class ReadingStyle(
    val id: String,
    val name: String,
    val description: String,
    val speed: Float = 1f,
    val pitch: Float = 1f,
    val sentencePauseMs: Int = 0,
    val paragraphPauseMs: Int = 0
) {
    val addsPauses: Boolean get() = sentencePauseMs > 0 || paragraphPauseMs > 0

    companion object {
        const val STANDARD = "standard"
        const val CUSTOM = "custom"
        const val DEFAULT_MAX_CHUNK_CHARS = 1400
        const val SHORT_CHUNK_MAX_CHARS = 130
        const val SSML_MAX_UNSPLIT_CHARS = 3800

        val PRESETS = listOf(
            ReadingStyle(STANDARD, "Standard", "Exactly as the app asks, nothing added."),
            ReadingStyle("audiobook", "Audiobook", "A little slower, with room between sentences and paragraphs.", 0.92f, 0.98f, 300, 800),
            ReadingStyle("calm", "Calm", "Slow and soft, with long pauses.", 0.85f, 0.95f, 450, 1000),
            ReadingStyle("news", "News", "Brisk and clear, with short pauses.", 1.08f, 1f, 120, 400),
            ReadingStyle("quick", "Quick", "Faster, no extra pauses. Good for skimming.", 1.25f, 1f, 0, 0)
        )

        fun custom(speed: Float, pitch: Float, sentencePauseMs: Int, paragraphPauseMs: Int) = ReadingStyle(
            id = CUSTOM,
            name = "Custom",
            description = "Your own speed, pitch and pauses.",
            speed = speed.coerceIn(0.5f, 3f),
            pitch = pitch.coerceIn(0.5f, 2f),
            sentencePauseMs = sentencePauseMs.coerceIn(0, 1500),
            paragraphPauseMs = paragraphPauseMs.coerceIn(0, 3000)
        )

        val DEFAULT_CUSTOM_BASE: ReadingStyle by lazy { PRESETS.first { it.id == "audiobook" } }

        fun sanitizeId(id: String?): String =
            if (id == CUSTOM || PRESETS.any { it.id == id }) id!! else STANDARD

        fun all(customStyle: ReadingStyle): List<ReadingStyle> = PRESETS + customStyle

        fun resolve(id: String?, customStyle: ReadingStyle): ReadingStyle =
            if (id == CUSTOM) customStyle else PRESETS.firstOrNull { it.id == id } ?: PRESETS.first()
    }
}

data class TextPiece(
    val text: CharSequence,
    val pauseMs: Int,
    val localStart: Int,
    val localEnd: Int
)

private val LINE_BREAK_RE = Regex("""\n\s*""")
private val SENTENCE_BREAK_RE = Regex("""([.!?…।。！？؟][)"'»”’）\]」』]{0,3})([ \t]+)""")
private val COMBINED_BREAK_RE = Regex("""\n\s*|([.!?…।。！？؟][)"'»”’）\]」』]{0,3})([ \t]+)""")

/**
 * Cuts [text] where [style] adds a pause and caps any chunk at [maxChunkChars] (staying safely
 * below Android's 4,000-char TextToSpeech limit in all styles). Spans survive (pieces are
 * subSequences) and TtsSpan ranges are never split down the middle.
 */
fun splitForPauses(
    text: CharSequence,
    style: ReadingStyle,
    maxChunkChars: Int = ReadingStyle.DEFAULT_MAX_CHUNK_CHARS
): List<Pair<CharSequence, Int>> = splitForPausesWithRanges(
    text = text,
    style = style,
    splitLineBreaks = style.addsPauses,
    splitSentences = style.addsPauses,
    maxChunkChars = maxChunkChars
).map { it.text to it.pauseMs }

/**
 * Cuts [text] at line breaks, sentence boundaries (including closing quotes/brackets), and
 * [maxChunkChars] caps, returning slices with exact `[localStart, localEnd)` offsets in [text].
 */
fun splitForPausesWithRanges(
    text: CharSequence,
    style: ReadingStyle,
    splitLineBreaks: Boolean = style.addsPauses,
    splitSentences: Boolean = style.addsPauses,
    maxChunkChars: Int = ReadingStyle.DEFAULT_MAX_CHUNK_CHARS
): List<TextPiece> {
    if (text.isEmpty()) return listOf(TextPiece(text, 0, 0, 0))
    // Active XML SSML documents must not be split mid-tag or before their closing </speak>.
    if (TextPipeline.looksLikeSsml(text) && text.length <= ReadingStyle.SSML_MAX_UNSPLIT_CHARS) {
        return listOf(TextPiece(text, 0, 0, text.length))
    }
    if (!splitLineBreaks && !splitSentences) {
        if (text.length <= maxChunkChars) return listOf(TextPiece(text, 0, 0, text.length))
        return chunkLongTextWithRanges(text, 0, text.length, maxChunkChars, 0)
    }

    val breakRegex = when {
        splitLineBreaks && splitSentences -> COMBINED_BREAK_RE
        splitLineBreaks -> LINE_BREAK_RE
        else -> SENTENCE_BREAK_RE
    }
    val pieces = mutableListOf<TextPiece>()
    var start = 0
    for (match in breakRegex.findAll(text)) {
        val paragraph = '\n' in match.value
        val splitAt: Int
        val nextStart: Int
        if (paragraph) {
            splitAt = match.range.first
            nextStart = match.range.last + 1
        } else {
            val spaceGroup = match.groups[2] ?: continue
            splitAt = spaceGroup.range.first
            nextStart = spaceGroup.range.last + 1
        }
        if (insideTtsSpan(text, splitAt)) continue
        val piece = text.subSequence(start, splitAt)
        if (!paragraph && isAbbreviation(piece)) continue
        val pause = when {
            !style.addsPauses -> 0
            paragraph -> style.paragraphPauseMs
            else -> style.sentencePauseMs
        }
        if (piece.isBlank()) {
            // Several breaks in a row: keep only the longest pause.
            pieces.lastOrNull()?.let { prev -> pieces[pieces.lastIndex] = prev.copy(pauseMs = maxOf(prev.pauseMs, pause)) }
        } else if (piece.length > maxChunkChars) {
            pieces += chunkLongTextWithRanges(text, start, splitAt, maxChunkChars, pause)
        } else {
            pieces += TextPiece(piece, pause, start, splitAt)
        }
        start = nextStart
    }
    if (start < text.length) {
        val rest = text.subSequence(start, text.length)
        if (rest.isNotBlank()) {
            if (rest.length > maxChunkChars) {
                pieces += chunkLongTextWithRanges(text, start, text.length, maxChunkChars, 0)
            } else {
                pieces += TextPiece(rest, 0, start, text.length)
            }
        } else {
            pieces.lastOrNull()?.let { prev -> pieces[pieces.lastIndex] = prev.copy(pauseMs = 0) }
        }
    } else {
        pieces.lastOrNull()?.let { prev -> pieces[pieces.lastIndex] = prev.copy(pauseMs = 0) }
    }
    return pieces.ifEmpty { listOf(TextPiece(text, 0, 0, text.length)) }
}

private fun chunkLongTextWithRanges(
    fullText: CharSequence,
    rangeStart: Int,
    rangeEnd: Int,
    maxChunkChars: Int,
    finalPauseMs: Int
): List<TextPiece> {
    val out = mutableListOf<TextPiece>()
    var start = rangeStart
    while (start < rangeEnd) {
        if (rangeEnd - start <= maxChunkChars) {
            val tail = fullText.subSequence(start, rangeEnd)
            if (tail.isNotBlank()) out += TextPiece(tail, finalPauseMs, start, rangeEnd)
            break
        }
        val limit = (start + maxChunkChars).coerceAtMost(rangeEnd)
        val splitAt = findBestSplit(fullText, start, limit)
        val chunk = fullText.subSequence(start, splitAt)
        if (chunk.isNotBlank()) out += TextPiece(chunk, 0, start, splitAt)
        start = splitAt
        while (start < rangeEnd && fullText[start].isWhitespace()) start++
    }
    if (out.isEmpty()) return listOf(TextPiece(fullText.subSequence(rangeStart, rangeEnd), finalPauseMs, rangeStart, rangeEnd))
    if (out.last().pauseMs != finalPauseMs) {
        out[out.lastIndex] = out.last().copy(pauseMs = finalPauseMs)
    }
    return out
}

private fun findBestSplit(text: CharSequence, start: Int, limit: Int): Int {
    val minUseful = start + (limit - start) / 3
    // 1. Prefer paragraph break.
    for (i in limit downTo minUseful + 1) {
        if (text[i - 1] == '\n' && !insideTtsSpan(text, i)) return i
    }
    // 2. Prefer sentence boundary.
    var bestSentence = -1
    for (m in SENTENCE_BREAK_RE.findAll(text.subSequence(start, limit))) {
        val candidate = start + (m.groups[2]?.range?.first ?: m.range.first)
        if (candidate > minUseful && !insideTtsSpan(text, candidate)) {
            val piece = text.subSequence(start, candidate)
            if (!isAbbreviation(piece)) bestSentence = candidate
        }
    }
    if (bestSentence > start) return bestSentence
    // 3. Whitespace boundary.
    for (i in limit downTo minUseful + 1) {
        if (text[i - 1].isWhitespace() && !insideTtsSpan(text, i)) return i
    }
    // 4. Hard cut avoiding splitting inside a TtsSpan or UTF-16 surrogate pair.
    var cut = limit
    if (text is Spanned) {
        val spanning = text.getSpans(cut - 1, cut, TtsSpan::class.java)
            .firstOrNull { text.getSpanStart(it) < cut && text.getSpanEnd(it) > cut }
        if (spanning != null) {
            val spanStart = text.getSpanStart(spanning)
            cut = if (spanStart > start) spanStart else text.getSpanEnd(spanning).coerceAtMost(text.length)
        }
    }
    if (cut > start && cut < text.length && Character.isHighSurrogate(text[cut - 1]) && Character.isLowSurrogate(text[cut])) {
        cut--
    }
    return if (cut > start) cut else limit
}

private fun insideTtsSpan(text: CharSequence, index: Int): Boolean {
    if (text !is Spanned || index <= 0 || index >= text.length) return false
    return text.getSpans(index - 1, index, TtsSpan::class.java).any {
        text.getSpanStart(it) < index && text.getSpanEnd(it) > index
    }
}

private fun isAbbreviation(piece: CharSequence): Boolean {
    var end = piece.length
    while (end > 0 && piece[end - 1].isWhitespace()) end--
    if (end == 0 || piece[end - 1] != '.') return false
    val wordEnd = end - 1
    var wordStart = wordEnd
    while (wordStart > 0) {
        val c = piece[wordStart - 1]
        if (c == ' ' || c == '\t' || c == '\n' || c == '\r') break
        wordStart--
    }
    val wordLen = wordEnd - wordStart
    if (wordLen <= 0) return false
    var leading = 0
    while (leading < wordStart && piece[leading].isWhitespace()) leading++
    // Standalone leading numbered list marker ("1. Item") must stay attached to its item text.
    if (wordStart == leading && wordLen in 1..4 && (wordStart until wordEnd).all { piece[it] in '0'..'9' }) {
        return true
    }
    // Only known short titles count as abbreviations; "Hi. Next." is two sentences.
    if (wordLen in 1..4 && piece[wordStart].isUpperCase() &&
        piece.subSequence(wordStart, wordEnd).toString() in TITLES) return true
    for (i in wordStart until wordEnd) {
        if (piece[i] == '.') return true
    }
    return false
}
