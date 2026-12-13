package com.chemical.piecework.ui

import com.chemical.piecework.data.PriceConfigEntity
import org.junit.Assert.*
import org.junit.Test

class PayrollInputTest {
    private val price = PriceConfigEntity(product = "树脂", process = "包装", unit = "TON",
        qualifiedPrice = "200", reworkPrice = "", materialScrapPrice = "", laborScrapPrice = "")
    private val draft = ReportDraft("3", "", "", "", "", "3", "TON", "request")

    @Test fun splitTeamAndRecordTerms() {
        val report = draft.prepare(price.copy(teamEnabled = true), 123L)
        assertEquals("200.00", report.payable)
        assertTrue(report.snapshot.contains("3 人"))
        assertEquals("request", report.requestId)
    }

    @Test fun exactPricesSurviveSaving() {
        val saved = price.copy(qualifiedPrice = "1.00499999999999999999").validated()
        assertEquals("1.00", draft.copy(qualified = "1").prepare(saved, 0).payable)
    }

    @Test fun invalidQuantitiesAreRejected() {
        for (bad in listOf("", "0", "12..5", "-1", "1e20")) {
            assertThrows(IllegalArgumentException::class.java) { draft.copy(qualified = bad).prepare(price, 0) }
        }
    }

    @Test fun rejectInvalidTiers() {
        for (bad in listOf("", "0:1", "1:1,1:2", "2:1,1:2", "1:1,bad", "1:-1")) {
            assertThrows(IllegalArgumentException::class.java) { price.copy(tieredEnabled = true, tiers = bad).validated() }
        }
    }

    @Test fun auxiliaryAndTieredPay() {
        val c = price.copy(auxiliaryUnit = "KILOGRAM", auxiliaryPerMain = "1000",
            tieredEnabled = true, tiers = "1：100，2：150").validated()
        assertEquals("175.00", draft.copy(qualified = "1500", unit = "KILOGRAM").prepare(c, 0).payable)
    }

    @Test fun invalidUnitOrTeam() {
        assertThrows(IllegalArgumentException::class.java) { price.copy(auxiliaryUnit = "TON", auxiliaryPerMain = "1").validated() }
        assertThrows(IllegalArgumentException::class.java) { draft.copy(unit = "METER").prepare(price, 0) }
        assertThrows(IllegalArgumentException::class.java) { draft.copy(teamSize = "0").prepare(price.copy(teamEnabled = true), 0) }
    }
}
