package com.chemical.piecework.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter

/**
 * 页面顶部栏统一封装 —— 全部使用 Miuix 公共组件，无 Material3。
 *
 * 依据：
 * - miuix-guidelines / references/rules/page-shell.md：每页一个 Scaffold.topBar，
 *   次级页面包含返回动作，内容区消费 PaddingValues。
 * - miuix-components / references/bars-scroll-and-navigation.md：TopAppBar / SmallTopAppBar
 *   真实签名（title: String, navigationIcon, actions: RowScope）。
 * - miuix-components / references/controls-and-menus.md：顶部栏图标按钮用 Miuix IconButton。
 * - miuix-components / references/effects-and-icons.md（0.9.5 可变符号）：
 *   Icon(painter = rememberSymbolPainter(MiuixIcons.Symbol.Back, weight = ...))。
 */
@Composable
fun ScreenTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    compact: Boolean = true,
) {
    val navigationIcon: @Composable () -> Unit = {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = rememberSymbolPainter(
                        MiuixIcons.Symbol.Back,
                        weight = SymbolWeights.Regular,
                    ),
                    contentDescription = "返回",
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
    if (compact) {
        SmallTopAppBar(title = title, navigationIcon = navigationIcon, actions = actions)
    } else {
        TopAppBar(title = title, navigationIcon = navigationIcon, actions = actions)
    }
}
