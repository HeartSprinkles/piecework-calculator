package com.chemical.piecework.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.chemical.piecework.core.PieceworkCalculator.Unit as PriceUnit
import com.chemical.piecework.data.PriceConfigEntity
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PriceConfigScreen(vm: AppViewModel) {
    val prices by vm.prices.collectAsState(initial = emptyList())
    val busy by vm.busy.collectAsState()
    // null 为列表，0 为新增，正数为数据库主键。
    var editorId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleting by remember { mutableStateOf<PriceConfigEntity?>(null) }
    val id = editorId
    val original = prices.firstOrNull { it.id == id }
    BackHandler(enabled = id != null) { if (!vm.busy.value) editorId = null }
    Scaffold(topBar = {
        ScreenTopBar(title = when (id) {
            null -> "单价配置"
            0L -> "新增配置"
            else -> "编辑配置 #$id"
        }, onBack = if (id == null) null else ({ if (!vm.busy.value) editorId = null }))
    }) { padding ->
        if (id == null) {
            LazyColumn(
                Modifier.padding(padding).padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Button(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        enabled = !busy,
                        onClick = { if (!vm.busy.value) editorId = 0L },
                    ) { Text("新增配置") }
                }
                if (prices.isEmpty()) item { FormSection("已有配置") { Text("还没有单价配置。") } }
                items(prices, key = { it.id }) { price ->
                    Column {
                        if (price.id == prices.firstOrNull()?.id) SmallTitle(text = "已有配置（${prices.size}）")
                        Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PriceSummary(price)
                                Text(
                                    "返工 ${price.reworkPrice} · 料废 ${price.materialScrapPrice} · 工废扣款 ${price.laborScrapPrice}",
                                    style = MiuixTheme.textStyles.footnote1,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(text = "编辑", enabled = !busy, onClick = {
                                        if (!vm.busy.value) editorId = price.id
                                    })
                                    TextButton(text = "删除", enabled = !busy, onClick = {
                                        if (!vm.busy.value) deleting = price
                                    })
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (id == 0L || original != null) {
                    key(id) {
                        val startingPrice = remember { original }
                        if (startingPrice == original) {
                            PriceEditor(startingPrice, busy) { price ->
                                if (!vm.busy.value && editorId == id && prices.firstOrNull { it.id == id } == startingPrice) {
                                    vm.savePrice(price) { if (editorId == id) editorId = null }
                                }
                            }
                        } else {
                            FormSection("配置已变更") { Text("请返回列表重新编辑。") }
                        }
                    }
                } else {
                    FormSection("配置不可用") { Text("未找到该配置，请返回列表。") }
                }
                TextButton(text = "返回列表", enabled = !busy, onClick = { if (!vm.busy.value) editorId = null })
            }
        }
        OverlayBottomSheet(show = deleting != null, title = "确认删除配置？", onDismissRequest = { deleting = null }) {
            deleting?.let { price ->
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PriceSummary(price)
                    Text(if (price in prices) "删除后无法撤销。" else "配置已变更，请重新选择。")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(text = "取消", onClick = { deleting = null })
                        Button(enabled = !busy && price in prices, onClick = {
                            if (deleting == price && price in prices && !vm.busy.value) {
                                deleting = null
                                vm.deletePrice(price)
                            }
                        }) { Text("确认删除") }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceEditor(price: PriceConfigEntity?, busy: Boolean, save: (PriceConfigEntity) -> Unit) {
    val product = rememberTextFieldState(price?.product.orEmpty())
    val process = rememberTextFieldState(price?.process.orEmpty())
    val qualified = rememberTextFieldState(price?.qualifiedPrice.orEmpty())
    val rework = rememberTextFieldState(price?.reworkPrice.orEmpty())
    val material = rememberTextFieldState(price?.materialScrapPrice.orEmpty())
    val labor = rememberTextFieldState(price?.laborScrapPrice.orEmpty())
    val tiers = rememberTextFieldState(price?.tiers.orEmpty())
    val rate = rememberTextFieldState(price?.auxiliaryPerMain.orEmpty())
    var main by rememberSaveable { mutableStateOf(price?.unit ?: PriceUnit.PIECE.name) }
    var auxiliary by rememberSaveable { mutableStateOf(price?.auxiliaryUnit) }
    var team by rememberSaveable { mutableStateOf(price?.teamEnabled == true) }
    var tiered by rememberSaveable { mutableStateOf(price?.tieredEnabled == true) }
    val otherUnits = PriceUnit.entries.filter { it.name != main }

    FormSection("基本信息") {
        FormField("产品", product, KeyboardType.Text)
        FormField("工序", process, KeyboardType.Text)
        UnitChoices("计价单位", main, PriceUnit.entries) {
            main = it
            if (auxiliary == main) auxiliary = null
            rate.edit { replace(0, length, "") }
        }
        RuleToggle("允许按辅单位报工", auxiliary != null) {
            auxiliary = if (it) otherUnits.first().name else null
            rate.edit { replace(0, length, "") }
        }
        auxiliary?.let { unit ->
            UnitChoices("辅单位", unit, otherUnits) {
                auxiliary = it
                rate.edit { replace(0, length, "") }
            }
            FormField("换算率（1 ${unitLabel(main)} 等于多少${unitLabel(unit)}）", rate)
        }
    }
    FormSection("单价（元/${unitLabel(main)}，除合格外留空按零）") {
        FormField("合格单价", qualified)
        FormField("返工单价", rework)
        FormField("料废单价", material)
        FormField("工废扣款单价", labor)
    }
    FormSection("计件规则") {
        RuleToggle("合格品启用阶梯价", tiered) { tiered = it }
        if (tiered) FormField("累计上限:单价,累计上限:单价", tiers, KeyboardType.Text)
        RuleToggle("班组计件，按报工人数均分", team) { team = it }
    }
    Button(
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        onClick = {
            save(PriceConfigEntity(
                id = price?.id ?: 0L,
                product = product.text.toString(), process = process.text.toString(), unit = main,
                qualifiedPrice = qualified.text.toString(), reworkPrice = rework.text.toString(),
                materialScrapPrice = material.text.toString(), laborScrapPrice = labor.text.toString(),
                tieredEnabled = tiered, tiers = if (tiered) tiers.text.toString() else "",
                teamEnabled = team, auxiliaryUnit = auxiliary,
                auxiliaryPerMain = auxiliary?.let { rate.text.toString() },
            ))
        },
    ) { Text(if (busy) "处理中…" else "保存配置", style = MiuixTheme.textStyles.button) }
}

@Composable
private fun RuleToggle(label: String, active: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(state = ToggleableState(active), onClick = { change(!active) })
        Text(label, style = MiuixTheme.textStyles.body1)
    }
}
