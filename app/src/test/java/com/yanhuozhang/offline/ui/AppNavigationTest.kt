package com.yanhuozhang.offline.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppNavigationTest {
    @Test
    fun `screens switch and back always returns to main with the tab kept`() {
        val navigation = AppNavigation()
        navigation.tab = MainTab.STATISTICS

        navigation.open(AppScreen.MONTHLY_ANALYSIS)
        assertEquals(AppScreen.MONTHLY_ANALYSIS, navigation.screen)

        navigation.backToMain()
        assertEquals(AppScreen.MAIN, navigation.screen)
        assertEquals(MainTab.STATISTICS, navigation.tab)
    }

    @Test
    fun `opening the editor leaves other screens and starts a fresh form each time`() {
        val navigation = AppNavigation()
        navigation.open(AppScreen.SETTINGS)

        navigation.openEditor()
        val first = navigation.editor
        assertEquals(AppScreen.MAIN, navigation.screen)
        assertNull(first?.recordId)

        navigation.openEditor(recordId = 42)
        val second = navigation.editor
        assertEquals(42L, second?.recordId)
        assertNotEquals(first?.session, second?.session)

        navigation.closeEditor()
        assertNull(navigation.editor)
    }
}
