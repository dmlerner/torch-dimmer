package net.you.torchdimmer

import kotlin.math.pow
import kotlin.math.roundToInt

/** Pure brightness-step logic, no Android types (unit tested). */
object Steps {
    /** Most buttons the 4x1 widget shows, and the most taps the 1x1 cycles through. */
    const val MAX_STEPS = 6

    /** Taps closer together than this keep brightening; a slower tap turns the light off. */
    const val TAP_WINDOW_MS = 5_000L

    /**
     * Hardware strength levels for each step, dimmest first, spaced geometrically so each tap
     * looks like a similar jump (eyes see brightness roughly logarithmically).
     * maxLevel <= 1 means the phone has no dimming: a single on step.
     */
    fun levels(maxLevel: Int): List<Int> {
        if (maxLevel <= 1) return listOf(1)
        val n = minOf(MAX_STEPS, maxLevel)
        val out = mutableListOf<Int>()
        for (i in 0 until n) {
            var v = maxLevel.toDouble().pow(i.toDouble() / (n - 1)).roundToInt().coerceIn(1, maxLevel)
            if (out.isNotEmpty() && v <= out.last()) v = out.last() + 1
            out += v
        }
        // Rounding bumps can overshoot near the top; pin the last step to max and squeeze back.
        out[n - 1] = maxLevel
        for (i in n - 2 downTo 0) if (out[i] >= out[i + 1]) out[i] = out[i + 1] - 1
        return out
    }

    /** Index of the step a raw level belongs to (highest step whose level is <= it). */
    fun stepFor(level: Int, levels: List<Int>): Int =
        levels.indexOfLast { it <= level }.coerceAtLeast(0)

    /**
     * What one tap on the 1x1 widget does. Returns the step to go to, or -1 for off.
     * Off -> dimmest. On and tapped again soon -> one step brighter. At max, or after a pause -> off.
     */
    fun nextOnTap(on: Boolean, currentStep: Int, stepCount: Int, msSinceLastTap: Long): Int = when {
        !on -> 0
        msSinceLastTap > TAP_WINDOW_MS -> -1
        currentStep >= stepCount - 1 -> -1
        else -> currentStep + 1
    }
}
