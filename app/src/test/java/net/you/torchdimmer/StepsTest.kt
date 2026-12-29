package net.you.torchdimmer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StepsTest {
    @Test fun noDimming() = assertEquals(listOf(1), Steps.levels(1))

    @Test fun fewLevelsUsesAll() {
        assertEquals(listOf(1, 2), Steps.levels(2))
        assertEquals(listOf(1, 2, 3, 4, 5), Steps.levels(5))
    }

    @Test fun manyLevelsStrictlyIncreasingFromOneToMax() {
        for (max in 2..400) {
            val l = Steps.levels(max)
            assertEquals(1, l.first())
            assertEquals(max, l.last())
            assertEquals(minOf(Steps.MAX_STEPS, max), l.size)
            for (i in 1 until l.size) assertTrue("max=$max $l", l[i] > l[i - 1])
        }
    }

    // 25^(i/5) = 1, 1.9, 3.6, 6.9, 13.1, 25
    @Test fun geometricSpacing() = assertEquals(listOf(1, 2, 4, 7, 13, 25), Steps.levels(25))

    @Test fun stepFor() {
        val l = listOf(1, 2, 4, 7, 13, 25)
        assertEquals(0, Steps.stepFor(1, l))
        assertEquals(2, Steps.stepFor(5, l))
        assertEquals(5, Steps.stepFor(25, l))
        assertEquals(0, Steps.stepFor(0, l))
    }

    @Test fun tapCycle() {
        assertEquals(0, Steps.nextOnTap(on = false, currentStep = 3, stepCount = 6, msSinceLastTap = 0))
        assertEquals(1, Steps.nextOnTap(true, 0, 6, 1_000))
        assertEquals(-1, Steps.nextOnTap(true, 5, 6, 1_000))
        assertEquals(-1, Steps.nextOnTap(true, 1, 6, 60_000))
        assertEquals(-1, Steps.nextOnTap(true, 0, 1, 500))
    }
}
