package com.chemical.piecework

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PayrollTest {
    private val base = Rate(product = " 管材 ", process = "切割", good = " 01.000 ")

    private fun quote(ticket: Ticket, rate: Rate = base) = Payroll.quote(rate, ticket, 123L)

    private fun rejected(block: () -> Unit) {
        try {
            block()
            fail("应拒绝无效输入")
        } catch (error: IllegalArgumentException) {
            assertTrue(error.message.orEmpty().any { it in '一'..'龥' })
        }
    }

    @Test fun normalizesWithoutChangingIdentity() {
        val input = base.copy(tiers = " 2．00：1.0， 4 : 2.50 ", ratio = "99")
        val normalized = Payroll.validate(input)
        assertEquals(input.copy(product = "管材", good = "1", redo = "0", material = "0",
            penalty = "0", tiers = "2:1,4:2.5", ratio = ""), normalized)
        assertEquals(normalized, Payroll.validate(normalized))
    }

    @Test fun validatesRequiredFieldsAndNonnegativePrices() {
        for (rate in listOf(base.copy(product = " "), base.copy(process = ""), base.copy(good = "", tiers = "1:2"),
            base.copy(good = "-1"), base.copy(redo = "-0.1"), base.copy(material = "1e3"), base.copy(penalty = "-2"))) {
            rejected { Payroll.validate(rate) }
        }
        assertEquals(0L, quote(Ticket(good = "1"), base.copy(good = "0")).cents)
    }

    @Test fun rejectsEmptyZeroNegativeAndMalformedQuantities() {
        for (ticket in listOf(Ticket(), Ticket(good = "0.00", redo = "0", adjustment = "-0"),
            Ticket(good = "-1"), Ticket(redo = "-1"), Ticket(material = "-1"), Ticket(scrap = "-1"),
            Ticket(good = "2件"), Ticket(adjustment = "--1"))) rejected { quote(ticket) }
    }

    @Test fun roundsEachCategoryAndPreservesReceiptSnapshot() {
        val rate = base.copy(good = "1.005", redo = ".005", material = ".005", penalty = ".005")
        val receipt = quote(Ticket(id = "报工一", good = "1", redo = "1", material = "1", scrap = "1", adjustment = "-.005"), rate)
        assertEquals(101L, receipt.cents)
        assertEquals("报工一", receipt.id)
        assertEquals(123L, receipt.time)
        assertEquals("管材", receipt.product)
        assertEquals("切割", receipt.process)
        for (text in listOf("合格", "1件", "1.005 元/件", "返工", "料废", "工废", "调整", "-0.01", "合计：1.01", "\n")) {
            assertTrue(text, receipt.detail.contains(text))
        }
    }

    @Test fun supportsSignedAdjustmentsAndNetDeductions() {
        assertEquals(101L, quote(Ticket(adjustment = "+1.005")).cents)
        assertEquals(-101L, quote(Ticket(adjustment = "-1.005")).cents)
        assertEquals(-300L, quote(Ticket(scrap = "2"), base.copy(penalty = "1.5")).cents)
    }

    @Test fun tierLimitsAreCumulativeAndLastPriceContinues() {
        val rate = base.copy(tiers = "2：3，5:2", redo = "1")
        assertEquals(600L, quote(Ticket(good = "2"), rate).cents)
        assertEquals(1200L, quote(Ticket(good = "5"), rate).cents)
        assertEquals(1400L, quote(Ticket(good = "5.5", redo = "1"), rate).cents)
        assertEquals(1L, quote(Ticket(good = "2"), base.copy(tiers = "1:.005,2:.005")).cents)
        assertEquals(200L, quote(Ticket(good = "2"), base.copy(tiers = " ")).cents)
    }

    @Test fun rejectsInvalidTiers() {
        for (tiers in listOf("0:1", "2:1,2.0:3", "2:1,1:2", "1:-1", "1:", ":1", "1:2:", "1:2,", "1")) {
            rejected { Payroll.validate(base.copy(tiers = tiers)) }
        }
    }

    @Test fun convertsWithoutRoundingIntermediateQuantities() {
        val rate = base.copy(unit = Measure.TON, auxiliary = Measure.KILOGRAM, ratio = "3", good = "0.015")
        val ticket = Ticket(good = "1", useAuxiliary = true)
        assertEquals(1L, quote(ticket, rate).cents)
        val receipt = quote(ticket.copy(good = "4", redo = "1"), rate.copy(tiers = "1:1,2:0.015", redo = "0.015"))
        assertEquals(102L, receipt.cents)
        assertTrue(receipt.detail.contains("1吨 = 3千克"))
        assertTrue(receipt.detail.contains("累计至 2吨：1千克"))
        assertEquals(2L, quote(Ticket(good = "1"), rate).cents)
    }

    @Test fun invalidUnitConversionsFail() {
        rejected { quote(Ticket(good = "1", useAuxiliary = true)) }
        rejected { Payroll.validate(base.copy(auxiliary = base.unit, ratio = "2")) }
        for (ratio in listOf("", "0", "-2", "三")) {
            rejected { Payroll.validate(base.copy(auxiliary = Measure.METER, ratio = ratio)) }
        }
    }

    @Test fun teamShareRoundsToCentsAndReportsSignedRemainder() {
        val rate = base.copy(team = true)
        val ticket = Ticket(good = "1", people = "3")
        val receipt = quote(ticket, rate)
        assertEquals(33L, receipt.cents)
        assertTrue(receipt.detail.contains("尾差（合计减人均乘人数）：0.01"))
        val half = quote(Ticket(adjustment = ".01", people = "2"), rate)
        assertEquals(1L, half.cents)
        assertTrue(half.detail.contains("-0.01"))
        for (people in listOf("", "0", "-1", "1.5", "2147483648")) rejected { quote(ticket.copy(people = people), rate) }
    }

    @Test fun centsMustFitLongExactly() {
        assertEquals(Long.MAX_VALUE, quote(Ticket(adjustment = "92233720368547758.07")).cents)
        assertEquals(Long.MIN_VALUE, quote(Ticket(adjustment = "-92233720368547758.08")).cents)
        rejected { quote(Ticket(adjustment = "92233720368547758.08")) }
        rejected { quote(Ticket(adjustment = "-92233720368547758.09")) }
    }
}
