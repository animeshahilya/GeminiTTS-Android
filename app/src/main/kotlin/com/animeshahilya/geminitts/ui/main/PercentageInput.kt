package com.animeshahilya.geminitts.ui.main

import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Locale-aware parser and formatter for exact percentage (`175%`) and multiplier (`1.75x`) input
 * dialogs on speech rate, pitch, and volume sliders.
 */
object PercentageInput {

    /**
     * Parses [raw] into a factor within [minFactor]..[maxFactor] (inclusive), rounded to `0.01x`
     * (nearest whole percentage). Accepts:
     * - explicit percentages like `"150%"`, `"150 %"`, `"175.5%"`,
     * - explicit multipliers like `"1.75x"`, `"2×"`, `"1,75x"`,
     * - bare numbers: interpreted as factor when in `[minFactor, maxFactor]`, or as percentage when
     *   in `[minFactor * 100, maxFactor * 100]`.
     * Returns `null` when malformed or outside the allowed range.
     */
    fun parseFactor(
        raw: String,
        minFactor: Float,
        maxFactor: Float,
        locale: Locale = Locale.getDefault()
    ): Float? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        val isPercent = trimmed.endsWith('%')
        val isMultiplier = trimmed.endsWith('x', ignoreCase = true) || trimmed.endsWith('×')
        val numericPart = when {
            isPercent || isMultiplier -> trimmed.dropLast(1).trim()
            else -> trimmed
        }
        val parsed = parseDecimal(numericPart, locale) ?: return null
        if (!parsed.isFinite()) return null

        val minPercent = (minFactor * 100f).roundToInt().toDouble()
        val maxPercent = (maxFactor * 100f).roundToInt().toDouble()

        val factor = when {
            isPercent -> parsed / 100.0
            isMultiplier -> parsed
            parsed >= minFactor - 1e-4 && parsed <= maxFactor + 1e-4 -> parsed
            parsed >= minPercent - 1e-3 && parsed <= maxPercent + 1e-3 -> parsed / 100.0
            else -> return null
        }

        val roundedPercent = (factor * 100.0).roundToInt()
        val finalFactor = roundedPercent / 100f
        if (finalFactor < minFactor - 0.001f || finalFactor > maxFactor + 0.001f) return null
        return finalFactor.coerceIn(minFactor, maxFactor)
    }

    /** Parses [raw] as an integer percentage (`25` or `"25%"`) within [minPercent]..[maxPercent]. */
    fun parsePercent(
        raw: String,
        minPercent: Int,
        maxPercent: Int,
        locale: Locale = Locale.getDefault()
    ): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val clean = if (trimmed.endsWith('%')) trimmed.dropLast(1).trim() else trimmed
        val parsed = parseDecimal(clean, locale) ?: return null
        if (!parsed.isFinite()) return null
        val pct = parsed.roundToInt()
        return if (pct in minPercent..maxPercent) pct else null
    }

    /** Formats a factor as a clean editable percentage string (e.g. `1.5f -> "150%"`). */
    fun formatPercent(factor: Float): String = "${(factor * 100f).roundToInt()}%"

    internal fun parseDecimal(raw: String, locale: Locale = Locale.getDefault()): Double? {
        if (raw.isEmpty()) return null
        val localeSep = DecimalFormatSymbols.getInstance(locale).decimalSeparator
        val sb = StringBuilder(raw.length)
        var sawDecimal = false
        var sawDigit = false
        for ((idx, ch) in raw.withIndex()) {
            when {
                ch == '+' && idx == 0 -> Unit
                ch == '-' && idx == 0 -> return null
                ch == '.' || ch == localeSep || (localeSep != ',' && ch == ',') -> {
                    if (sawDecimal) return null
                    sawDecimal = true
                    sb.append('.')
                }
                else -> {
                    val d = Character.digit(ch, 10)
                    if (d !in 0..9) return null
                    sawDigit = true
                    sb.append(('0'.code + d).toChar())
                }
            }
        }
        if (!sawDigit) return null
        return sb.toString().toDoubleOrNull()
    }
}
