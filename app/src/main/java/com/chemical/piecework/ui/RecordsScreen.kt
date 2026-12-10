package com.chemical.piecework.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.chemical.piecework.data.WorkReportEntity
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 页面 4：报工记录页 —— 按工序/产品/日期筛选，展示同步状态（已同步/待上传）。
 *
 * 依据的 Miuix Skill reference：
 * - miuix-components / references/bars-scroll-and-navigation.md —— Scaffold / Card / SmallTitle 真实签名。
 * - miuix-components / references/controls-and-menus.md —— TextButton / Button / TextField(state=...)。
 * - miuix-guidelines / references/rules/design-system.md —— 分组标题 12dp 外边距；状态不只用颜色表达。
 */
@Composable
fun RecordsScreen(vm: AppViewModel) {
    val all by vm.reports.collectAsState(initial = emptyList())
    val processFilter by vm.filterProcess.collectAsState()
    val productFilter by vm.filterProduct.collectAsState()
    val dateFilter by vm.filterDate.collectAsState()

    val dateState = rememberTextFieldState("")
    LaunchedEffect(Unit) {
        snapshotFlow { dateState.text.toString() }.collect { text ->
            vm.setFilter(vm.filterProcess.value, vm.filterProduct.value, text.takeIf { it.isNotBlank() })
        }
    }

    Scaffold(
        topBar = { ScreenTopBar(title = "报工记录") },
    ) { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SmallTitle(text = "筛选")
            Card(modifier = Modifier.fillMaxWidth()) {
                Text("工序：${processFilter ?: "全部"}", style = MiuixTheme.textStyles.body1)
                FilterChips(all.map { it.process }.distinct(), processFilter) { p ->
                    vm.setFilter(p, productFilter, dateFilter)
                }
                Text("产品：${productFilter ?: "全部"}", style = MiuixTheme.textStyles.body1)
                FilterChips(all.map { it.product }.distinct(), productFilter) { p ->
                    vm.setFilter(processFilter, p, dateFilter)
                }
                TextField(
                    state = dateState,
                    label = "日期（yyyy-MM-dd）",
                    useLabelAsPlaceholder = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Button(onClick = { vm.retrySync() }, modifier = Modifier.fillMaxWidth()) {
                Text("上传待同步报工", style = MiuixTheme.textStyles.button)
            }

            SmallTitle(text = "报工流水")
            val visible = all.filter { r ->
                (processFilter == null || r.process == processFilter) &&
                    (productFilter == null || r.product == productFilter) &&
                    (dateFilter == null || formatDate(r.timestamp) == dateFilter)
            }
            if (visible.isEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text("无匹配的报工记录", style = MiuixTheme.textStyles.body1)
                }
            } else {
                visible.forEach { r -> ReportRecordCard(r) }
            }
        }
    }
}

@Composable
private fun FilterChips(items: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton("全部", onClick = { onSelect(null) })
        items.forEach { p -> TextButton(p, onClick = { onSelect(p) }) }
    }
}

@Composable
private fun ReportRecordCard(report: WorkReportEntity) {
    val synced = report.syncState == WorkReportEntity.SYNC_SYNCED
    Card(modifier = Modifier.fillMaxWidth()) {
        Text("${report.product} · ${report.process}", style = MiuixTheme.textStyles.body1)
        Text("报工时间：${formatDateTime(report.timestamp)}", style = MiuixTheme.textStyles.footnote1)
        Text(
            "合格 ${report.qualified} / 返工 ${report.rework} / 工废 ${report.laborScrap} / 料废 ${report.materialScrap}",
            style = MiuixTheme.textStyles.footnote1,
        )
        Text("应发 ¥${String.format(Locale.getDefault(), "%.2f", report.payable)}", style = MiuixTheme.textStyles.subtitle)
        Text(if (synced) "状态：已同步" else "状态：待上传", style = MiuixTheme.textStyles.footnote1)
    }
}

private fun formatDate(ts: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(ts))

private fun formatDateTime(ts: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ts))
