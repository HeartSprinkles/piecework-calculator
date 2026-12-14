package com.chemical.piecework

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.theme.*
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.*
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector

class MainActivity : ComponentActivity() {
    private val workbench by viewModels<Workbench>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val controller = remember { ThemeController(ColorSchemeMode.System) }
            MiuixTheme(controller = controller) { PayrollDesk(workbench) }
        }
    }
}

private enum class Page(val title: String) { ENTRY("交接班计分"), HISTORY("记录") }

@Composable
private fun PayrollDesk(vm: Workbench) {
    val state by vm.session.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val pages = rememberSaveableStateHolder()
    var page by rememberSaveable { mutableStateOf(Page.ENTRY) }
    val icons = remember {
        listOf(MiuixIcons.Symbol.Settings, MiuixIcons.Symbol.ListView)
            .map { it.toImageVector(weight = SymbolWeights.Regular) }
    }
    BackHandler(page != Page.ENTRY || state.busy) { if (!state.busy) page = Page.ENTRY }
    Scaffold(
        topBar = { SmallTopAppBar(title = page.title, actions = {
            Text(if (state.busy) "处理中…" else "仅本机", modifier = Modifier.padding(end = 16.dp))
        }) },
        bottomBar = {
            NavigationBar {
                Page.entries.forEach { target ->
                    NavigationBarItem(selected = target == page, icon = icons[target.ordinal], label = if (target == Page.ENTRY) "计分" else "记录",
                        onClick = { if (!state.busy) page = target })
                }
            }
        },
    ) { padding ->
        val book = state.book
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            state.error?.let { error ->
                PayrollGroup("操作提示") {
                    Text(error)
                    if (book == null) PayrollAction("重新读取", !state.busy) { vm.reload() }
                    else PayrollAction("知道了", true) { vm.dismiss() }
                }
            }
            if (book != null) pages.SaveableStateProvider(page.name) {
                when (page) {
                    Page.ENTRY -> ShiftForm(state.busy) { shift, clear ->
                        vm.save(shift) {
                            clear()
                            Toast.makeText(context, "已保存本班 ${shift.calculate().total} 分", Toast.LENGTH_SHORT).show()
                        }
                    }
                    Page.HISTORY -> ShiftHistory(book.rows, state.busy, vm::change)
                }
            }
        }
    }
}
