package com.yanhuozhang.offline.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** 全屏页面。主界面内部再用 [MainTab] 切换四个标签页。 */
internal enum class AppScreen {
    MAIN,
    SETTINGS,
    MONTHLY_ANALYSIS,
}

internal enum class MainTab(val label: String) {
    HOME("首页"),
    LEDGER("账单"),
    PENDING("待确认"),
    STATISTICS("统计"),
}

/**
 * 一次打开的记账表单。[recordId] 为 null 表示新建账单；
 * [session] 每次打开都换新值，用作表单的 key，保证表单状态从头开始（分享截图时表单可能正开着）。
 */
internal data class EditorRequest(val recordId: Long?, val session: Int)

/**
 * 界面导航状态：当前页面、主界面标签和盖在主界面上的记账表单。
 * 待确认页确认事件用的表单由待确认页自己管理，不在这里。
 */
@Stable
internal class AppNavigation {
    var screen by mutableStateOf(AppScreen.MAIN)
        private set
    var tab by mutableStateOf(MainTab.HOME)
    var editor by mutableStateOf<EditorRequest?>(null)
        private set
    private var editorSessions = 0

    fun open(target: AppScreen) {
        screen = target
    }

    fun backToMain() {
        screen = AppScreen.MAIN
    }

    /** 回到主界面并打开记账表单；[recordId] 为 null 时新建账单。 */
    fun openEditor(recordId: Long? = null) {
        screen = AppScreen.MAIN
        editorSessions += 1
        editor = EditorRequest(recordId, editorSessions)
    }

    fun closeEditor() {
        editor = null
    }
}

@Composable
internal fun rememberAppNavigation(): AppNavigation = remember { AppNavigation() }
