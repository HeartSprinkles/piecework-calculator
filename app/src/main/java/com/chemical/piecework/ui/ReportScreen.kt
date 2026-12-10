package com.chemical.piecework.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Scan
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import java.math.BigDecimal

/**
 * 页面 1：报工页（首页）。
 *
 * 三步完成：选工序 → 填数量 → 提交。四类数量分开填写，离线暂存，
 * 恢复后由 WorkRepository 自动上传并保留实际时间戳。
 *
 * 依据的 Miuix Skill reference：
 * - miuix-components / references/bars-scroll-and-navigation.md —— Scaffold + TopAppBar 宿主、
 *   Card/SmallTitle 的 16dp/12dp 间距与真实签名。
 * - miuix-components / references/controls-and-menus.md —— TextField(state=rememberTextFieldState)、
 *   Button(colors=ButtonDefaults)、IconButton 公共组件。
 * - miuix-components / references/overlays-and-windows.md —— OverlayBottomSheet(show=...) 保持组合。
 * - miuix-guidelines / references/rules/design-system.md —— SmallTitle 紧邻 Card、12dp 外边距。
 */
@Composable
fun ReportScreen(vm: AppViewModel) {
    val prices by vm.prices.collectAsState(initial = emptyList())
    val units = PieceworkCalculator.Unit.entries

    var selected by remember { mutableStateOf<PriceConfigEntity?>(null) }
    var showSheet by remember { mutableStateOf(false) }

    // 四类数量独立状态
    val qualified = rememberTextFieldState("")
    val rework = rememberTextFieldState("")
    val laborScrap = rememberTextFieldState("")
    val materialScrap = rememberTextFieldState("")
    val adjustment = rememberTextFieldState("0")

    Scaffold(
        topBar = {
            ScreenTopBar(
                title = "报工",
                actions = {
                    IconButton(onClick = { showSheet = true }) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Scan),
                            contentDescription = "扫码选工序",
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    IconButton(onClick = { showSheet = true }) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                            contentDescription = "选择工序",
                            modifier = Modifier.size(24.dp),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SmallTitle(text = "第一步 · 选择工序")
            Card(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = selected?.let { "${it.product} · ${it.process}" } ?: "未选择工序（点击右上角扫码/搜索）",
                    style = MiuixTheme.textStyles.body1,
                )
            }

            SmallTitle(text = "第二步 · 填写数量")
            Card(modifier = Modifier.fillMaxWidth()) {
                NumberField("合格数", qualified)
                NumberField("返工数", rework)
                NumberField("工废数（工人责任，不计酬并罚款）", laborScrap)
                NumberField("料废数（材料责任，按料废工价计酬）", materialScrap)
                NumberField("调整工资（可为负）", adjustment)
            }

            SmallTitle(text = "第三步 · 提交")
            Button(
                onClick = {
                    val config = selected ?: run { showSheet = true; return@Button }
                    vm.submitReport(
                        product = config.product,
                        process = config.process,
                        unit = runCatching { PieceworkCalculator.Unit.valueOf(config.unit) }
                            .getOrDefault(PieceworkCalculator.Unit.PIECE),
                        config = config,
                        quantity = PieceworkCalculator.ReportQuantity(
                            qualified = decimalOf(qualified.text.toString()),
                            rework = decimalOf(rework.text.toString()),
                            laborScrap = decimalOf(laborScrap.text.toString()),
                            materialScrap = decimalOf(materialScrap.text.toString()),
                            adjustment = decimalOf(adjustment.text.toString()),
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = selected != null,
            ) {
                Text("提交报工", style = MiuixTheme.textStyles.button)
            }
        }

        // 工序选择底部弹层（保持组合，show 控制显隐）
        OverlayBottomSheet(
            show = showSheet,
            title = "选择工序",
            onDismissRequest = { showSheet = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                prices.forEach { config ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { selected = config; showSheet = false },
                    ) {
                        Text("${config.product} · ${config.process}", style = MiuixTheme.textStyles.body1)
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberField(label: String, state: androidx.compose.foundation.text.input.TextFieldState) {
    TextField(
        state = state,
        label = label,
        useLabelAsPlaceholder = true,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun decimalOf(text: String): BigDecimal =
    text.trim().takeIf { it.isNotEmpty() }?.let { runCatching { BigDecimal(it) }.getOrNull() }
        ?: BigDecimal.ZERO
