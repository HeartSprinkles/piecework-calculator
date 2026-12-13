package com.chemical.piecework.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

private fun bd(value: Double): BigDecimal = PieceworkCalculator.bd(value)

/**
 * PieceworkCalculator 单元测试：覆盖 7 类核心场景。
 * 纯 JVM 测试，不涉及 Android 框架。
 */
class PieceworkCalculatorTest {

    private fun baseConfig(
        qualified: Double = 50.0,
        rework: Double = 25.0,
        materialScrap: Double = 40.0,
        laborScrap: Double = 20.0,
        tiered: Boolean = false,
        tiers: List<PieceworkCalculator.Tier> = emptyList(),
        team: Boolean = false,
        auxiliary: PieceworkCalculator.UnitConversion? = null,
        mainUnit: PieceworkCalculator.Unit = PieceworkCalculator.Unit.KILOGRAM,
    ) = PieceworkCalculator.PriceConfig(
        product = "产品A",
        process = "反应釜投料",
        unit = mainUnit,
        qualifiedPrice = bd(qualified),
        reworkPrice = bd(rework),
        materialScrapPrice = bd(materialScrap),
        laborScrapPrice = bd(laborScrap),
        tieredEnabled = tiered,
        tiers = tiers,
        teamEnabled = team,
        auxiliary = auxiliary,
    )

    private fun assertMoney(expected: String, actual: BigDecimal) =
        assertEquals(BigDecimal(expected), actual)

    /** 1. 纯计件：只有合格数。 */
    @Test
    fun `pure piecework qualified only`() {
        val result = PieceworkCalculator.calculate(
            baseConfig(),
            PieceworkCalculator.ReportQuantity(qualified = bd(100.0)),
        )
        assertMoney("5000.00", result.qualifiedPay)
        assertMoney("5000.00", result.payable)
    }

    /** 2. 工废罚款：工废不计酬，且扣款。 */
    @Test
    fun `labor scrap fine deducted and not paid`() {
        val result = PieceworkCalculator.calculate(
            baseConfig(),
            PieceworkCalculator.ReportQuantity(
                qualified = bd(10.0),
                laborScrap = bd(2.0),
            ),
        )
        assertMoney("500.00", result.qualifiedPay)
        assertMoney("40.00", result.laborScrapFine)
        // 500 - 40 = 460，工废本身不产生任何计酬
        assertMoney("460.00", result.teamTotal)
        assertMoney("460.00", result.payable)
    }

    /** 3. 料废计酬：视同合格品计酬，用料废工价。 */
    @Test
    fun `material scrap paid with material scrap price`() {
        val result = PieceworkCalculator.calculate(
            baseConfig(),
            PieceworkCalculator.ReportQuantity(materialScrap = bd(5.0)),
        )
        assertMoney("200.00", result.materialScrapPay)
        assertMoney("200.00", result.payable)
    }

    /** 4. 返工折减：返工单价即折减工价，直接按返工单价计酬。 */
    @Test
    fun `rework uses reduced price`() {
        val result = PieceworkCalculator.calculate(
            baseConfig(rework = 25.0), // 标准 50 的 50%
            PieceworkCalculator.ReportQuantity(rework = bd(10.0)),
        )
        assertMoney("250.00", result.reworkPay)
        assertMoney("250.00", result.payable)
    }

    /** 5. 阶梯价边界：分档累进 + 超出最高档延续最高档单价。 */
    @Test
    fun `tiered pricing boundaries`() {
        val tiers = listOf(
            PieceworkCalculator.Tier(upTo = bd(100.0), pricePerUnit = bd(50.0)),
            PieceworkCalculator.Tier(upTo = bd(200.0), pricePerUnit = bd(40.0)),
        )
        val config = baseConfig(tiered = true, tiers = tiers)

        // 恰好落在第一档上限：100 × 50 = 5000
        val atBoundary = PieceworkCalculator.calculate(
            config, PieceworkCalculator.ReportQuantity(qualified = bd(100.0)))
        assertMoney("5000.00", atBoundary.payable)

        // 跨入第二档：100×50 + 50×40 = 7000
        val inSecond = PieceworkCalculator.calculate(
            config, PieceworkCalculator.ReportQuantity(qualified = bd(150.0)))
        assertMoney("7000.00", inSecond.payable)

        // 超出最高档：100×50 + 100×40 + 50×40 = 11000
        val beyond = PieceworkCalculator.calculate(
            config, PieceworkCalculator.ReportQuantity(qualified = bd(250.0)))
        assertMoney("11000.00", beyond.payable)
    }

    /** 6. 班组均分：班组总额按人数均分。 */
    @Test
    fun `team payout split evenly`() {
        val result = PieceworkCalculator.calculate(
            baseConfig(team = true),
            PieceworkCalculator.ReportQuantity(qualified = bd(20.0)), // 20 × 50 = 1000
            teamSize = 4,
        )
        assertMoney("1000.00", result.teamTotal)
        assertMoney("250.00", result.payable)
    }

    /** 7. 调整工资叠加：正负调整都参与合计。 */
    @Test
    fun `adjustment stacked into payable`() {
        val positive = PieceworkCalculator.calculate(
            baseConfig(),
            PieceworkCalculator.ReportQuantity(qualified = bd(10.0), adjustment = bd(100.0)),
        )
        assertMoney("600.00", positive.payable) // 500 + 100

        val negative = PieceworkCalculator.calculate(
            baseConfig(),
            PieceworkCalculator.ReportQuantity(
                qualified = bd(10.0), laborScrap = bd(1.0), adjustment = bd(-30.0)),
        )
        assertMoney("450.00", negative.payable) // 500 - 20 - 30
    }

    /** 附加：完整公式一次性叠加验证。 */
    @Test
    fun `full formula combined`() {
        val result = PieceworkCalculator.calculate(
            baseConfig(),
            PieceworkCalculator.ReportQuantity(
                qualified = bd(10.0),   // 500
                rework = bd(4.0),       // 100
                materialScrap = bd(2.0),// 80
                laborScrap = bd(3.0),   // -60
                adjustment = bd(15.0),  // +15
            ),
        )
        assertMoney("635.00", result.payable) // 500+100+80-60+15
    }

    /** 附加：辅单位换算后计酬。 */
    @Test
    fun `auxiliary unit converted to main`() {
        val config = baseConfig(
            mainUnit = PieceworkCalculator.Unit.TON,
            auxiliary = PieceworkCalculator.UnitConversion(
                auxiliaryUnit = PieceworkCalculator.Unit.KILOGRAM,
                auxiliaryPerMain = bd(1000.0), // 1 吨 = 1000 千克
            ),
        )

        val result = PieceworkCalculator.calculate(
            config,
            PieceworkCalculator.ReportQuantity(
                qualified = bd(2000.0), unit = PieceworkCalculator.Unit.KILOGRAM),
        )
        // 2000 千克 = 2 吨 × 50 = 100
        assertMoney("100.00", result.payable)
    }
}
