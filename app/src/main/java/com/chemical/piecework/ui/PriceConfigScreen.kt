package com.chemical.piecework.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.chemical.piecework.core.PieceworkCalculator
import com.chemical.piecework.data.PriceConfigEntity
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.state.ToggleableState
import java.math.BigDecimal

/**
 * 页面 3：单价配置页。
 *
 * 字段：产品、工序、计价单位、合格单价、返工单价、料废工价、工废工价、
 * 阶梯价开关、班组计件开关。第一版通过开关配置是否启用。
 *
 * 依据的 Miuix Skill reference：
 * - miuix-components / references/bars-scroll-and-navigation.md —— Scaffold / Card / SmallTitle 真实签名。
 * - miuix-components / references/controls-and-menus.md —— TextField(state=...)、
 *   Checkbox(state=ToggleableState(...), onClick=...)（非 checked/onCheckedChange）、ButtonDefaults。
 * - miuix-guidelines / references/rules/design-system.md —— 分组 SmallTitle + Card、12dp 外边距。
 */
@Composable
fun PriceConfigScreen(vm: AppViewModel) {
    val prices by vm.prices.collectAsState(initial = emptyList())

    val product = rememberTextFieldState("")
    val process = rememberTextFieldState("")
    val qualifiedPrice = rememberTextFieldState("")
    val reworkPrice = rememberTextFieldState("")
    val materialScrapPrice = rememberTextFieldState("")
    val laborScrapPrice = rememberTextFieldState("")
    var unit by remember { mutableStateOf(PieceworkCalculator.Unit.PIECE) }
    var tiered by remember { mutableStateOf(false) }
    var team by remember { mutableStateOf(false) }
    var tierSpec by remember { mutableStateOf("") }

    Scaffold(
        topBar = { ScreenTopBar(title = "单价配置") },
    ) { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SmallTitle(text = "基本信息")
            Card(modifier = Modifier.fillMaxWidth()) {
                TextField(state = product, label = "产品", useLabelAsPlaceholder = true, modifier = Modifier.fillMaxWidth())
                TextField(state = process, label = "工序", useLabelAsPlaceholder = true, modifier = Modifier.fillMaxWidth())
                Text("计价单位：${unit.label}", style = MiuixTheme.textStyles.body1)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PieceworkCalculator.Unit.entries.forEach { u ->
                        TextButton(
                            text = u.label,
                            onClick = { unit = u },
                            enabled = u != unit,
                        )
                    }
                }
            }

            SmallTitle(text = "单价设置")
            Card(modifier = Modifier.fillMaxWidth()) {
                MoneyField("合格单价", qualifiedPrice)
                MoneyField("返工单价（折减工价，如标准价50%）", reworkPrice)
                MoneyField("料废工价（材料责任，视同合格计酬）", materialScrapPrice)
                MoneyField("工废工价（工人责任，计罚款）", laborScrapPrice)
            }

            SmallTitle(text = "可选规则")
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(
                        state = ToggleableState(tiered),
                        onClick = { tiered = !tiered },
                    )
                    Text("启用阶梯价", style = MiuixTheme.textStyles.body1)
                }
                if (tiered) {
                    val tierSpecState = rememberTextFieldState(tierSpec)
                    TextField(
                        state = tierSpecState,
                        label = "阶梯规格（上限:单价,上限:单价）",
                        useLabelAsPlaceholder = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LaunchedEffect(Unit) {
                        snapshotFlow { tierSpecState.text.toString() }.collect { tierSpec = it }
                    }
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(
                        state = ToggleableState(team),
                        onClick = { team = !team },
                    )
                    Text("启用班组计件", style = MiuixTheme.textStyles.body1)
                }
            }

            Button(
                onClick = {
                    vm.savePrice(
                        PriceConfigEntity(
                            product = product.text.toString(),
                            process = process.text.toString(),
                            unit = unit.name,
                            qualifiedPrice = dec(qualifiedPrice.text.toString()),
                            reworkPrice = dec(reworkPrice.text.toString()),
                            materialScrapPrice = dec(materialScrapPrice.text.toString()),
                            laborScrapPrice = dec(laborScrapPrice.text.toString()),
                            tieredEnabled = tiered,
                            tiers = tierSpec,
                            teamEnabled = team,
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("保存配置", style = MiuixTheme.textStyles.button)
            }

            SmallTitle(text = "已有配置")
            prices.forEach { p ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text("${p.product} · ${p.process} (${p.unit})", style = MiuixTheme.textStyles.body1)
                    Text(
                        "合格 ${p.qualifiedPrice} / 返工 ${p.reworkPrice} / 料废 ${p.materialScrapPrice} / 工废 ${p.laborScrapPrice}",
                        style = MiuixTheme.textStyles.footnote1,
                    )
                }
            }
        }
    }
}

@Composable
private fun MoneyField(label: String, state: androidx.compose.foundation.text.input.TextFieldState) {
    TextField(
        state = state,
        label = label,
        useLabelAsPlaceholder = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun dec(text: String): Double =
    text.trim().takeIf { it.isNotEmpty() }?.let { runCatching { BigDecimal(it).toDouble() }.getOrNull() } ?: 0.0
