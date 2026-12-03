package com.animeshahilya.geminitts.data

/**
 * Shared spoken-symbol names used by both Recent Speech letter-by-letter spelling and
 * `PunctuationMode.SPEAK_ALL`.
 */
object SpokenSymbols {

    val SYMBOLS: Map<String, String> = mapOf(
        "." to "dot",
        "," to "comma",
        ":" to "colon",
        ";" to "semicolon",
        "-" to "dash",
        "_" to "underscore",
        "/" to "slash",
        "\\" to "backslash",
        "@" to "at",
        "!" to "exclamation mark",
        "?" to "question mark",
        "(" to "left parenthesis",
        ")" to "right parenthesis",
        "[" to "left bracket",
        "]" to "right bracket",
        "{" to "left brace",
        "}" to "right brace",
        "*" to "star",
        "#" to "hash",
        "+" to "plus",
        "=" to "equals",
        "&" to "and",
        "%" to "percent",
        "$" to "dollar",
        "\"" to "quote",
        "'" to "apostrophe",
        "~" to "tilde",
        "`" to "backtick",
        "|" to "pipe",
        "<" to "less than",
        ">" to "greater than",
        "^" to "caret",
        "…" to "ellipsis",
        "—" to "em dash",
        "–" to "en dash",
        "•" to "bullet",
        "°" to "degree",
        "₹" to "rupee",
        "€" to "euro",
        "£" to "pound",
        "¥" to "yen",
        "«" to "left quote",
        "»" to "right quote",
        "“" to "open quote",
        "”" to "close quote",
        "‘" to "left quote",
        "’" to "right quote",
        "।" to "danda",
        "॥" to "double danda",
        "،" to "comma",
        "؛" to "semicolon",
        "؟" to "question mark",
        "。" to "period",
        "、" to "comma",
        "！" to "exclamation mark",
        "？" to "question mark",
        "©" to "copyright",
        "®" to "registered",
        "™" to "trademark",
        "§" to "section",
        "¶" to "paragraph"
    )

    private val SYMBOLS_BY_CHAR: Map<Char, String> =
        SYMBOLS.entries.associate { (k, v) -> k[0] to v }

    /** Maps punctuation, whitespace, and uppercase letters to spoken spelling tokens. */
    fun spokenSpellToken(ch: String): String {
        when (ch) {
            " " -> return "space"
            "\n", "\r\n", "\r" -> return "new line"
            "\t" -> return "tab"
        }
        if (ch.isBlank()) return ch
        SYMBOLS[ch]?.let { return it }
        if (ch.codePointCount(0, ch.length) == 1 && Character.isUpperCase(ch.codePointAt(0))) {
            return "capital $ch"
        }
        return ch
    }

    /**
     * Replaces punctuation and symbols in [editor] with their spoken names while respecting
     * existing [android.text.style.TtsSpan] boundaries and avoiding duplicate whitespace.
     */
    fun speakAllPunctuation(editor: SpanEditor) {
        val len = editor.current.length
        if (len == 0) return
        var i = len - 1
        while (i >= 0) {
            val cur = editor.current
            if (i < cur.length) {
                val c = cur[i]
                val spoken = SYMBOLS_BY_CHAR[c]
                if (spoken != null) {
                    val needLeading = i > 0 && !cur[i - 1].isWhitespace()
                    val needTrailing = i + 1 < cur.length && !cur[i + 1].isWhitespace()
                    val repl = buildString(spoken.length + 2) {
                        if (needLeading) append(' ')
                        append(spoken)
                        if (needTrailing) append(' ')
                    }
                    editor.replaceRange(i, i + 1, repl, protectTtsSpans = true)
                }
            }
            i--
        }
    }
}
