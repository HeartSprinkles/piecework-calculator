package com.chemical.piecework

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val displayTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

internal fun List<Receipt>.monthly(month: YearMonth, zone: ZoneId): List<Receipt> {
    fun YearMonth.start() = atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val range = month.start() until month.plusMonths(1).start()
    return filter { !it.voided && it.time in range }
}

internal fun List<Receipt>.totalYuan() = fold(BigDecimal.ZERO.setScale(2)) { total, row ->
    total + BigDecimal.valueOf(row.cents, 2)
}.toPlainString()

@Composable
fun Journal(rows: List<Receipt>, payroll: Boolean, busy: Boolean, correct: (Receipt) -> Unit) {
    val zone = ZoneId.systemDefault()
    var selected by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(selected)
    val query = rememberTextFieldState()
    val terms = query.payrollValue
    val visible = remember(rows, month, terms, zone, payroll) {
        if (payroll) rows.monthly(month, zone) else {
            val words = terms.split(Regex("\\s+"))
            rows.filter { row ->
                val date = Instant.ofEpochMilli(row.time).atZone(zone).toLocalDate()
                val key = "${row.product} ${row.process} $date ${if (row.voided) "已作废" else "有效"}"
                words.all { key.contains(it, true) }
            }
        }
    }
    val total = remember(visible) { if (payroll) visible.totalYuan() else "" }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            if (payroll) PayrollGroup("${month.year} 年 ${month.monthValue} 月 · 个人应发") {
                Text("¥ $total", style = MiuixTheme.textStyles.title2)
                Text("有效报工 ${visible.size} 笔 · 班组按个人份额计入")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton("上月", onClick = { selected = month.minusMonths(1).toString() })
                    TextButton("本月", onClick = { selected = YearMonth.now().toString() })
                    TextButton("下月", onClick = { selected = month.plusMonths(1).toString() })
                }
            } else PayrollGroup("全部记录 · 匹配 ${visible.size} 笔") {
                PayrollInput(query, "产品、工序、日期或已作废", false, KeyboardType.Text)
                Text("用空格组合条件，日期格式为 YYYY-MM-DD")
            }
        }
        if (visible.isEmpty()) item {
            Text(if (payroll) "本月还没有有效报工" else "没有符合条件的记录", Modifier.padding(24.dp))
        }
        items(visible, key = { it.id }) { row ->
            var expanded by rememberSaveable { mutableStateOf(false) }
            var confirm by remember(row.voided) { mutableStateOf(false) }
            val date = Instant.ofEpochMilli(row.time).atZone(zone).format(displayTime)
            val action = if (row.voided) "恢复" else "作废"
            PayrollGroup(date) {
                Text("${row.product} · ${row.process}")
                Text("${if (row.voided) "已作废 · 原金额" else "应发"} ¥ ${row.cents.yuan()}", style = MiuixTheme.textStyles.title3)
                if (expanded) Text(row.detail)
                Row {
                    TextButton(if (expanded) "收起" else "计价明细", onClick = { expanded = !expanded })
                    if (!payroll) TextButton(action, enabled = !busy, onClick = { confirm = true })
                }
            }
            if (confirm) PayrollConfirm("${action}这笔报工？", "$date · ${row.product} · ${row.process}\n¥ ${row.cents.yuan()}\n${if (row.voided) "恢复后重新计入月薪" else "作废后不计入月薪，可恢复"}", action,
                { confirm = false }, { confirm = false; correct(row) })
        }
    }
}
