package com.chemical.piecework.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.chemical.piecework.core.PieceworkCalculator.Unit as PriceUnit
import com.chemical.piecework.data.PriceConfigEntity
import java.util.UUID
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ReportScreen(vm: AppViewModel) {
    val prices by vm.prices.collectAsState(initial = emptyList())
    val busy by vm.busy.collectAsState()
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedTerms by rememberSaveable { mutableStateOf<String?>(null) }
    var requestId by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val selected = prices.firstOrNull { it.id == selectedId }
    val current = selected?.takeIf { it.terms() == selectedTerms }

    Scaffold(topBar = { ScreenTopBar(title = "报工") }) { padding ->
        Column(
            Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FormSection("计价配置") {
                when {
                    current != null -> PriceSummary(current)
                    selectedId != null -> Text("配置已变更或不可用，请重新选择。")
                    prices.isEmpty() -> Text("暂无配置，请先在单价配置页新增。")
                    else -> Text("按编号、产品或工序查找配置。")
                }
                TextButton(
                    text = if (current == null) "搜索配置" else "切换配置",
                    enabled = !busy && prices.isNotEmpty(),
                    onClick = { if (!vm.busy.value) choosing = true },
                )
            }
            if (current != null) {
                val draftId = requestId
                key(draftId) {
                    ReportFields(current, draftId, busy) { draft ->
                        if (!vm.busy.value && !choosing && requestId == draftId && selectedId == current.id &&
                            prices.firstOrNull { it.id == current.id } == current
                        ) {
                            vm.submitReport(current, draft) {
                                if (requestId == draftId) requestId = UUID.randomUUID().toString()
                            }
                        }
                    }
                }
            }
        }
        OverlayBottomSheet(show = choosing, title = "选择计价配置", onDismissRequest = { choosing = false }) {
            val query = rememberTextFieldState()
            val term = query.text.toString().trim().removePrefix("#")
            val results = prices.filter {
                it.id.toString().contains(term) || it.product.contains(term, true) || it.process.contains(term, true)
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.imePadding()) {
                FormField("编号、产品或工序", query, KeyboardType.Text)
                if (selectedId != null) Text("选择其他配置会清空已填数量和班组人数。")
                if (results.isEmpty()) Text("没有匹配的配置")
                LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(results, key = { it.id }) { price ->
                        Card(modifier = Modifier.fillMaxWidth(), onClick = {
                            if (choosing && !vm.busy.value && price in prices) {
                                if (price != current) {
                                    selectedId = price.id
                                    selectedTerms = price.terms()
                                    requestId = UUID.randomUUID().toString()
                                }
                                choosing = false
                            }
                        }) {
                            Column(Modifier.padding(16.dp)) { PriceSummary(price) }
                        }
                    }
                }
            }
        }
    }
}

// 同一 ID 的单价或规则变更后，旧草稿不能直接按新规则提交。
private fun PriceConfigEntity.terms() = listOf(
    product, process, unit, qualifiedPrice, reworkPrice, laborScrapPrice, materialScrapPrice,
    tieredEnabled, tiers, teamEnabled, auxiliaryUnit, auxiliaryPerMain,
).joinToString { "${it.toString().length}:$it" }

@Composable
private fun ReportFields(config: PriceConfigEntity, requestId: String, busy: Boolean, submit: (ReportDraft) -> Unit) {
    val qualified = rememberTextFieldState()
    val rework = rememberTextFieldState()
    val labor = rememberTextFieldState()
    val material = rememberTextFieldState()
    val adjustment = rememberTextFieldState()
    val teamSize = rememberTextFieldState()
    var unit by rememberSaveable { mutableStateOf(config.unit) }
    FormSection("报工数量") {
        if (config.auxiliaryUnit != null) {
            UnitChoices("填报单位", unit, PriceUnit.entries.filter { it.name == config.unit || it.name == config.auxiliaryUnit }) {
                if (!busy) unit = it
            }
        }
        val label = unitLabel(unit)
        FormField("合格数（$label）", qualified)
        FormField("返工数（$label）", rework)
        FormField("工废数（$label）", labor)
        FormField("料废数（$label）", material)
        FormField("调整工资（元，可为负）", adjustment, KeyboardType.Text)
        if (config.teamEnabled) FormField("班组人数（必填）", teamSize, KeyboardType.Number)
    }
    Button(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        enabled = !busy && (!config.teamEnabled || teamSize.text.isNotBlank()),
        onClick = {
            submit(ReportDraft(
                qualified = qualified.text.toString(), rework = rework.text.toString(),
                laborScrap = labor.text.toString(), materialScrap = material.text.toString(),
                adjustment = adjustment.text.toString(), teamSize = if (config.teamEnabled) teamSize.text.toString() else "1",
                unit = unit, requestId = requestId,
            ))
        },
    ) { Text(if (busy) "处理中…" else "提交报工", style = MiuixTheme.textStyles.button) }
}
