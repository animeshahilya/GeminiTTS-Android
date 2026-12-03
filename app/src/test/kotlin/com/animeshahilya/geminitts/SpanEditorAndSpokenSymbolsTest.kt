package com.animeshahilya.geminitts

import com.animeshahilya.geminitts.data.SpanEditor
import com.animeshahilya.geminitts.data.SpokenSymbols
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SpanEditorAndSpokenSymbolsTest {
    @Test fun excludedRangesRejectAnyOverlapWithWholeMatch() {
        val single = SpanEditor("acZ")
        single.replaceMatches(Regex("a[bc]"), excludedRanges = listOf(1..1)) { "X" }
        assertEquals("acZ", single.result().toString())

        val multiple = SpanEditor("acZab")
        multiple.replaceMatches(Regex("a[bc]"), excludedRanges = listOf(1..1)) { "X" }
        assertEquals("acZX", multiple.result().toString())
    }

    @Test fun punctuationSpacingUsesOriginalNeighborsWithoutDuplicatePadding() {
        val editor = SpanEditor("!?")
        SpokenSymbols.speakAllPunctuation(editor)
        val result = editor.result().toString()
        assertEquals("exclamation mark question mark", result)
        assertFalse(result.contains("  "))
    }
}
