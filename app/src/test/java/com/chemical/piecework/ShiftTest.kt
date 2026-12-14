package com.chemical.piecework

import org.junit.Assert.*
import org.junit.Test

class ShiftTest {
    private val example = Shift("id", listOf(Line("1-513", "33.5")), listOf(Line("3-518", "39"), Line("6-516", "46.5")))

    @Test fun globalSequenceIncludesGapsBetweenOutgoingBatches() {
        assertEquals(Score("33.5", "85.5", 3, "514–515、517", "270.5"), example.calculate())
    }
    @Test fun skipsGapsBeforeLastIncomingAndUsesBothSides() {
        val old = example.copy(incoming = example.incoming + Line("4-515", "10.5"))
        assertEquals(Score("44", "85.5", 1, "517", "180"), old.calculate())
    }
    @Test fun transcribedSubtotals() {
        fun lines(first: Int, scores: String) = scores.split(' ').mapIndexed { i, s -> Line("${i+1}-${first+i}", s) }
        val shift = Shift("sample", lines(513, "33.5 15.5 27.5 10.5 36.5 25.5"), lines(519, "46.5 39 31 24 18 14"))
        assertEquals(Score("149", "172.5", 0, "", "321.5"), shift.calculate())
    }
    @Test fun rolloverNeedsManualCount() {
        val shift = example.copy(outgoing = listOf(Line("1-1", "2")))
        assertThrows(IllegalArgumentException::class.java) { shift.calculate() }
        assertEquals("136.5", shift.copy(manual = "2").calculate().total)
    }
    @Test fun rejectsDuplicateInvalidOrMissingEntries() {
        for (line in listOf(Line("9-516", "1"), Line("x", "1"), Line("2-520", ""), Line("2-520", "51"))) {
            assertThrows(IllegalArgumentException::class.java) { example.copy(outgoing = example.outgoing + line).calculate() }
        }
    }
}
