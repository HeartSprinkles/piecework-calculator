package com.chemical.piecework.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.chemical.piecework.core.PieceworkCalculator.Unit as PriceUnit
import com.chemical.piecework.data.PriceConfigEntity
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun FormSection(title: String, content: @Composable () -> Unit) {
    Column {
        SmallTitle(text = title)
        Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                content()
            }
        }
    }
}

@Composable
internal fun FormField(label: String, state: TextFieldState, keyboard: KeyboardType = KeyboardType.Decimal) {
    TextField(
        state = state,
        label = label,
        useLabelAsPlaceholder = true,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth(),
    )
}

internal fun unitLabel(name: String) = PriceUnit.entries.firstOrNull { it.name == name }?.label ?: name

@Composable
internal fun UnitChoices(label: String, selected: String, options: List<PriceUnit>, onSelect: (String) -> Unit) {
    Text("$label：${unitLabel(selected)}", style = MiuixTheme.textStyles.body1)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            TextButton(text = option.label, enabled = selected != option.name, onClick = { onSelect(option.name) })
        }
    }
}

@Composable
internal fun PriceSummary(price: PriceConfigEntity) {
    Text("#${price.id}  ${price.product} · ${price.process}", style = MiuixTheme.textStyles.body1)
    Text(
        buildString {
            append("合格 ${price.qualifiedPrice} 元/${unitLabel(price.unit)}")
            if (price.teamEnabled) append(" · 班组均分")
            if (price.tieredEnabled) append(" · 阶梯价")
            price.auxiliaryUnit?.let { append("\n1 ${unitLabel(price.unit)} = ${price.auxiliaryPerMain} ${unitLabel(it)}") }
        },
        style = MiuixTheme.textStyles.footnote1,
    )
}

@Composable
internal fun FormFeedback(vm: AppViewModel) {
    val message = vm.message.collectAsState().value
    val context = LocalContext.current
    LaunchedEffect(message) {
        if (!message.isNullOrBlank() && vm.message.value == message) {
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
            vm.clearMessage()
        }
    }
}
