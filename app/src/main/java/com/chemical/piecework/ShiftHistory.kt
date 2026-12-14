package com.chemical.piecework

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val shiftTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

internal fun List<SavedShift>.inMonth(month: YearMonth, zone: ZoneId): List<SavedShift> {
    fun YearMonth.start() = atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val interval = month.start() until month.plusMonths(1).start()
    return filter { it.time in interval }
}

internal fun List<SavedShift>.totalPoints() = fold(BigDecimal.ZERO) { sum, row ->
    if (row.voided) sum else sum + row.total.toBigDecimal()
}.stripTrailingZeros().toPlainString()

@Composable
fun ShiftHistory(rows: List<SavedShift>, busy: Boolean, change: (String, Boolean) -> Unit) {
    val zone = ZoneId.systemDefault()
    var selected by rememberSaveable { mutableStateOf(YearMonth.now(zone).toString()) }
    val month = YearMonth.parse(selected)
    val visible = remember(rows, month, zone) { rows.inMonth(month, zone) }
    val total = remember(visible) { visible.totalPoints() }
    val valid = remember(visible) { visible.count { !it.voided } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            PayrollGroup("${month.year} 年 ${month.monthValue} 月 · 班次统计") {
                Text("$total 分", style = MiuixTheme.textStyles.title2)
                Text("有效 $valid 班 · 已作废 ${visible.size - valid} 班")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton("上月", onClick = { selected = month.minusMonths(1).toString() })
                    TextButton("本月", onClick = { selected = YearMonth.now(zone).toString() })
                    TextButton("下月", onClick = { selected = month.plusMonths(1).toString() })
                }
            }
        }
        if (visible.isEmpty()) item {
            Text(if (busy) "正在读取班次…" else "该月暂无班次记录", Modifier.padding(24.dp))
        }
        items(visible, key = { it.id }) { row ->
            val date = Instant.ofEpochMilli(row.time).atZone(zone).format(shiftTime)
            val action = if (row.voided) "恢复" else "作废"
            var expanded by rememberSaveable { mutableStateOf(false) }
            var confirm by remember(row.voided, busy) { mutableStateOf(false) }
            PayrollGroup(date) {
                val label = if (row.voided) "已作废 · 原得分" else "得分"
                Text("$label ${row.total} 分", style = MiuixTheme.textStyles.title3)
                if (expanded) Text(row.detail)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(if (expanded) "收起" else "班次明细", onClick = { expanded = !expanded })
                    TextButton(action, enabled = !busy, onClick = { confirm = true })
                }
            }
            if (confirm) {
                val effect = if (row.voided) "恢复后重新计入月总分" else "作废后不计入月总分，可恢复"
                PayrollConfirm("${action}该班次？", "$date · ${row.total} 分\n$effect", action,
                    { confirm = false }, { confirm = false; change(row.id, !row.voided) })
            }
        }
    }
}
