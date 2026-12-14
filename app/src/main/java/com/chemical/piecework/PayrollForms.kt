package com.chemical.piecework

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun PayrollGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    SmallTitle(text = title)
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

internal val TextFieldState.payrollValue get() = text.toString().trim()

@Composable
internal fun PayrollInput(
    field: TextFieldState, label: String, busy: Boolean,
    type: KeyboardType = KeyboardType.Decimal, modifier: Modifier = Modifier,
) {
    TextField(
        state = field, label = label, enabled = !busy, modifier = modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = type), lineLimits = TextFieldLineLimits.SingleLine,
    )
}

@Composable

@Composable
internal fun PayrollAction(label: String, enabled: Boolean, primary: Boolean = false, action: () -> Unit) {
    TextButton(
        text = label, onClick = action, enabled = enabled, modifier = Modifier.fillMaxWidth(),
        colors = if (primary) ButtonDefaults.textButtonColorsPrimary() else ButtonDefaults.textButtonColors(),
    )
}

@Composable
internal fun PayrollConfirm(title: String, body: String, action: String, dismiss: () -> Unit, accept: () -> Unit) {
    Dialog(onDismissRequest = dismiss) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MiuixTheme.textStyles.title3)
                Text(body, Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(text = "取消", onClick = dismiss, modifier = Modifier.weight(1f))
                    TextButton(text = action, onClick = accept, modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary())
                }
            }
        }
    }
}
