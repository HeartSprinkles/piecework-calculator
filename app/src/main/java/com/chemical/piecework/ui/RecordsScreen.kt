package com.chemical.piecework.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.ZoneId

@Composable
fun RecordsScreen(vm: AppViewModel) {
    val all by vm.reports.collectAsState(initial = emptyList())
    val processFilter by vm.filterProcess.collectAsState()
    val productFilter by vm.filterProduct.collectAsState()
    val dateFilter by vm.filterDate.collectAsState()
    val busy by vm.busy.collectAsState()
    val processes = remember(all) { all.map { it.process }.distinct() }
    val products = remember(all) { all.map { it.product }.distinct() }
    val zone = ZoneId.systemDefault()
    val visible = remember(all, processFilter, productFilter, dateFilter, zone) {
        all.filter { r ->
            (processFilter == null || r.process == processFilter) &&
                (productFilter == null || r.product == productFilter) &&
                (dateFilter == null || Instant.ofEpochMilli(r.timestamp).atZone(zone).toLocalDate().toString() == dateFilter)
        }
    }
    val dateState = rememberTextFieldState(dateFilter.orEmpty())
    LaunchedEffect(vm, dateState) {
        snapshotFlow { dateState.text.toString().trim() }.collect { text ->
            vm.setFilter(vm.filterProcess.value, vm.filterProduct.value, text.takeIf { it.isNotBlank() })
        }
    }

    Scaffold(topBar = { ScreenTopBar(title = "报工记录") }) { innerPadding ->
        LazyColumn(
            modifier = Modifier.padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 16.dp),
        ) {
            item {
                SmallTitle(text = "筛选")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("工序：${processFilter ?: "全部"}", style = MiuixTheme.textStyles.body1)
                        FilterChips(processes, processFilter) { vm.setFilter(it, productFilter, dateFilter) }
                        Text("产品：${productFilter ?: "全部"}", style = MiuixTheme.textStyles.body1)
                        FilterChips(products, productFilter) { vm.setFilter(processFilter, it, dateFilter) }
                        TextField(
                            state = dateState,
                            label = "日期（yyyy-MM-dd）",
                            useLabelAsPlaceholder = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            item { SmallTitle(text = "报工流水 · 仅本地（${visible.size} 笔）", modifier = Modifier.padding(top = 12.dp)) }
            if (visible.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text("无匹配的报工记录", modifier = Modifier.padding(16.dp))
                    }
                }
            }
            items(visible, key = { it.id }) { report ->
                ReportRecordCard(report, busy) { voided -> vm.setVoided(report.id, voided) }
            }
        }
    }
}

@Composable
private fun FilterChips(options: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item { TextButton("全部", enabled = selected != null, onClick = { onSelect(null) }) }
        items(options) { option ->
            TextButton(option, enabled = option != selected, onClick = { onSelect(option) })
        }
    }
}
