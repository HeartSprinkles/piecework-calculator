package com.chemical.piecework

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun PayrollGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    SmallTitle(text = title)
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

internal val TextFieldState.payrollValue get() = text.toString().trim()

@Composable
internal fun PayrollInput(
    field: TextFieldState, label: String, busy: Boolean,
    type: KeyboardType = KeyboardType.Decimal, modifier: Modifier = Modifier,
) {
    TextField(
        state = field, label = label, enabled = !busy, modifier = modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = type), lineLimits = TextFieldLineLimits.SingleLine,
    )
}

@Composable
internal fun PayrollPair(a: TextFieldState, first: String, b: TextFieldState, second: String, busy: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PayrollInput(a, first, busy, modifier = Modifier.weight(1f))
        PayrollInput(b, second, busy, modifier = Modifier.weight(1f))
    }
}

@Composable
internal fun PayrollAction(label: String, enabled: Boolean, primary: Boolean = false, action: () -> Unit) {
    TextButton(
        text = label, onClick = action, enabled = enabled, modifier = Modifier.fillMaxWidth(),
        colors = if (primary) ButtonDefaults.textButtonColorsPrimary() else ButtonDefaults.textButtonColors(),
    )
}

@Composable
internal fun PayrollConfirm(title: String, body: String, action: String, dismiss: () -> Unit, accept: () -> Unit) {
    Dialog(onDismissRequest = dismiss) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MiuixTheme.textStyles.title3)
                Text(body, Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(text = "取消", onClick = dismiss, modifier = Modifier.weight(1f))
                    TextButton(text = action, onClick = accept, modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary())
                }
            }
        }
    }
}

internal fun Rate.payrollSummary() = buildString {
    append(if (team) "班组" else "个人")
    append(if (tiers.isBlank()) " · 合格 $good 元/${unit.label}" else " · 阶梯计价（${unit.label}）")
    auxiliary?.let { append(" · 1${unit.label} = $ratio${it.label}") }
}

@Composable
internal fun PayrollChoices(rates: List<Rate>, query: TextFieldState, busy: Boolean, select: (Rate) -> Unit) {
    PayrollInput(query, "搜索产品或工序", busy, KeyboardType.Text)
    val term = query.payrollValue
    val matches = remember(rates, term) { rates.filter { "${it.product} ${it.process}".contains(term, true) } }
    var count by remember(term) { mutableIntStateOf(12) }
    if (matches.isEmpty()) Text("没有匹配的配置，试试其他关键词")
    matches.take(count).forEach { rate ->
        Column(Modifier.fillMaxWidth().clickable(enabled = !busy) { select(rate) }.padding(vertical = 8.dp)) {
            Text("${rate.product} · ${rate.process}")
            Text(rate.payrollSummary(), color = MiuixTheme.colorScheme.onBackgroundVariant)
        }
    }
    if (matches.size > count) PayrollAction("显示更多（剩余 ${matches.size - count}）", !busy) { count += 12 }
}
