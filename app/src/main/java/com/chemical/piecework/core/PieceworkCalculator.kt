package com.chemical.piecework.core

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 化工计件工资纯计算内核。
 *
 * 设计约束：本文件为纯 Kotlin，不依赖任何 Android 框架，可直接 JVM 单元测试。
 *
 * 计酬规则（严格实现需求）：
 * - 合格品：合格数 × 合格单价。
 * - 返工件：返工数 × 返工单价；返工单价即折减工价（如标准工价的 50%），
 *   在配置中直接给出，禁止与"返修工时另计"叠加使用。
 * - 料废（材料责任报废）：视同合格品计酬，但使用料废工价 = 料废数 × 料废工价。
 * - 工废（工人责任报废）：不计酬，且产生罚款 = 工废数 × 工废工价，从应发中扣除。
 * - 调整工资：正负均可，直接叠加。
 *
 * 应发计件工资 = 合格数×合格单价 + 返工数×返工单价 + 料废数×料废工价
 *                − 工废数×工废工价 + 调整工资
 *
 * 可选能力（开关控制）：
 * - 阶梯价：仅作用于合格品部分，累进分档计价。
 * - 班组计件：班组总额按人数均分，得到每人应发。
 * - 辅计量：报工数量若为辅单位，先按换算率折算为主计价单位再计酬。
 */
object PieceworkCalculator {

    private val ZERO: BigDecimal = BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP)
    private const val MONEY_SCALE = 2

    /** 计价单位。 */
    enum class Unit(val label: String) {
        PIECE("件"),
        KILOGRAM("千克"),
        TON("吨"),
        SQUARE_METER("平方米"),
        METER("米"),
        WORK_HOUR("工时"),
    }

    /** 阶梯价分档：本档累计上限（含）与单价。 */
    data class Tier(
        val upTo: BigDecimal,
        val pricePerUnit: BigDecimal,
    ) {
        init {
            require(upTo > ZERO) { "阶梯上限必须大于零" }
            require(pricePerUnit >= ZERO) { "阶梯单价不能为负数" }
        }
    }

    /** 主—辅单位换算：1 主单位 = auxiliaryPerMain 辅单位。 */
    data class UnitConversion(
        val auxiliaryUnit: Unit,
        val auxiliaryPerMain: BigDecimal,
    ) {
        init {
            require(auxiliaryPerMain > ZERO) { "辅单位换算率必须大于 0" }
        }

        /** 辅单位数量折算为主单位数量。 */
        fun toMain(auxiliaryQuantity: BigDecimal): BigDecimal =
            auxiliaryQuantity.divide(auxiliaryPerMain, QUANTITY_SCALE, RoundingMode.HALF_UP)
    }

    /** 单价配置（对应单价配置页字段）。 */
    data class PriceConfig(
        val product: String,
        val process: String,
        val unit: Unit,
        val qualifiedPrice: BigDecimal,
        val reworkPrice: BigDecimal,
        val materialScrapPrice: BigDecimal,
        val laborScrapPrice: BigDecimal,
        val tieredEnabled: Boolean = false,
        val tiers: List<Tier> = emptyList(),
        val teamEnabled: Boolean = false,
        val auxiliary: UnitConversion? = null,
    ) {
        init {
            require(auxiliary?.auxiliaryUnit != unit) { "主辅单位不能相同" }
            require(qualifiedPrice >= ZERO) { "合格单价不能为负数" }
            require(reworkPrice >= ZERO) { "返工单价不能为负数" }
            require(materialScrapPrice >= ZERO) { "料废工价不能为负数" }
            require(laborScrapPrice >= ZERO) { "工废工价（罚款单价）不能为负数" }
            if (tieredEnabled) {
                require(tiers.isNotEmpty()) { "启用阶梯价时必须配置至少一个分档" }
                require(tiers.zipWithNext().all { (a, b) -> a.upTo < b.upTo }) { "阶梯分档必须按上限严格递增排列" }
            }
        }
    }

    /** 单笔报工数量。unit 为本次填报的计量单位，缺省与主计价单位一致。 */
    data class ReportQuantity(
        val qualified: BigDecimal = ZERO,
        val rework: BigDecimal = ZERO,
        val laborScrap: BigDecimal = ZERO,
        val materialScrap: BigDecimal = ZERO,
        val adjustment: BigDecimal = ZERO,
        val unit: Unit? = null,
    ) {
        init {
            require(qualified >= ZERO && rework >= ZERO && laborScrap >= ZERO && materialScrap >= ZERO) {
                "各类数量不能为负数"
            }
        }
    }

    /** 计算结果：金额均已四舍五入到分。 */
    data class CalculationResult(
        val qualifiedPay: BigDecimal,
        val reworkPay: BigDecimal,
        val materialScrapPay: BigDecimal,
        val laborScrapFine: BigDecimal,
        val adjustment: BigDecimal,
        /** 班组/个人计酬总额（未均分）。 */
        val teamTotal: BigDecimal,
        /** 最终应发：班组模式为均分后每人应发，否则等同 teamTotal。 */
        val payable: BigDecimal,
        val teamSize: Int,
    )

    private const val QUANTITY_SCALE = 6

    /**
     * 计算应发计件工资。
     * @param config 单价配置
     * @param quantity 报工数量
     * @param teamSize 班组人数；仅当 config.teamEnabled 时生效，必须 >= 1
     */
    fun calculate(
        config: PriceConfig,
        quantity: ReportQuantity,
        teamSize: Int = 1,
    ): CalculationResult {
        require(teamSize >= 1) { "班组人数必须 >= 1" }
        require(quantity.unit == null || quantity.unit == config.unit || quantity.unit == config.auxiliary?.auxiliaryUnit) { "报工单位与配置不符" }

        // 单位归一化：辅单位先折算为主计价单位；调整工资是金额，不参与换算。
        val useAuxiliary = quantity.unit != null &&
            config.auxiliary != null &&
            quantity.unit != config.unit &&
            quantity.unit == config.auxiliary.auxiliaryUnit
        fun main(q: BigDecimal): BigDecimal =
            if (useAuxiliary) config.auxiliary!!.toMain(q) else q

        val qualifiedQty = main(quantity.qualified)
        val reworkQty = main(quantity.rework)
        val laborScrapQty = main(quantity.laborScrap)
        val materialScrapQty = main(quantity.materialScrap)

        val qualifiedPay = money(
            if (config.tieredEnabled) tieredPay(qualifiedQty, config.qualifiedPrice, config.tiers)
            else qualifiedQty.multiply(config.qualifiedPrice)
        )
        val reworkPay = money(reworkQty.multiply(config.reworkPrice))
        // 料废视同合格品计酬，但使用料废工价；阶梯价不作用于料废。
        val materialScrapPay = money(materialScrapQty.multiply(config.materialScrapPrice))
        // 工废不计酬，仅产生罚款。
        val laborScrapFine = money(laborScrapQty.multiply(config.laborScrapPrice))
        val adjustment = money(quantity.adjustment)

        val teamTotal = money(
            qualifiedPay + reworkPay + materialScrapPay - laborScrapFine + adjustment
        )
        val payable = if (config.teamEnabled) {
            money(teamTotal.divide(BigDecimal.valueOf(teamSize.toLong()), MONEY_SCALE, RoundingMode.HALF_UP))
        } else {
            teamTotal
        }

        return CalculationResult(
            qualifiedPay = qualifiedPay,
            reworkPay = reworkPay,
            materialScrapPay = materialScrapPay,
            laborScrapFine = laborScrapFine,
            adjustment = adjustment,
            teamTotal = teamTotal,
            payable = payable,
            teamSize = if (config.teamEnabled) teamSize else 1,
        )
    }

    /** 累进阶梯计价：每一档只对该档区间内的数量计价。 */
    private fun tieredPay(
        quantity: BigDecimal,
        fallbackPrice: BigDecimal,
        tiers: List<Tier>,
    ): BigDecimal {
        if (tiers.isEmpty()) return quantity.multiply(fallbackPrice)
        var sum = ZERO
        var previousUpTo = ZERO
        for (tier in tiers) {
            if (quantity <= previousUpTo) break
            val upper = minOf(quantity, tier.upTo)
            val band = upper.subtract(previousUpTo)
            if (band > ZERO) sum = sum.add(band.multiply(tier.pricePerUnit))
            previousUpTo = tier.upTo
        }
        // 超出最高档上限的部分按最高档单价延续计酬。
        if (quantity > previousUpTo) {
            sum = sum.add(quantity.subtract(previousUpTo).multiply(tiers.last().pricePerUnit))
        }
        return sum
    }

    /** 金额保留两位小数，四舍五入。 */
    private fun money(value: BigDecimal): BigDecimal =
        value.setScale(MONEY_SCALE, RoundingMode.HALF_UP)

    /** 便捷构造：由 Double 生成 BigDecimal（经 String，避免二进制误差）。 */
    fun bd(value: Double): BigDecimal = BigDecimal.valueOf(value)
}
