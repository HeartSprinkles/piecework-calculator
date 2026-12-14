package com.chemical.piecework

import java.math.BigDecimal

data class Line(val code: String, val points: String)
data class Shift(val id: String, val incoming: List<Line>, val outgoing: List<Line>, val manual: String = "")
data class Score(val left: String, val right: String, val whole: Int, val ranges: String, val total: String)

private val full = BigDecimal("50.5")
private val identifier = Regex("([0-9]+)\\s*[-－—]\\s*([0-9]+)")
private val decimal = Regex("[0-9]+(?:\\.[0-9]+)?")
private fun BigDecimal.display() = stripTrailingZeros().toPlainString()

private fun List<Line>.readSide(label: String): Map<Int, BigDecimal> = buildMap {
    this@readSide.forEachIndexed { index, line ->
        if (line.code.isBlank() && line.points.isBlank()) return@forEachIndexed
        val row = "$label 第 ${index + 1} 行"
        val code = identifier.matchEntire(line.code.trim())?.groupValues
        val kettle = code?.get(1)?.toIntOrNull()
        val batch = code?.get(2)?.toIntOrNull()
        require(kettle != null && kettle > 0 && batch != null && batch > 0) { "$row 请按 1-513 填写釜号和批号" }
        require(batch !in this) { "$label 第 $batch 批重复填写" }
        val text = line.points.trim().replace('．', '.')
        require(text.length <= 24 && decimal.matches(text)) { "$row 请填写本班分数" }
        val points = BigDecimal(text)
        require(points <= full) { "$row 分数不能超过 $full" }
        put(batch, points)
    }
}

fun Shift.calculate(): Score {
    val start = incoming.readSide("接班")
    val end = outgoing.readSide("交班")
    val left = start.values.fold(BigDecimal.ZERO, BigDecimal::add)
    val right = end.values.fold(BigDecimal.ZERO, BigDecimal::add)
    val ranges = mutableListOf<String>()
    val count = if (manual.isNotBlank()) {
        requireNotNull(manual.trim().toIntOrNull()?.takeIf { it >= 0 }) { "整批数请填写非负整数" }
    } else {
        val last = requireNotNull(start.keys.maxOrNull()) { "请填写接班批号，或手动填写整批数" }
        require(end.isNotEmpty()) { "请填写交班批号，或手动填写整批数" }
        require(end.keys.none { it <= last }) { "交班批号与接班区间重叠或跨月，请核对两栏分数并手填整批数" }
        // Each missing number between the two feed boundaries represents one whole batch.
        var previous = last
        var inferred = 0
        for (next in end.keys.sorted()) {
            val gap = next - previous - 1
            if (gap > 0) {
                inferred += gap
                ranges += if (gap == 1) "${previous + 1}" else "${previous + 1}–${next - 1}"
            }
            previous = next
        }
        inferred
    }
    require(start.isNotEmpty() || end.isNotEmpty() || count > 0) { "请先填写本班记录" }
    return Score(left.display(), right.display(), count, ranges.joinToString("、"),
        (left + right + full * count.toBigDecimal()).display())
}
