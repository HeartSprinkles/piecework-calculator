package com.chemical.piecework

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.UUID
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun Entry(rates: List<Rate>, busy: Boolean, openRates: () -> Unit, post: (Rate, Ticket, () -> Unit) -> Unit) {
    var selected by rememberSaveable { mutableStateOf("") }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val query = rememberTextFieldState()
    val focus = LocalFocusManager.current
    val drafts = rememberSaveableStateHolder()
    val rate = rates.find { it.id == selected }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        PayrollGroup("计价工序") {
            if (rate != null) {
                Text("${rate.product} · ${rate.process}", style = MiuixTheme.textStyles.title3)
                Text(rate.payrollSummary())
                PayrollAction(if (choosing) "取消切换" else "更换工序", !busy) { choosing = !choosing }
            } else if (selected.isNotEmpty()) Text("原配置不可用，请重新选择")
            if (rate == null || choosing) {
                if (rates.isEmpty()) Text("先添加产品和工序的计价规则，即可报工。")
                else PayrollChoices(rates, query, busy) {
                    focus.clearFocus()
                    selected = it.id
                    choosing = false
                }
                PayrollAction(if (rates.isEmpty()) "添加配置" else "管理配置", !busy, rates.isEmpty(), openRates)
            }
        }
        if (rate != null && !choosing) {
            drafts.SaveableStateProvider("${rate.id}@${rate.revision}") {
                var id by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
                key(id) {
                    EntryDraft(rate, id, busy, post) {
                        focus.clearFocus()
                        id = UUID.randomUUID().toString()
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryDraft(rate: Rate, id: String, busy: Boolean, post: (Rate, Ticket, () -> Unit) -> Unit, clear: () -> Unit) {
    val good = rememberTextFieldState()
    val redo = rememberTextFieldState()
    val material = rememberTextFieldState()
    val scrap = rememberTextFieldState()
    val adjustment = rememberTextFieldState()
    val people = rememberTextFieldState()
    var auxiliary by rememberSaveable { mutableStateOf(false) }
    val aux = rate.auxiliary
    val useAux = auxiliary && aux != null
    val unit = if (useAux) requireNotNull(aux).label else rate.unit.label
    val ticket = Ticket(
        id = id, good = good.payrollValue, redo = redo.payrollValue, material = material.payrollValue,
        scrap = scrap.payrollValue, adjustment = adjustment.payrollValue,
        people = if (rate.team) people.payrollValue else "", useAuxiliary = useAux,
    )
    val quote = remember(rate, ticket) { runCatching { Payroll.quote(rate, ticket, 0L) } }
    val receipt = quote.getOrNull()
    var confirm by remember(ticket, rate, busy) { mutableStateOf(false) }
    var switchUnit by remember(rate, busy) { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    PayrollGroup("报工数量 · $unit") {
        if (aux != null) {
            val target = if (useAux) rate.unit.label else aux.label
            PayrollAction("改用${target}报工", !busy) {
                if (listOf(ticket.good, ticket.redo, ticket.material, ticket.scrap).any { it.isNotEmpty() }) switchUnit = true
                else auxiliary = !useAux
            }
            if (switchUnit) PayrollConfirm("切换报工单位", "已填数字保持不变，全部数量将从${unit}改按${target}计算。", "切换", { switchUnit = false }) {
                switchUnit = false
                auxiliary = !useAux
            }
        }
        PayrollPair(good, "合格", redo, "返工", busy)
        PayrollPair(material, "料废", scrap, "工废", busy)
        PayrollInput(adjustment, "调整金额（元，扣款填负数）", busy, KeyboardType.Text)
        if (rate.team) PayrollInput(people, "班组人数（必填）", busy, KeyboardType.Number)
    }
    PayrollGroup(if (rate.team) "人均预估" else "工资预估") {
        if (receipt == null) Text(quote.exceptionOrNull()?.message ?: "请核对输入")
        else {
            Text("¥ ${receipt.cents.yuan()}", color = MiuixTheme.colorScheme.primary, style = MiuixTheme.textStyles.title1)
            Text(receipt.detail, style = MiuixTheme.textStyles.subtitle)
        }
        PayrollAction("核对报工", !busy && receipt != null, true) {
            focus.clearFocus()
            confirm = true
        }
    }
    if (confirm && receipt != null) {
        val label = if (rate.team) "人均" else "金额"
        PayrollConfirm("确认报工 · $label ¥${receipt.cents.yuan()}", receipt.detail, "提交", { confirm = false }) {
            if (confirm && !busy) {
                confirm = false
                post(rate, ticket, clear)
            }
        }
    }
}
