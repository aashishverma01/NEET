package com.example

import com.example.ui.theme.AppEditionTheme
import com.example.ui.theme.editionSpecFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditionThemeTest {

    @Test
    fun editionFromIdRoundTripsAllEditionsAndFallsBackToCore() {
        AppEditionTheme.entries.forEach { edition ->
            assertEquals(edition, AppEditionTheme.fromId(edition.id))
        }
        assertEquals(AppEditionTheme.REGENERATION_CORE, AppEditionTheme.fromId(null))
        assertEquals(AppEditionTheme.REGENERATION_CORE, AppEditionTheme.fromId("unknown_theme"))
    }

    @Test
    fun drDoomEditionHasDistinctArmoredEmeraldGoldPaletteAndNerveTiers() {
        val core = editionSpecFor(AppEditionTheme.REGENERATION_CORE)
        val doom = editionSpecFor(AppEditionTheme.DR_DOOM)

        assertFalse(core.edition.isPremium)
        assertTrue(doom.edition.isPremium)
        assertEquals("EMERALD", doom.edition.badgeLabel)
        assertFalse(core.isImperialArmorBackdrop)
        assertTrue(doom.isImperialArmorBackdrop)
        assertNull(core.bevelHighlightColor)
        assertNotNull(doom.bevelHighlightColor)

        assertEquals(androidx.compose.ui.graphics.Color(0xFF030405), doom.backgroundVoid)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF00A878), doom.primaryAccent)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF19D6A0), doom.secondaryAccent)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFB89A58), doom.tertiaryAccent)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF424B48), doom.gunmetalBorder)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFB52C3D), doom.dangerAccent)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFAAB5AE), doom.darkColorScheme.onSurfaceVariant)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFF2F5F2), doom.darkColorScheme.onSurface)

        assertNotEquals(core.primaryAccent, doom.primaryAccent)
        assertNotEquals(core.cardTop, doom.cardTop)
        assertNotEquals(core.navSelectedColor, doom.navSelectedColor)
        assertEquals(5, doom.nerveTierColorsArgb.size)
    }

    @Test
    fun everyEditionDefinesUniquePrimaryAccentAndFiveNerveTiers() {
        val specs = AppEditionTheme.entries.map { editionSpecFor(it) }
        val uniqueIds = specs.map { it.edition.id }.toSet()
        val uniquePrimaryColors = specs.map { it.primaryAccent }.toSet()

        assertEquals(AppEditionTheme.entries.size, uniqueIds.size)
        assertEquals(AppEditionTheme.entries.size, uniquePrimaryColors.size)
        specs.forEach { spec ->
            assertEquals(5, spec.nerveTierColorsArgb.size)
        }
    }
}
