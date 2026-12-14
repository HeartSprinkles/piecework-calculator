package com.chemical.piecework

import org.junit.Assert.*
import org.junit.Test

class QuickInputTest {
    private val sample = QuickInput("513", "518", "33.5 15.5", "46.5，39")
    @Test fun sameAsDetailedWithGaps() {
        val full = Shift("a", listOf(Line("1-513", "33.5"), Line("2-512", "15.5")),
            listOf(Line("6-516", "46.5"), Line("3-518", "39")))
        assertEquals(full.calculate().copy(ranges = ""), sample.score(""))
    }
    @Test fun zeroCountsAndSeparatorsWork() {
        assertEquals(2, sample.copy(right = "0 + 39、 46.5").score("").whole)
        assertEquals("473", QuickInput("518", "527", "33.5 15.5 27.5 10.5 36.5 25.5", "46.5+39+31+24+18+14").score("").total)
    }
    @Test fun badInputs() {
        for (bad in listOf("", "1,,2", "-1", "52", "1 2 3 4 5 6")) {
            assertThrows(IllegalArgumentException::class.java) { sample.copy(right = bad).score("") }
        }
        assertThrows(IllegalArgumentException::class.java) { sample.copy(last = "2").score("") }
    }
    @Test fun manualWithoutIds() {
        assertEquals("185", sample.copy(first = "", last = "").score("1").total)
    }
}
