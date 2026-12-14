package com.chemical.piecework

import java.math.BigDecimal

data class Line(val code: String, val points: String)
data class Shift(val id: String, val incoming: List<Line>, val outgoing: List<Line>, val manual: String = "", val quick: QuickInput? = null)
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
    quick?.let { return it.score(manual) }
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

data class QuickInput(val first: String, val last: String, val left: String, val right: String) {
    private fun scores(raw: String, side: String): List<BigDecimal> {
        val text = raw.trim().replace('．', '.')
        if (text.isEmpty()) return emptyList()
        return text.split(Regex("\\s*[,，、+＋;；]\\s*|\\s+")).mapIndexed { index, token ->
            require(token.length <= 24 && decimal.matches(token) && token.toBigDecimal() <= full) {
                "$side 第 ${index + 1} 笔请填 0 到 50.5 分"
            }
            token.toBigDecimal()
        }
    }

    internal fun score(manual: String): Score {
        val a = scores(left, "接班")
        val b = scores(right, "交班")
        val n = if (manual.isNotBlank()) {
            requireNotNull(manual.toIntOrNull()?.takeIf { it >= 0 }) { "整批数请填非负整数" }
        } else {
            val start = requireNotNull(first.toIntOrNull()?.takeIf { it > 0 }) { "请填接班最大批号" }
            val end = requireNotNull(last.toIntOrNull()?.takeIf { it > 0 }) { "请填交班最大批号" }
            require(a.isNotEmpty() && b.isNotEmpty()) { "两栏都要填写分数，0 分也要填" }
            require(end > start && end - start >= b.size) { "请核对批号和笔数，跨月或重叠请手填整批数" }
            end - start - b.size
        }
        require(n > 0 || a.isNotEmpty() || b.isNotEmpty()) { "请填写本班分数" }
        val x = a.fold(BigDecimal.ZERO, BigDecimal::add)
        val y = b.fold(BigDecimal.ZERO, BigDecimal::add)
        return Score(x.display(), y.display(), n, "", (x + y + full * n.toBigDecimal()).display())
    }

    fun explanation(score: Score, manual: String): String = buildString {
        val a = scores(left, "接班")
        val b = scores(right, "交班")
        appendLine("接班 ${a.size} 笔 · ${score.left} 分")
        appendLine("交班 ${b.size} 笔 · ${score.right} 分")
        if (manual.isBlank()) append("整批 $last − $first − ${b.size} = ${score.whole} 批")
        else append("手动 ${score.whole} 批")
    }
}
