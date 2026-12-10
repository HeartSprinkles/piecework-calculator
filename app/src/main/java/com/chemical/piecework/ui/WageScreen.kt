package com.chemical.piecework.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.math.BigDecimal
import java.time.YearMonth
import java.util.Locale

/**
 * 页面 2：工资核算页 —— 按月汇总报工流水，展示每笔明细并支持切换月份。
 *
 * 依据的 Miuix Skill reference：
 * - miuix-components / references/bars-scroll-and-navigation.md —— Scaffold / SmallTopAppBar 宿主，
 *   Card(modifier, onClick) 与 SmallTitle 的真实签名。
 * - miuix-components / references/controls-and-menus.md —— 顶部栏图标按钮用 Miuix IconButton。
 * - miuix-guidelines / references/rules/design-system.md —— SmallTitle 紧邻 Card、12dp 外边距。
 */
@Composable
fun WageScreen(vm: AppViewModel) {
    val month by vm.month.collectAsState()
    var reports by remember { mutableStateOf<List<com.chemical.piecework.data.WorkReportEntity>>(emptyList()) }

    androidx.compose.runtime.LaunchedEffect(month) { reports = vm.reportsForMonth(month) }

    val total: BigDecimal = reports.fold(BigDecimal.ZERO) { acc, r -> acc + BigDecimal.valueOf(r.payable) }

    Scaffold(
        topBar = {
            ScreenTopBar(
                title = "工资核算 · ${month.year}年${month.monthValue}月",
                actions = {
                    IconButton(onClick = { vm.setMonth(month.minusMonths(1)) }) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronBackward),
                            contentDescription = "上个月",
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    IconButton(onClick = { vm.setMonth(month.plusMonths(1)) }) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronForward),
                            contentDescription = "下个月",
                            modifier = Modifier.size(24.dp),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SmallTitle(text = "当月应发合计")
            Card(modifier = Modifier.fillMaxWidth()) {
                Text("¥ ${fmt(total)}", style = MiuixTheme.textStyles.title2)
            }

            SmallTitle(text = "报工明细")
            if (reports.isEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text("本月暂无报工", style = MiuixTheme.textStyles.body1)
                }
            } else {
                reports.forEach { r ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text("${r.product} · ${r.process}", style = MiuixTheme.textStyles.body1)
                        Text(
                            "合格 ${fmt(r.qualified)} · 返工 ${fmt(r.rework)} · 料废 ${fmt(r.materialScrap)} · 工废 ${fmt(r.laborScrap)}",
                            style = MiuixTheme.textStyles.footnote1,
                        )
                        Text("调整 ${fmt(r.adjustment)}", style = MiuixTheme.textStyles.footnote1)
                        Text("应发：¥ ${fmt(r.payable)}", style = MiuixTheme.textStyles.subtitle)
                    }
                }
            }
        }
    }
}

private fun fmt(v: Double): String = String.format(Locale.getDefault(), "%.2f", v)
private fun fmt(v: BigDecimal): String = String.format(Locale.getDefault(), "%.2f", v.toDouble())
