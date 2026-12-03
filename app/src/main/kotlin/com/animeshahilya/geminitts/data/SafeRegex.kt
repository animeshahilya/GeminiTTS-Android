package com.animeshahilya.geminitts.data

/**
 * Guards user dictionary regexes against catastrophic backtracking and empty-string matches,
 * ensuring a single bad pattern can never freeze TalkBack on a blind user's phone.
 */
object SafeRegex {

    const val MAX_PATTERN = 200
    private const val MAX_REPEAT = 64
    private val BRACE = Regex("""\{(\d+)(?:,(\d*))?\}""")

    /** Returns an error explanation if [pattern] is unsafe or invalid, or null if safe. */
    fun validate(pattern: String): String? {
        if (pattern.isEmpty()) return "Enter a pattern."
        if (pattern.length > MAX_PATTERN) return "Pattern is too long (max $MAX_PATTERN characters)."
        if (BRACE.findAll(pattern).any { m ->
                (m.groupValues[1].toIntOrNull() ?: 0) > MAX_REPEAT ||
                    (m.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0) > MAX_REPEAT
            }
        ) return "Pattern repeat is too large (max $MAX_REPEAT)."
        if (!backtracksSafely(pattern)) {
            return "Pattern has nested or multiple wildcards that could freeze speech."
        }
        val compiled = runCatching {
            Regex(pattern, setOf(RegexOption.IGNORE_CASE))
        }.getOrElse {
            return "That pattern isn't a valid regular expression."
        }
        // Probing only "" misses patterns like \b or (?=OTP) that match empty inside real text.
        val probes = listOf("", "a", "a b", "0a", "OTP 12", "xyz abc", "Mr. Smith 12")
        if (probes.any { probe -> compiled.findAll(probe).any { it.range.isEmpty() } }) {
            return "Pattern cannot match empty text (like .* or ^)."
        }
        return null
    }

    fun compile(pattern: String, caseSensitive: Boolean): Regex? {
        if (validate(pattern) != null) return null
        val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
        return runCatching { Regex(pattern, options) }.getOrNull()
    }

    /**
     * Ported from eSpeak NG's SafeRegex: allows at most one variable repeat (*, +, {n,m}),
     * never attached to a group (...), and at most three ? quantifiers.
     */
    fun backtracksSafely(p: String): Boolean {
        var repeats = 0
        var optionals = 0
        var afterGroup = false
        var afterQuantifier = false
        var inClass = false
        var i = 0
        while (i < p.length) {
            val c = p[i]
            if (c == '\\') {
                if (i + 1 < p.length && p[i + 1] == 'Q') {
                    val end = p.indexOf("\\E", i + 2)
                    i = if (end < 0) p.length else end + 2
                } else {
                    i += 2
                }
                afterGroup = false
                afterQuantifier = false
                continue
            }
            if (inClass) {
                if (c == ']') inClass = false
                i++
                continue
            }
            if (afterQuantifier && (c == '?' || c == '+')) {
                afterQuantifier = false
                i++
                continue
            }
            if (c == '*' || c == '+') {
                if (afterGroup || ++repeats > 1) return false
                afterGroup = false
                afterQuantifier = true
                i++
                continue
            }
            if (c == '{') {
                val repEnd = repeatEnd(p, i)
                if (repEnd > 0) {
                    if (afterGroup || ++repeats > 1) return false
                    i = repEnd + 1
                    afterGroup = false
                    afterQuantifier = true
                    continue
                }
                val exEnd = exactEnd(p, i)
                if (exEnd > 0) {
                    i = exEnd + 1
                    afterGroup = false
                    afterQuantifier = true
                    continue
                }
            }
            if (c == '?' && !(i > 0 && p[i - 1] == '(')) {
                if (++optionals > 3) return false
                afterGroup = false
                afterQuantifier = true
                i++
                continue
            }
            afterQuantifier = false
            afterGroup = c == ')'
            if (c == '[') {
                inClass = true
                if (i + 1 < p.length && p[i + 1] == '^') i++
                if (i + 1 < p.length && p[i + 1] == ']') i++
            }
            i++
        }
        return true
    }

    private fun repeatEnd(p: String, start: Int): Int {
        var i = start + 1
        val lowerStart = i
        while (i < p.length && p[i] in '0'..'9') i++
        val lower = p.substring(lowerStart, i).toIntOrNull() ?: return -1
        if (i == start + 1 || i >= p.length || p[i] != ',') return -1
        if (lower > MAX_REPEAT) return -1
        i++
        if (i < p.length && p[i] == '}') return i // {n,} open-ended repeat is still one variable repeat
        val upperStart = i
        while (i < p.length && p[i] in '0'..'9') i++
        val upper = p.substring(upperStart, i).toIntOrNull() ?: return -1
        if (upper > MAX_REPEAT || upper < lower) return -1
        return if (i < p.length && p[i] == '}') i else -1
    }

    private fun exactEnd(p: String, start: Int): Int {
        var i = start + 1
        val digitStart = i
        while (i < p.length && p[i] in '0'..'9') i++
        if (i == digitStart || (p.substring(digitStart, i).toIntOrNull() ?: return -1) > MAX_REPEAT) return -1
        return if (i < p.length && p[i] == '}') i else -1
    }
}
