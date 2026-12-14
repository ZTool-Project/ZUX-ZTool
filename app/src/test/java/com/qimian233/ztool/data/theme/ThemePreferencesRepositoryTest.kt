package com.qimian233.ztool.data.theme

import com.qimian233.ztool.ui.theme.FrontendStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemePreferencesRepositoryTest {

    @Test
    fun parseEnumOrDefault_returnsMatchingEntryIncludingBios() {
        val result = parseEnumOrDefault(
            raw = "Bios",
            entries = FrontendStyle.entries,
            defaultValue = FrontendStyle.Material3Expressive
        )
        assertEquals(FrontendStyle.Bios, result)
    }

    @Test
    fun parseEnumOrDefault_fallsBackToDefaultOnUnknownOrNullName() {
        val entriesWithoutBios = listOf(FrontendStyle.Material3Expressive, FrontendStyle.Miuix)
        assertEquals(
            FrontendStyle.Material3Expressive,
            parseEnumOrDefault("Bios", entriesWithoutBios, FrontendStyle.Material3Expressive)
        )
        assertEquals(
            FrontendStyle.Material3Expressive,
            parseEnumOrDefault("LegacyUnknownStyle", FrontendStyle.entries, FrontendStyle.Material3Expressive)
        )
        assertEquals(
            FrontendStyle.Material3Expressive,
            parseEnumOrDefault(null, FrontendStyle.entries, FrontendStyle.Material3Expressive)
        )
    }
}
