package com.yanhuozhang.offline.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePaletteTest {
    @Test
    fun `light theme uses fresh indigo brand on cool fintech canvas`() {
        assertEquals(Color(0xFF3B5BDB), YanHuoLightColors.primary)
        assertEquals(Color(0xFFEEF2FF), YanHuoLightColors.primaryContainer)
        assertEquals(Color(0xFFF5F7FA), YanHuoLightColors.background)
        assertEquals(Color.White, YanHuoLightColors.surface)
    }

    @Test
    fun `dark theme uses slate canvas and elevated surface`() {
        assertEquals(Color(0xFF6366F1), YanHuoDarkColors.primary)
        assertEquals(Color(0xFF1E1B4B), YanHuoDarkColors.primaryContainer)
        assertEquals(Color(0xFF0F172A), YanHuoDarkColors.background)
        assertEquals(Color(0xFF1E293B), YanHuoDarkColors.surface)
    }

    @Test
    fun `cards separate from the background in both themes`() {
        assertNotEquals(YanHuoLightColors.background, YanHuoLightColors.surface)
        assertNotEquals(YanHuoDarkColors.background, YanHuoDarkColors.surface)
    }

    @Test
    fun `theme selection returns only the fixed application palettes`() {
        assertSame(YanHuoLightColors, yanHuoColorScheme(darkTheme = false))
        assertSame(YanHuoDarkColors, yanHuoColorScheme(darkTheme = true))
    }

    @Test
    fun `income and expense are distinguishable in both themes`() {
        for (darkTheme in listOf(false, true)) {
            val money = yanHuoMoneyColors(darkTheme)
            assertNotEquals(money.income, money.expense)
        }
    }

    @Test
    fun `extended design tokens and chart palette stay readable in both themes`() {
        for (darkTheme in listOf(false, true)) {
            val extended = yanHuoExtendedColors(darkTheme)
            assertNotEquals(extended.obsidianStart, extended.onObsidian)
            assertNotEquals(extended.iconTileBg, extended.iconTileFg)
            assertNotEquals(extended.bgCanvas, extended.bgSurface)
            assertTrue(extended.chartPalette.size >= 8)
        }
    }
}
