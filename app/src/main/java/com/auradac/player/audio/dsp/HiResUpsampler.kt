package com.auradac.player.audio.dsp

/**
 * Zero-GC real-time 4-point Cubic Hermite (Catmull-Rom) stereo audio upsampler.
 *
 * Upgrades normal 44.1 / 48 kHz tracks into smooth 88.2 / 96 / 192 kHz Hi-Res float streams
 * before 64-bit DSP & ultrasonic imaging filtering — avoiding coarse OS SRC artifacts.
 */
class HiResUpsampler {
    private var prevL = FloatArray(3)
    private var prevR = FloatArray(3)
    private var hasHistory = false
    private var fracPos = 0.0
    private var lastInRate = 0
    private var lastOutRate = 0

    fun reset() {
        prevL.fill(0f)
        prevR.fill(0f)
        hasHistory = false
        fracPos = 0.0
        lastInRate = 0
        lastOutRate = 0
    }

    /**
     * Upsamples interleaved stereo [input] ([inFrames] frames at [inRateHz]) to [outRateHz].
     * Reuses [outBuffer] if large enough (zero-allocation steady state).
     * Returns Pair(buffer, outFrames).
     */
    fun process(
        input: FloatArray,
        inFrames: Int,
        inRateHz: Int,
        outRateHz: Int,
        outBuffer: FloatArray? = null
    ): Pair<FloatArray, Int> {
        if (inFrames <= 0 || inRateHz <= 0 || outRateHz <= inRateHz) {
            return Pair(input, inFrames)
        }
        if (lastInRate != inRateHz || lastOutRate != outRateHz) {
            fracPos = 0.0
            lastInRate = inRateHz
            lastOutRate = outRateHz
        }
        val ratio = outRateHz.toDouble() / inRateHz.toDouble()
        val invRatio = 1.0 / ratio
        val maxOutFrames = ((inFrames * ratio) + 4).toInt().coerceAtLeast(1)
        val needed = maxOutFrames * 2
        val out = if (outBuffer != null && outBuffer.size >= needed) outBuffer else FloatArray(needed)

        if (!hasHistory) {
            val l0 = input[0]
            val r0 = input[1]
            prevL[0] = l0; prevL[1] = l0; prevL[2] = l0
            prevR[0] = r0; prevR[1] = r0; prevR[2] = r0
            hasHistory = true
        }

        fun sampleL(idx: Int): Float = when {
            idx < 0 -> prevL[(3 + idx).coerceIn(0, 2)]
            idx < inFrames -> input[idx * 2]
            else -> input[(inFrames - 1) * 2]
        }
        fun sampleR(idx: Int): Float = when {
            idx < 0 -> prevR[(3 + idx).coerceIn(0, 2)]
            idx < inFrames -> input[idx * 2 + 1]
            else -> input[(inFrames - 1) * 2 + 1]
        }

        var pos = fracPos
        var outFrames = 0
        while (pos < inFrames && outFrames < maxOutFrames) {
            val idx = pos.toInt()
            val t = (pos - idx).toFloat()

            // 4-point Catmull-Rom spline interpolation (C1 continuous, ultra-low aliasing)
            val l0 = sampleL(idx - 1)
            val l1 = sampleL(idx)
            val l2 = sampleL(idx + 1)
            val l3 = sampleL(idx + 2)

            val r0 = sampleR(idx - 1)
            val r1 = sampleR(idx)
            val r2 = sampleR(idx + 1)
            val r3 = sampleR(idx + 2)

            out[outFrames * 2] = hermite(l0, l1, l2, l3, t).coerceIn(-1.2f, 1.2f)
            out[outFrames * 2 + 1] = hermite(r0, r1, r2, r3, t).coerceIn(-1.2f, 1.2f)
            outFrames++
            pos += invRatio
        }
        fracPos = (pos - inFrames).coerceAtLeast(0.0)

        // Save tail 3 frames for seamless block boundary continuity
        prevL[0] = sampleL(inFrames - 3)
        prevL[1] = sampleL(inFrames - 2)
        prevL[2] = sampleL(inFrames - 1)
        prevR[0] = sampleR(inFrames - 3)
        prevR[1] = sampleR(inFrames - 2)
        prevR[2] = sampleR(inFrames - 1)

        return Pair(out, outFrames)
    }

    private fun hermite(y0: Float, y1: Float, y2: Float, y3: Float, t: Float): Float {
        val c0 = y1
        val c1 = 0.5f * (y2 - y0)
        val c2 = y0 - 2.5f * y1 + 2.0f * y2 - 0.5f * y3
        val c3 = 0.5f * (y3 - y0) + 1.5f * (y1 - y2)
        return ((c3 * t + c2) * t + c1) * t + c0
    }
}
