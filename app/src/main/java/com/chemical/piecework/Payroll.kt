package com.chemical.piecework

import java.math.BigDecimal
import java.math.BigDecimal.ONE
import java.math.BigDecimal.ZERO
import java.math.RoundingMode.HALF_UP

object Payroll {
    private val decimal = Regex("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)")

    private fun number(raw: String, field: String, required: Boolean = false, signed: Boolean = false): BigDecimal {
        val text = raw.trim().replace('．', '.')
        if (text.isEmpty()) {
            require(!required) { "请填写$field" }
            return ZERO
        }
        require(decimal.matches(text)) { "${field}请输入有效数字" }
        val value = text.toBigDecimal()
        require(signed || value >= ZERO) { "${field}不能为负数" }
        return value
    }

    private fun BigDecimal.plain() = stripTrailingZeros().toPlainString()
    private fun BigDecimal.money(divisor: BigDecimal = ONE) = divide(divisor, 2, HALF_UP)

    private data class Tier(val limit: BigDecimal, val price: BigDecimal)
    private data class Config(val rate: Rate, val tiers: List<Tier>)

    private fun config(rate: Rate): Config {
        require(rate.product.isNotBlank()) { "请填写产品名称" }
        require(rate.process.isNotBlank()) { "请填写工序" }
        val ratio = rate.auxiliary?.let {
            require(it != rate.unit) { "主单位和辅助单位不能相同" }
            number(rate.ratio, "换算比例", required = true).also { value ->
                require(value > ZERO) { "换算比例必须大于零" }
            }.plain()
        }.orEmpty()
        var previous = ZERO
        val tiers = if (rate.tiers.isBlank()) emptyList() else rate.tiers.split(',', '，').mapIndexed { i, entry ->
            val parts = entry.split(':', '：')
            val label = "第${i + 1}档"
            require(parts.size == 2) { "${label}请按“累计上限:单价”填写" }
            val limit = number(parts[0], "${label}累计上限", required = true)
            require(limit > previous) { "${label}累计上限必须为正且严格递增" }
            previous = limit
            Tier(limit, number(parts[1], "${label}单价", required = true))
        }
        return Config(rate.copy(
            product = rate.product.trim(), process = rate.process.trim(), ratio = ratio,
            good = number(rate.good, "合格单价", required = true).plain(),
            redo = number(rate.redo, "返工单价").plain(),
            material = number(rate.material, "料废单价").plain(),
            penalty = number(rate.penalty, "工废扣款单价").plain(),
            tiers = tiers.joinToString(",") { "${it.limit.plain()}:${it.price.plain()}" },
        ), tiers)
    }

    fun validate(rate: Rate): Rate = config(rate).rate

    fun quote(rate: Rate, ticket: Ticket, time: Long): Receipt {
        val (r, tiers) = config(rate)
        val main = r.unit.label
        val unit = if (ticket.useAuxiliary) requireNotNull(r.auxiliary) { "请先设置辅助单位" }.label else main
        val divisor = if (ticket.useAuxiliary) r.ratio.toBigDecimal() else ONE
        val people = if (r.team) {
            requireNotNull(ticket.people.trim().toIntOrNull()?.takeIf { it > 0 }) { "班组人数必须为正整数" }
        } else 1
        val good = number(ticket.good, "合格数量")
        val redo = number(ticket.redo, "返工数量")
        val material = number(ticket.material, "料废数量")
        val scrap = number(ticket.scrap, "工废数量")
        val adjustment = number(ticket.adjustment, "调整金额", signed = true).money()
        require(listOf(good, redo, material, scrap, adjustment).any { it.signum() != 0 }) { "报工数量和调整金额不能全部为零" }

        val detail = StringBuilder()
        detail.appendLine("产品：${r.product}　工序：${r.process}　配置版本：${r.revision}")
        detail.appendLine("报工单位：$unit　计价单位：$main")
        r.auxiliary?.let { detail.appendLine("换算：1$main = ${r.ratio}${it.label}") }

        fun item(label: String, quantity: BigDecimal, price: String, deduct: Boolean = false): BigDecimal {
            val amount = (quantity * price.toBigDecimal()).money(divisor)
            val value = if (deduct) -amount else amount
            detail.appendLine("$label：${quantity.plain()}$unit，单价 $price 元/$main，金额 $value 元")
            return value
        }

        val earned = if (tiers.isEmpty()) {
            item("合格", good, r.good)
        } else {
            detail.appendLine("合格：${good.plain()}$unit，基础单价 ${r.good} 元/$main（按分档计价）")
            // 上限换到报工单位，保留共同分母，合格项汇总后仅舍入一次。
            var remaining = good
            var lower = ZERO
            var numerator = ZERO
            fun segment(label: String, quantity: BigDecimal, price: BigDecimal) {
                val part = quantity * price
                numerator += part
                val exact = if (divisor.compareTo(ONE) == 0) part.plain() else "${part.plain()} ÷ ${divisor.plain()}"
                detail.appendLine("$label：${quantity.plain()}$unit，单价 ${price.plain()} 元/$main，金额 $exact 元")
            }
            for ((limit, price) in tiers) {
                val used = remaining.min((limit - lower) * divisor)
                segment("累计至 ${limit.plain()}$main", used, price)
                remaining -= used
                lower = limit
            }
            segment("超出末档按末档价延续", remaining, tiers.last().price)
            numerator.money(divisor).also { detail.appendLine("合格小计：$it 元") }
        }
        val total = earned + item("返工", redo, r.redo) + item("料废", material, r.material) +
            item("工废扣款", scrap, r.penalty, deduct = true) + adjustment
        detail.appendLine("调整：$adjustment 元")
        detail.appendLine("合计：$total 元")
        val share = total.money(people.toBigDecimal())
        if (r.team) {
            val remainder = total - share * people.toBigDecimal()
            detail.appendLine("班组 $people 人，人均 $share 元，尾差（合计减人均乘人数）：$remainder 元")
        }
        val cents = try {
            share.movePointRight(2).longValueExact()
        } catch (_: ArithmeticException) {
            throw IllegalArgumentException("结算金额超出可记录范围")
        }
        return Receipt(ticket.id, r.product, r.process, time, cents, detail.toString().trimEnd())
    }
}
