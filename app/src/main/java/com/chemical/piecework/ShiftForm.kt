package com.chemical.piecework

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import top.yukonga.miuix.kmp.basic.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.UUID

private class ShiftCell(val code: TextFieldState, val points: TextFieldState) {
    fun line() = Line(code.payrollValue, points.payrollValue)
}

@Composable
private fun rememberShiftCell(): ShiftCell {
    val code = rememberTextFieldState()
    val points = rememberTextFieldState()
    return remember(code, points) { ShiftCell(code, points) }
}

@Composable
private fun RowScope.LineInputs(cell: ShiftCell, busy: Boolean) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PayrollInput(cell.code, "釜-批号", busy, KeyboardType.Text)
        PayrollInput(cell.points, "本班分数", busy)
    }
}

@Composable
private fun DetailedForm(busy: Boolean, save: (Shift, () -> Unit) -> Unit) {
    var id by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    val focus = LocalFocusManager.current
    key(id) {
        var rows by rememberSaveable { mutableIntStateOf(6) }
        val incoming = List(rows) { rememberShiftCell() }
        val outgoing = List(rows) { rememberShiftCell() }
        val manual = rememberTextFieldState()
        val shift = Shift(id, incoming.map { it.line() }, outgoing.map { it.line() }, manual.payrollValue)
        val preview = remember(shift) { runCatching { shift.calculate() } }
        val score = preview.getOrNull()

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            PayrollGroup("釜-批号示例 1-513 · 两栏都填本班分数") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("接班", Modifier.weight(1f), style = MiuixTheme.textStyles.title3)
                    Text("交班", Modifier.weight(1f), style = MiuixTheme.textStyles.title3)
                }
                repeat(rows) { index ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LineInputs(incoming[index], busy)
                        LineInputs(outgoing[index], busy)
                    }
                }
                PayrollAction("增加一行", !busy) { rows++ }
            }
            PayrollGroup("本班计分") {
                PayrollInput(manual, "整批数（留空自动）", busy, KeyboardType.Number)
                Text("每批 50.5 分。两栏须列全在制批次，跨月或跳号请手填整批数。", color = MiuixTheme.colorScheme.onBackgroundVariant)
                if (score == null) {
                    Text(preview.exceptionOrNull()?.message ?: "请核对批号和分数")
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("接班小计 ${score.left}", Modifier.weight(1f))
                        Text("交班小计 ${score.right}", Modifier.weight(1f))
                    }
                    val source = if (shift.manual.isBlank()) "自动" else "手动"
                    Text("整批 ${score.whole} 批（$source）")
                    Text("整批批号：${score.ranges.ifBlank { "—" }}")
                    Text("总分 ${score.total}", color = MiuixTheme.colorScheme.primary, style = MiuixTheme.textStyles.title1)
                }
                PayrollAction("保存计分", !busy && score != null, true) {
                    focus.clearFocus()
                    save(shift) {
                        if (id == shift.id) id = UUID.randomUUID().toString()
                    }
                }
            }
        }
    }
}

@Composable
fun ShiftForm(busy: Boolean, save: (Shift, () -> Unit) -> Unit) {
    var detailed by rememberSaveable { mutableStateOf(false) }
    val drafts = rememberSaveableStateHolder()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton("快速计分", enabled = !busy && detailed, onClick = { detailed = false })
            TextButton("逐釜填写", enabled = !busy && !detailed, onClick = { detailed = true })
        }
        drafts.SaveableStateProvider(if (detailed) "detail" else "quick") {
            if (detailed) DetailedForm(busy, save) else QuickForm(busy, save)
        }
    }
}

@Composable
private fun QuickForm(busy: Boolean, save: (Shift, () -> Unit) -> Unit) {
    var id by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    val focus = LocalFocusManager.current
    key(id) {
        val first = rememberTextFieldState()
        val last = rememberTextFieldState()
        val left = rememberTextFieldState()
        val right = rememberTextFieldState()
        val count = rememberTextFieldState()
        var manual by rememberSaveable { mutableStateOf(false) }
        val input = QuickInput(if (manual) "" else first.payrollValue, if (manual) "" else last.payrollValue,
            left.payrollValue, right.payrollValue)
        val shift = Shift(id, emptyList(), emptyList(), if (manual) count.payrollValue else "", input)
        val result = remember(shift, manual) { runCatching {
            require(!manual || shift.manual.isNotEmpty()) { "请填整批数" }
            shift.calculate()
        } }
        val score = result.getOrNull()
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            PayrollGroup(if (manual) "手填整批数" else "最大批号 · 不用填釜号") {
                if (manual) PayrollInput(count, "本班完整生产的批数", busy, KeyboardType.Number)
                else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PayrollInput(first, "接班最大号", busy, KeyboardType.Number, Modifier.weight(1f))
                    PayrollInput(last, "交班最大号", busy, KeyboardType.Number, Modifier.weight(1f))
                }
                TextButton(if (manual) "按批号推算" else "跨月、跳号或交班含接班旧批？手填整批数", enabled = !busy,
                    onClick = { manual = !manual })
            }
            PayrollGroup("每批一个分数 · 0 分也要填") {
                Text("用空格、逗号或加号隔开，可粘贴。如 33.5 15.5 27.5")
                PayrollInput(left, "接班分数", busy, KeyboardType.Text)
                PayrollInput(right, "交班分数", busy, KeyboardType.Text)
                if (score == null) Text(result.exceptionOrNull()?.message ?: "请核对输入")
                else {
                    Text(input.explanation(score, shift.manual))
                    Text("本班 ${score.total} 分", style = MiuixTheme.textStyles.title2, color = MiuixTheme.colorScheme.primary)
                }
                PayrollAction("保存本班", !busy && score != null, true) {
                    focus.clearFocus()
                    save(shift) { if (id == shift.id) id = UUID.randomUUID().toString() }
                }
            }
        }
    }
}
