package com.chemical.piecework

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.chemical.piecework.ui.AppViewModel
import com.chemical.piecework.ui.PriceConfigScreen
import com.chemical.piecework.ui.RecordsScreen
import com.chemical.piecework.ui.ReportScreen
import com.chemical.piecework.ui.WageScreen
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Scan
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val themeController = remember { ThemeController(ColorSchemeMode.System) }
            MiuixTheme(controller = themeController) {
                AppNavHost(vm)
            }
        }
    }
}

private data class Dest(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

/**
 * 单 Activity + Compose Navigation 导航图。
 *
 * 依据：
 * - miuix-guidelines / references/app-shell-and-navigation.md：一个 selection 状态驱动底栏，
 *   bottomBar 切换目的地而不压栈。
 * - miuix-components / references/bars-scroll-and-navigation.md：NavigationBarItem 是 RowScope 扩展，
 *   签名 (selected, onClick, icon: ImageVector, label: String)。
 * - miuix-components / references/effects-and-icons.md（0.9.5 可变符号）：NavigationBarItem 要求
 *   ImageVector，用 symbol.toImageVector(weight=...) 并用 remember 缓存。
 * - miuix-components / references/setup-theme-colors.md：MiuixTheme(controller=ThemeController(...)) 单一根节点。
 */
@Composable
private fun AppNavHost(vm: AppViewModel) {
    com.chemical.piecework.ui.FormFeedback(vm)
    val navController = rememberNavController()
    // 必须缓存 ImageVector：每次重组重建会造成不必要的分配（Skill effects-and-icons.md）。
    val icons = remember {
        listOf(
            MiuixIcons.Symbol.Scan.toImageVector(weight = SymbolWeights.Regular),
            MiuixIcons.Symbol.Search.toImageVector(weight = SymbolWeights.Regular),
            MiuixIcons.Symbol.Settings.toImageVector(weight = SymbolWeights.Regular),
            MiuixIcons.Symbol.ListView.toImageVector(weight = SymbolWeights.Regular),
        )
    }
    val dests = listOf(
        "report" to "报工",
        "wage" to "核算",
        "price" to "单价",
        "records" to "记录",
    ).mapIndexed { index, (route, label) -> Dest(route, label, icons[index]) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                dests.forEach { dest ->
                    val selected = currentRoute == dest.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(dest.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = dest.icon,
                        label = dest.label,
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "report",
            modifier = Modifier.padding(innerPadding),
        ) {
            composable("report") { ReportScreen(vm) }
            composable("wage") { WageScreen(vm) }
            composable("price") { PriceConfigScreen(vm) }
            composable("records") { RecordsScreen(vm) }
        }
    }
}
