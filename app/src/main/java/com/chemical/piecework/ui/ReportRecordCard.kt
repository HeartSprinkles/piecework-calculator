package com.chemical.piecework.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.chemical.piecework.data.WorkReportEntity
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val reportTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

internal fun BigDecimal.asReportAmount(): String = setScale(maxOf(2, scale())).toPlainString()

@Composable
internal fun ReportRecordCard(
    report: WorkReportEntity,
    busy: Boolean = false,
    onSetVoided: ((Boolean) -> Unit)? = null,
) {
    var expanded by rememberSaveable(report.id) { mutableStateOf(false) }
    var confirming by remember(report.id, report.voided) { mutableStateOf(false) }
    val time = Instant.ofEpochMilli(report.timestamp).atZone(ZoneId.systemDefault()).format(reportTime)
    Card(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${report.product} · ${report.process}", style = MiuixTheme.textStyles.body1)
            Text("报工时间：$time · 单位：${unitLabel(report.unit)}", style = MiuixTheme.textStyles.footnote1)
            Text(
                "合格 ${report.qualified} · 返工 ${report.rework} · 料废 ${report.materialScrap} · 工废 ${report.laborScrap}",
                style = MiuixTheme.textStyles.footnote1,
            )
            Text("调整 ${report.adjustment}", style = MiuixTheme.textStyles.footnote1)
            val label = if (report.voided) "已作废 · 原应发" else "应发"
            Text("$label ¥${report.payable.toBigDecimal().asReportAmount()}", style = MiuixTheme.textStyles.subtitle)
            if (report.snapshot.isBlank()) {
                Text("该记录未保存计价快照", style = MiuixTheme.textStyles.footnote1)
            } else if (expanded) {
                Text(report.snapshot, style = MiuixTheme.textStyles.body1)
            }
            if (confirming && onSetVoided != null) {
                Text("作废后将从当月工资中扣除这笔报工，可在记录中恢复。")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton("取消", onClick = { confirming = false })
                    TextButton("确认作废", enabled = !busy, onClick = {
                        confirming = false
                        onSetVoided(true)
                    })
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (report.snapshot.isNotBlank()) {
                        TextButton(if (expanded) "收起快照" else "查看快照", onClick = { expanded = !expanded })
                    }
                    if (onSetVoided != null) {
                        TextButton(if (report.voided) "恢复" else "作废", enabled = !busy, onClick = {
                            if (report.voided) onSetVoided(false) else confirming = true
                        })
                    }
                }
            }
        }
    }
}
