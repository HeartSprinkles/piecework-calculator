package com.chemical.piecework.ui

import com.chemical.piecework.core.PieceworkCalculator as Pay
import com.chemical.piecework.data.PriceConfigEntity
import com.chemical.piecework.data.WorkReportEntity
import java.math.BigDecimal

internal data class ReportDraft(
    val qualified: String, val rework: String, val laborScrap: String, val materialScrap: String,
    val adjustment: String, val teamSize: String, val unit: String, val requestId: String,
)

private val decimalPattern = Regex("[+-]?(?:[0-9]+(?:[.][0-9]*)?|[.][0-9]+)")

private fun String.decimal(label: String, optional: Boolean = false): BigDecimal {
    val value = trim()
    if (optional && value.isEmpty()) return BigDecimal.ZERO
    require(value.length <= 64 && decimalPattern.matches(value)) { "${label}请填写有效数字（最多 64 位字符）" }
    return BigDecimal(value)
}

private fun String.asUnit() = requireNotNull(Pay.Unit.entries.find { it.name == this }) { "未知计量单位，请检查配置" }

private fun String.parseTiers(): List<Pay.Tier> {
    require(length <= 4096 && isNotBlank()) { "请填写阶梯价，最多 4096 字符" }
    return replace('，', ',').replace('：', ':').split(',').mapIndexed { index, part ->
        val pair = part.split(':')
        val label = "第 ${index + 1} 档"
        require(pair.size == 2) { "${label}格式应为 上限:单价" }
        Pay.Tier(pair[0].decimal("${label}上限"), pair[1].decimal("${label}单价"))
    }
}

private fun PriceConfigEntity.rules() = Pay.PriceConfig(
    product.trim(), process.trim(), unit.asUnit(), qualifiedPrice.decimal("合格单价"),
    reworkPrice.decimal("返工单价", true), materialScrapPrice.decimal("料废单价", true),
    laborScrapPrice.decimal("工废扣款单价", true), tieredEnabled,
    if (tieredEnabled) tiers.parseTiers() else emptyList(), teamEnabled,
    auxiliaryUnit?.let { Pay.UnitConversion(it.asUnit(), auxiliaryPerMain.orEmpty().decimal("换算率")) },
)

internal fun PriceConfigEntity.validated(): PriceConfigEntity {
    require(product.isNotBlank() && process.isNotBlank()) { "请填写产品和工序" }
    val c = rules()
    return copy(product = c.product, process = c.process, qualifiedPrice = c.qualifiedPrice.toPlainString(),
        reworkPrice = c.reworkPrice.toPlainString(), materialScrapPrice = c.materialScrapPrice.toPlainString(),
        laborScrapPrice = c.laborScrapPrice.toPlainString(), auxiliaryPerMain = c.auxiliary?.auxiliaryPerMain?.toPlainString(),
        tiers = c.tiers.joinToString(",") { "${it.upTo.toPlainString()}:${it.pricePerUnit.toPlainString()}" })
}

internal fun ReportDraft.prepare(price: PriceConfigEntity, timestamp: Long): WorkReportEntity {
    val config = price.rules()
    val people = if (config.teamEnabled) requireNotNull(teamSize.trim().toIntOrNull()) { "请填写班组人数（正整数）" } else 1
    val q = Pay.ReportQuantity(qualified.decimal("合格数", true), rework.decimal("返工数", true),
        laborScrap.decimal("工废数", true), materialScrap.decimal("料废数", true), adjustment.decimal("调整工资", true), unit.asUnit())
    val r = Pay.calculate(config, q, people)
    require(listOf(q.qualified, q.rework, q.laborScrap, q.materialScrap, r.adjustment).any { it.signum() != 0 }) {
        "请填写报工数量或调整金额"
    }
    val snapshot = buildString {
        appendLine("配置 #${price.id} · 每${config.unit.label}单价（元）")
        appendLine("合格 ${config.qualifiedPrice} · 返工 ${config.reworkPrice} · 料废 ${config.materialScrapPrice} · 工废扣款 ${config.laborScrapPrice}")
        if (config.tieredEnabled) appendLine("合格阶梯（累计上限:单价）${price.tiers}")
        config.auxiliary?.let { appendLine("1 ${config.unit.label} = ${it.auxiliaryPerMain} ${it.auxiliaryUnit.label}") }
        appendLine("合格 ${r.qualifiedPay} + 返工 ${r.reworkPay} + 料废 ${r.materialScrapPay} − 工废 ${r.laborScrapFine}，调整 ${r.adjustment}")
        append("合计 ${r.teamTotal} 元")
        if (config.teamEnabled) {
            val difference = r.teamTotal - r.payable.multiply(people.toBigDecimal())
            append(" ÷ $people 人，每人 ${r.payable} 元，未分配尾差 $difference 元")
        }
    }
    return WorkReportEntity(product = price.product, process = price.process, qualified = q.qualified.toPlainString(),
        rework = q.rework.toPlainString(), laborScrap = q.laborScrap.toPlainString(), materialScrap = q.materialScrap.toPlainString(),
        adjustment = q.adjustment.toPlainString(), unit = unit, timestamp = timestamp,
        payable = r.payable.toPlainString(), snapshot = snapshot, requestId = requestId)
}
