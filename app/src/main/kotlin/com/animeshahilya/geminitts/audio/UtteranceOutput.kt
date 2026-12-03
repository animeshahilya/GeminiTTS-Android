package com.animeshahilya.geminitts.audio

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback

/**
 * Coordinates a single Android [SynthesisCallback] across multi-segment synthesis runs (e.g.
 * script-based language switches or GenAI-to-standard fallbacks).
 *
 * Guarantees [SynthesisCallback.start] and [SynthesisCallback.done] execute once per utterance,
 * locks the first segment's sample rate and channel count, transparently adapts/resamples later
 * segments whose audio format differs, and translates segment-local `rangeStart` markers and char
 * offsets into monotonically increasing caller timeline coordinates.
 */
class UtteranceOutput(
    private val callback: SynthesisCallback,
    private val isCancelled: () -> Boolean
) {
    var started = false
        private set
    var finished = false
        private set
    var targetRate = 0
        private set
    var targetChannels = 0
        private set
    private var targetFrameBytes = 2
    private var maxBufferBytes = 4096

    private var framesEmitted = 0L
    private var lastRangeMarker = 0

    /**
     * Opens a segment callback mapping segment-local char offsets `[0, processedLen]` back to the
     * caller's `[rawStart, rawEnd]` range (used when forwarding `onRangeStart`).
     */
    fun openSegment(
        rawStart: Int = 0,
        rawEnd: Int = 0,
        processedLen: Int = (rawEnd - rawStart).coerceAtLeast(0)
    ): SynthesisCallback = SegmentSink(rawStart, rawEnd, processedLen)

    /** Emits [pauseMs] of silence at the locked utterance format (no-op until started). */
    fun emitSilence(pauseMs: Int) {
        if (!started || finished || pauseMs <= 0 || isCancelled()) return
        val pauseFrames = (targetRate.toLong() * pauseMs / 1000L).toInt().coerceAtLeast(0)
        if (pauseFrames > 0) emitTarget(ByteArray(pauseFrames * targetFrameBytes), 0, pauseFrames * targetFrameBytes)
    }

    /** Ends the utterance once, flushing an empty valid stream if no audio arrived before finish. */
    fun finish(defaultSampleRate: Int = 24_000) {
        if (finished) return
        finished = true
        if (!started && !isCancelled()) {
            val status = callback.start(defaultSampleRate, AudioFormat.ENCODING_PCM_16BIT, 1)
            if (status == 0) {
                started = true
                targetRate = defaultSampleRate
                targetChannels = 1
                targetFrameBytes = 2
            }
        }
        // A platform stop must suppress the terminal callback, like every other emission path.
        if (started && !isCancelled()) callback.done()
    }

    private fun startTarget(rate: Int, encoding: Int, channels: Int): Int {
        if (started) return 0
        val ch = channels.coerceIn(1, 2)
        val status = callback.start(rate, encoding, ch)
        if (status == 0) {
            started = true
            targetRate = rate
            targetChannels = ch
            targetFrameBytes = ch * 2
            val max = runCatching { callback.maxBufferSize }.getOrDefault(4096)
            maxBufferBytes = ((max / targetFrameBytes) * targetFrameBytes).takeIf { it > 0 } ?: 4096
        }
        return status
    }

    private fun emitTarget(bytes: ByteArray, offset: Int, length: Int) {
        var sent = 0
        while (sent < length && !isCancelled()) {
            val chunk = minOf(maxBufferBytes, length - sent)
            val status = callback.audioAvailable(bytes, offset + sent, chunk)
            check(status == 0) { "SynthesisCallback.audioAvailable rejected audio: $status" }
            sent += chunk
            framesEmitted += chunk / targetFrameBytes
        }
    }

    private inner class SegmentSink(
        private val rawStart: Int,
        private val rawEnd: Int,
        private val processedLen: Int
    ) : SynthesisCallback {
        private var segRate = 0
        private var segChannels = 1
        private var segStartFrames = 0L
        private var resampler: StreamingResampler? = null
        private var segmentStarted = false
        private var segmentDone = false

        override fun getMaxBufferSize(): Int = maxBufferBytes

        override fun start(sampleRateInHz: Int, audioFormat: Int, channelCount: Int): Int {
            if (segmentStarted) return 0
            segRate = sampleRateInHz
            segChannels = channelCount.coerceIn(1, 2)
            val status = if (!started) {
                startTarget(sampleRateInHz, audioFormat, segChannels)
            } else {
                0
            }
            if (status != 0) return status
            segmentStarted = true
            segStartFrames = framesEmitted
            if (segRate != targetRate) {
                resampler = StreamingResampler(segRate, targetRate, targetChannels)
            }
            return 0
        }

        override fun audioAvailable(buffer: ByteArray, offset: Int, length: Int): Int {
            if (!segmentStarted || segmentDone || length <= 0) return 0
            val slice = if (offset == 0 && length == buffer.size) {
                buffer
            } else {
                buffer.copyOfRange(offset, offset + length)
            }
            val channelAdapted = StreamingResampler.adaptChannels(slice, segChannels, targetChannels)
            val activeResampler = resampler
            if (activeResampler == null) {
                emitTarget(channelAdapted, 0, channelAdapted.size)
            } else {
                val resampled = activeResampler.process(channelAdapted, 0, channelAdapted.size)
                if (resampled.isNotEmpty()) emitTarget(resampled, 0, resampled.size)
            }
            return 0
        }

        override fun done(): Int {
            if (segmentDone) return 0
            segmentDone = true
            resampler?.let {
                val tail = it.flush()
                if (tail.isNotEmpty()) emitTarget(tail, 0, tail.size)
            }
            return 0
        }

        override fun error() {
            segmentDone = true
        }

        override fun error(errorCode: Int) {
            segmentDone = true
        }

        override fun hasStarted(): Boolean = segmentStarted

        override fun hasFinished(): Boolean = segmentDone

        override fun rangeStart(markerInFrames: Int, start: Int, end: Int) {
            if (!started || finished || end <= start || rawEnd <= rawStart) return
            val rateScaled = if (segRate > 0 && targetRate > 0 && segRate != targetRate) {
                ((markerInFrames.toLong().coerceAtLeast(0L) * targetRate) / segRate)
            } else {
                markerInFrames.toLong().coerceAtLeast(0L)
            }
            val absMarker = (segStartFrames + rateScaled)
                .coerceIn(lastRangeMarker.toLong(), Int.MAX_VALUE.toLong())
                .toInt()
            lastRangeMarker = absMarker

            val (mappedStart, mappedEnd) = mapCharRange(start, end)
            if (mappedEnd > mappedStart) {
                callback.rangeStart(absMarker, mappedStart, mappedEnd)
            }
        }

        private fun mapCharRange(start: Int, end: Int): Pair<Int, Int> {
            val rawSpan = rawEnd - rawStart
            if (processedLen <= 0 || processedLen == rawSpan) {
                val s = (rawStart + start).coerceIn(rawStart, rawEnd - 1)
                val e = (rawStart + end).coerceIn(s + 1, rawEnd)
                return s to e
            }
            val s = (rawStart + (start.toLong() * rawSpan / processedLen).toInt()).coerceIn(rawStart, rawEnd - 1)
            val e = (rawStart + ((end.toLong() * rawSpan + processedLen - 1) / processedLen).toInt())
                .coerceIn(s + 1, rawEnd)
            return s to e
        }
    }
}
