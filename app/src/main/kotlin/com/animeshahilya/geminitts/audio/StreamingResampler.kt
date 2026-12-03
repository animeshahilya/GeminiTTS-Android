package com.animeshahilya.geminitts.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Streaming polyphase Hann-windowed sinc resampler for 1- or 2-channel 16-bit little-endian PCM.
 * Keeps filter overlap across chunks so sample-rate transitions between mixed-language or fallback
 * voices stay click-free without breaking [android.speech.tts.SynthesisCallback] format lock.
 */
class StreamingResampler(
    val srcRate: Int,
    val dstRate: Int,
    val channels: Int
) {
    init {
        require(srcRate > 0) { "srcRate must be positive: $srcRate" }
        require(dstRate > 0) { "dstRate must be positive: $dstRate" }
        require(channels in 1..2) { "Unsupported channel count: $channels" }
    }

    val isPassthrough: Boolean = srcRate == dstRate
    private val step = srcRate.toDouble() / dstRate.toDouble()
    private val coeffs = if (isPassthrough) FloatArray(0) else kernelFor(srcRate, dstRate)

    private var histFrames = 1024
    private var hist = FloatArray(histFrames * channels)
    private var histStartFrame = -(RADIUS - 1).toLong()
    private var bufferedFrames = if (isPassthrough) 0 else RADIUS - 1
    private var totalInputFrames = 0L
    private var nextInputPos = 0.0
    private var flushed = false

    /** Resamples [length] bytes from [bytes] starting at [offset]. */
    fun process(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size - offset): ByteArray {
        val frameBytes = channels * 2
        val validBytes = (length / frameBytes) * frameBytes
        if (validBytes <= 0) return EMPTY
        if (isPassthrough) {
            return if (offset == 0 && validBytes == bytes.size) bytes.copyOf()
            else bytes.copyOfRange(offset, offset + validBytes)
        }
        val inFrames = validBytes / frameBytes
        ensureHistoryCapacity(bufferedFrames + inFrames)
        var byteIdx = offset
        var histIdx = bufferedFrames * channels
        for (f in 0 until inFrames) {
            for (c in 0 until channels) {
                val lo = bytes[byteIdx++].toInt() and 0xFF
                val hi = bytes[byteIdx++].toInt()
                hist[histIdx++] = ((hi shl 8) or lo).toFloat()
            }
        }
        bufferedFrames += inFrames
        totalInputFrames += inFrames
        return drainAvailable(endLimitFrames = Long.MAX_VALUE)
    }

    /** Pads the tail with zeros and drains remaining frames corresponding to the input stream. */
    fun flush(): ByteArray {
        if (flushed) return EMPTY
        flushed = true
        if (isPassthrough || totalInputFrames == 0L) return EMPTY
        ensureHistoryCapacity(bufferedFrames + RADIUS + 2)
        // Zero tail frames let the right wing of the sinc kernel cover every final input sample.
        val zeroStart = bufferedFrames * channels
        val zeroEnd = (bufferedFrames + RADIUS + 2) * channels
        hist.fill(0f, zeroStart, zeroEnd)
        bufferedFrames += RADIUS + 2
        return drainAvailable(endLimitFrames = totalInputFrames)
    }

    private fun drainAvailable(endLimitFrames: Long): ByteArray {
        val availEndFrame = histStartFrame + bufferedFrames
        val estimated = (((availEndFrame - nextInputPos).coerceAtLeast(0.0)) / step).toInt() + 8
        val outSamples = FloatArray(estimated * channels)
        var outCount = 0

        while (true) {
            if (endLimitFrames != Long.MAX_VALUE && nextInputPos >= endLimitFrames.toDouble()) break
            val baseFrame = floor(nextInputPos).toLong()
            val rightNeededFrame = baseFrame + RADIUS
            if (rightNeededFrame >= availEndFrame) break
            val firstFrame = baseFrame - (RADIUS - 1)
            val firstIdx = (firstFrame - histStartFrame).toInt()
            if (firstIdx < 0) break

            val frac = nextInputPos - baseFrame.toDouble()
            val phase = (frac * PHASES).toInt().coerceIn(0, PHASES - 1)
            val kernelBase = phase * TAPS

            if (outCount + channels > outSamples.size) break
            if (channels == 1) {
                var sum = 0f
                for (t in 0 until TAPS) {
                    sum += hist[firstIdx + t] * coeffs[kernelBase + t]
                }
                outSamples[outCount++] = sum
            } else {
                var sumL = 0f
                var sumR = 0f
                var idx = firstIdx * 2
                for (t in 0 until TAPS) {
                    val k = coeffs[kernelBase + t]
                    sumL += hist[idx++] * k
                    sumR += hist[idx++] * k
                }
                outSamples[outCount++] = sumL
                outSamples[outCount++] = sumR
            }
            nextInputPos += step
        }

        // Keep RADIUS - 1 frames left of the next floor(nextInputPos) for upcoming calls.
        val keepFromFrame = floor(nextInputPos).toLong() - (RADIUS - 1)
        val drop = (keepFromFrame - histStartFrame).toInt()
        if (drop > 0 && drop <= bufferedFrames) {
            val remainingFrames = bufferedFrames - drop
            if (remainingFrames > 0) {
                System.arraycopy(hist, drop * channels, hist, 0, remainingFrames * channels)
            }
            bufferedFrames = remainingFrames
            histStartFrame += drop
        }

        if (outCount == 0) return EMPTY
        val out = ByteArray(outCount * 2)
        var b = 0
        for (i in 0 until outCount) {
            val s = outSamples[i].roundToInt().coerceIn(-32768, 32767)
            out[b++] = (s and 0xFF).toByte()
            out[b++] = ((s ushr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun ensureHistoryCapacity(requiredFrames: Int) {
        if (requiredFrames <= histFrames) return
        var newFrames = histFrames
        while (newFrames < requiredFrames) newFrames *= 2
        val grown = FloatArray(newFrames * channels)
        if (bufferedFrames > 0) {
            System.arraycopy(hist, 0, grown, 0, bufferedFrames * channels)
        }
        hist = grown
        histFrames = newFrames
    }

    companion object {
        const val RADIUS = 16
        const val TAPS = RADIUS * 2
        const val PHASES = 512
        private val EMPTY = ByteArray(0)
        private const val MAX_CACHED_KERNELS = 16

        private val kernelCache = object : LinkedHashMap<Long, FloatArray>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, FloatArray>?): Boolean =
                size > MAX_CACHED_KERNELS
        }

        /** Adapts 16-bit PCM between mono and stereo when [srcChannels] != [dstChannels]. */
        fun adaptChannels(bytes: ByteArray, srcChannels: Int, dstChannels: Int): ByteArray {
            if (srcChannels == dstChannels) return bytes
            if (srcChannels == 1 && dstChannels == 2) {
                val valid = (bytes.size / 2) * 2
                val out = ByteArray(valid * 2)
                var i = 0
                var o = 0
                while (i < valid) {
                    val lo = bytes[i++]
                    val hi = bytes[i++]
                    out[o++] = lo
                    out[o++] = hi
                    out[o++] = lo
                    out[o++] = hi
                }
                return out
            }
            if (srcChannels == 2 && dstChannels == 1) {
                val valid = (bytes.size / 4) * 4
                val out = ByteArray(valid / 2)
                var i = 0
                var o = 0
                while (i < valid) {
                    val l = (((bytes[i + 1].toInt() shl 8) or (bytes[i].toInt() and 0xFF)))
                    val r = (((bytes[i + 3].toInt() shl 8) or (bytes[i + 2].toInt() and 0xFF)))
                    i += 4
                    val avg = ((l + r) shr 1).coerceIn(-32768, 32767)
                    out[o++] = (avg and 0xFF).toByte()
                    out[o++] = ((avg ushr 8) and 0xFF).toByte()
                }
                return out
            }
            error("Unsupported channel adaptation: $srcChannels -> $dstChannels")
        }

        private fun kernelFor(srcRate: Int, dstRate: Int): FloatArray {
            val key = (srcRate.toLong() shl 32) or (dstRate.toLong() and 0xFFFFFFFFL)
            synchronized(kernelCache) {
                kernelCache[key]?.let { return it }
            }
            // Anti-alias low-pass when downsampling; full Nyquist passband when upsampling.
            val cutoff = if (dstRate < srcRate) (dstRate.toDouble() / srcRate.toDouble()) * 0.95 else 1.0
            val table = FloatArray(PHASES * TAPS)
            val tmp = DoubleArray(TAPS)
            for (phase in 0 until PHASES) {
                val frac = phase.toDouble() / PHASES.toDouble()
                var sum = 0.0
                for (t in 0 until TAPS) {
                    val dist = ((RADIUS - 1) - t).toDouble() + frac
                    val absDist = abs(dist)
                    val tap = if (absDist >= RADIUS.toDouble()) {
                        0.0
                    } else {
                        val x = dist * cutoff
                        val sinc = if (abs(x) < 1e-9) 1.0 else sin(PI * x) / (PI * x)
                        val hann = 0.5 * (1.0 + cos(PI * dist / RADIUS.toDouble()))
                        sinc * hann
                    }
                    tmp[t] = tap
                    sum += tap
                }
                val norm = if (sum != 0.0) 1.0 / sum else 1.0
                val base = phase * TAPS
                for (t in 0 until TAPS) {
                    table[base + t] = (tmp[t] * norm).toFloat()
                }
            }
            synchronized(kernelCache) {
                kernelCache[key] = table
            }
            return table
        }
    }
}
