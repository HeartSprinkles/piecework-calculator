package com.chemical.piecework.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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

@Composable
fun WageScreen(vm: AppViewModel) {
    val month by vm.month.collectAsState()
    val result by vm.monthlyReports.collectAsState()
    val current = result?.takeIf { it.first == month }
    val reports = current?.second.orEmpty()
    val total = remember(reports) {
        reports.fold(BigDecimal.ZERO) { sum, report -> sum + report.payable.toBigDecimal() }
    }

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
        LazyColumn(
            modifier = Modifier.padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 16.dp),
        ) {
            if (current == null) {
                item { Text("正在读取当月报工…") }
                return@LazyColumn
            }
            item {
                SmallTitle(text = "当月应发合计 · 仅本地")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "¥ ${total.asReportAmount()}",
                        modifier = Modifier.padding(16.dp),
                        style = MiuixTheme.textStyles.title2,
                    )
                }
            }
            item { SmallTitle(text = "报工明细（${reports.size} 笔）", modifier = Modifier.padding(top = 12.dp)) }
            if (reports.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text("本月暂无有效报工", modifier = Modifier.padding(16.dp))
                    }
                }
            }
            items(reports, key = { it.id }) { report -> ReportRecordCard(report) }
        }
    }
}
