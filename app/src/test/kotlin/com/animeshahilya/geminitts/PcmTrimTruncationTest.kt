package com.animeshahilya.geminitts

import com.animeshahilya.geminitts.audio.LeadingSilenceTrimmer
import org.junit.Assert.assertArrayEquals
import org.junit.Test

class PcmTrimTruncationTest {
    @Test fun oddTrailingByteIsTruncatedOnUnchangedClip() {
        val result = LeadingSilenceTrimmer.trimClip(
            byteArrayOf(1, 2, 3, 4, 5),
            sampleRateHz = 8_000,
            channels = 1,
            trimLead = false,
            trimTail = false
        )
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), result)
    }

    @Test fun oddTrailingByteIsTruncatedForOneFrameClip() {
        val result = LeadingSilenceTrimmer.trimClip(
            byteArrayOf(1, 2, 3),
            sampleRateHz = 8_000,
            channels = 1,
            trimLead = false,
            trimTail = false
        )
        assertArrayEquals(byteArrayOf(1, 2), result)
    }
}
