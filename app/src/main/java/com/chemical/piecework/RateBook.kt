package com.chemical.piecework

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.UUID
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults

@Composable
fun RateBook(rates: List<Rate>, busy: Boolean, save: (Rate, () -> Unit) -> Unit, delete: (Rate) -> Unit) {
    val search = rememberTextFieldState()
    val focus = LocalFocusManager.current
    var editing by rememberSaveable { mutableStateOf("") }
    var creating by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf("") }
    val listScroll = rememberScrollState()
    val original = rates.find { it.id == editing }
    val close = {
        focus.clearFocus()
        editing = ""
        creating = false
        deleting = ""
    }
    LaunchedEffect(deleting, original, busy) {
        if (deleting.isNotEmpty() && deleting == editing && original == null && !busy) close()
    }
    if (editing.isEmpty()) {
        Column(Modifier.fillMaxSize().verticalScroll(listScroll).padding(bottom = 16.dp)) {
            PayrollGroup("工序配置 · ${rates.size} 项") {
                PayrollAction("新增配置", !busy, true) {
                    focus.clearFocus()
                    creating = true
                    editing = UUID.randomUUID().toString()
                }
                if (rates.isEmpty()) Text("为每道工序设置计价单位和单价，报工时可直接选用。")
                else PayrollChoices(rates, search, busy) {
                    focus.clearFocus()
                    creating = false
                    editing = it.id
                }
            }
        }
    } else if (!creating && original == null) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            PayrollGroup("配置不可用") {
                Text("列表中已找不到这项配置。")
                PayrollAction("返回列表", !busy, action = close)
            }
        }
    } else key(editing) {
        RateEditor(original ?: Rate(id = editing), creating, busy, save, { rate ->
            deleting = rate.id
            delete(rate)
        }, close)
    }
}

private enum class RatePrompt { SAVE, DELETE, DISCARD }

@Composable
private fun RateEditor(
    source: Rate, creating: Boolean, busy: Boolean, save: (Rate, () -> Unit) -> Unit,
    delete: (Rate) -> Unit, close: () -> Unit,
) {
    val revision = rememberSaveable { source.revision }
    val stale = revision != source.revision
    val product = rememberTextFieldState(source.product)
    val process = rememberTextFieldState(source.process)
    val good = rememberTextFieldState(source.good)
    val redo = rememberTextFieldState(source.redo)
    val material = rememberTextFieldState(source.material)
    val penalty = rememberTextFieldState(source.penalty)
    val tiers = rememberTextFieldState(source.tiers)
    val ratio = rememberTextFieldState(source.ratio)
    var team by rememberSaveable { mutableStateOf(source.team) }
    var unit by rememberSaveable { mutableStateOf(source.unit) }
    var auxiliary by rememberSaveable { mutableStateOf(source.auxiliary) }
    val draft = Rate(
        id = source.id, revision = revision, product = product.payrollValue, process = process.payrollValue,
        good = good.payrollValue, redo = redo.payrollValue, material = material.payrollValue,
        penalty = penalty.payrollValue, tiers = tiers.payrollValue, team = team, unit = unit,
        auxiliary = auxiliary, ratio = if (auxiliary == null) "" else ratio.payrollValue,
    )
    val validation = remember(draft) { runCatching { Payroll.validate(draft) } }
    val valid = validation.getOrNull()
    val focus = LocalFocusManager.current
    var prompt by remember(draft, source, busy) { mutableStateOf<RatePrompt?>(null) }
    val canChange = !busy && !stale
    val changed = draft != source && valid != source
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        PayrollGroup(if (creating) "新增配置" else "编辑配置 · 版本 $revision") {
            if (stale) Text("此配置已有新版本，请返回列表重新打开。")
            PayrollAction("返回列表", !busy) {
                if (changed) prompt = RatePrompt.DISCARD else close()
            }
            PayrollInput(product, "产品名称", busy, KeyboardType.Text)
            PayrollInput(process, "工序名称", busy, KeyboardType.Text)
            RateOptions(listOf("个人计件", "班组均分"), if (team) 1 else 0, busy) { team = it == 1 }
            if (team) Text("报工时必须填写人数，按人均金额入账。")
        }
        PayrollGroup("主单位 · ${unit.label}") {
            RateOptions(Measure.entries.map { it.label }, unit.ordinal, busy) { index ->
                unit = Measure.entries[index]
                if (auxiliary == unit) auxiliary = null
            }
        }
        PayrollGroup("单价 · 元/${unit.label}") {
            PayrollPair(good, "合格（必填）", redo, "返工", busy)
            PayrollPair(material, "料废", penalty, "工废扣款", busy)
            Text("工废扣款填正数。除合格单价外，留空按 0 计算。")
            PayrollInput(tiers, "阶梯价（留空关闭）", busy, KeyboardType.Text)
            Text("累计上限:单价,累计上限:单价，例如 100:1,200:1.5。按主单位分档，超出末档按末档单价计算。")
        }
        PayrollGroup("辅助报工单位") {
            val choices = listOf<Measure?>(null) + Measure.entries.filter { it != unit }
            RateOptions(choices.map { it?.label ?: "关闭" }, choices.indexOf(auxiliary), busy) { auxiliary = choices[it] }
            auxiliary?.let {
                PayrollInput(ratio, "1${unit.label}等于多少${it.label}", busy)
                Text("1${unit.label} = ${ratio.payrollValue.ifEmpty { "—" }}${it.label}")
            }
        }
        PayrollGroup("核对配置") {
            when {
                stale -> Text("配置已更新，无法保存当前草稿。")
                valid == null -> Text(validation.exceptionOrNull()?.message ?: "请检查配置")
                else -> Text(valid.payrollSummary())
            }
            PayrollAction(if (creating) "添加配置" else "保存修改", valid != null && canChange && changed, true) {
                focus.clearFocus()
                prompt = RatePrompt.SAVE
            }
            if (!creating) PayrollAction("删除配置", canChange) {
                focus.clearFocus()
                prompt = RatePrompt.DELETE
            }
        }
    }
    val dismiss = { prompt = null }
    when (prompt) {
        RatePrompt.SAVE -> if (valid != null) PayrollConfirm(
            if (creating) "确认新增配置" else "确认修改配置",
            "${valid.product} · ${valid.process}\n${valid.payrollSummary()}\n" +
                "单价（元/${valid.unit.label}）\n合格 ${valid.good}　返工 ${valid.redo}\n料废 ${valid.material}　工废扣款 ${valid.penalty}\n" +
                "阶梯价：${valid.tiers.ifBlank { "关闭" }}", "保存", dismiss,
        ) {
            if (prompt == RatePrompt.SAVE && canChange) {
                dismiss()
                save(valid, close)
            }
        }
        RatePrompt.DELETE -> PayrollConfirm("删除配置？", "${source.product} · ${source.process}\n${source.payrollSummary()}\n删除后将无法再选择这项配置报工。", "删除", dismiss) {
            if (prompt == RatePrompt.DELETE && canChange) {
                dismiss()
                delete(source)
            }
        }
        RatePrompt.DISCARD -> PayrollConfirm("放弃修改？", "未保存的配置内容将丢失。", "放弃", dismiss) {
            dismiss()
            close()
        }
        null -> Unit
    }
}

@Composable
private fun RateOptions(labels: List<String>, selected: Int, busy: Boolean, onPick: (Int) -> Unit) {
    labels.indices.chunked(3).forEach { group ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            group.forEach { index ->
                TextButton(
                    text = labels[index], onClick = { onPick(index) }, enabled = !busy,
                    modifier = Modifier.weight(1f), insideMargin = PaddingValues(horizontal = 4.dp, vertical = 12.dp),
                    colors = if (index == selected) ButtonDefaults.textButtonColorsPrimary() else ButtonDefaults.textButtonColors(),
                )
            }
        }
    }
}
