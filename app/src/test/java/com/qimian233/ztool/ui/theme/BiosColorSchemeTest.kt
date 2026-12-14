package com.qimian233.ztool.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class BiosColorSchemeTest {

    @Test
    fun buildBiosColorScheme_returnsFixedCgaColors() {
        val scheme = buildBiosColorScheme()
        assertEquals(BiosColors.Blue, scheme.background)
        assertEquals(BiosColors.Blue, scheme.surface)
        assertEquals(BiosColors.White, scheme.onBackground)
        assertEquals(BiosColors.White, scheme.onSurface)
        assertEquals(BiosColors.Yellow, scheme.primary)
        assertEquals(BiosColors.Red, scheme.primaryContainer)
        assertEquals(BiosColors.Red, scheme.error)
        assertEquals(BiosColors.LightGray, scheme.outline)
    }

    @Test
    fun buildBiosDialogColorScheme_returnsSilverGrayModalColors() {
        val dialog = buildBiosDialogColorScheme()
        assertEquals(BiosColors.LightGray, dialog.surface)
        assertEquals(BiosColors.Blue, dialog.onSurface)
        assertEquals(BiosColors.Black, dialog.onSurfaceVariant)
        assertEquals(BiosColors.Red, dialog.error)
    }
}
