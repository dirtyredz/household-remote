package com.dirtyredz.householdremote.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteTokensTest {
    @Test fun finalHouseholdPalette() {
        assertEquals(0xFF000000.toInt(), RemotePalette.background.toArgb())
        assertEquals(0xFF4A0F2A.toInt(), RemotePalette.glow.toArgb())
        assertEquals(0xFFFF1493.toInt(), RemotePalette.accent.toArgb())
        assertEquals(RemotePalette.accent, RemotePalette.power)
        assertEquals(0xFFFFFFFF.toInt(), RemotePalette.text.toArgb())
        assertTrue(contrast(RemotePalette.text, RemotePalette.power) >= 3f)
    }

    @Test fun disabledLabelsRemainReadableAndDistinct() {
        for (surface in listOf(
            RemotePalette.control,
            RemotePalette.surface,
            RemotePalette.disabledSurface
        )) {
            assertTrue(contrast(RemotePalette.disabled, surface) >= 4.5f)
        }
        assertNotEquals(RemotePalette.text, RemotePalette.disabled)
        assertNotEquals(RemoteTokens.ring(true), RemoteTokens.ring(false))
        assertNotEquals(RemoteTokens.controlBorder(true), RemoteTokens.controlBorder(false))
        assertNotEquals(RemotePalette.accent, RemotePalette.disabledSurface)
    }

    @Test fun whiteHeartLabelAndOfflineTextHaveContrast() {
        // The owner's exact hot pink/white pairing has >3:1, but is below 4.5:1.
        assertTrue(contrast(RemotePalette.text, RemotePalette.accent) >= 3f)
        assertTrue(contrast(RemotePalette.muted, RemotePalette.background) >= 4.5f)
        assertTrue(contrast(RemotePalette.connected, RemotePalette.background) >= 4.5f)
    }

    @Test fun materialFixedRolesDoNotFallBackToLavender() {
        assertEquals(RemotePalette.accent, remoteColors.primaryFixed)
        assertEquals(RemotePalette.accent, remoteColors.secondaryFixed)
        assertEquals(RemotePalette.glow, remoteColors.primaryFixedDim)
        assertEquals(RemotePalette.glow, remoteColors.secondaryFixedDim)
        assertEquals(RemotePalette.connected, remoteColors.tertiaryFixed)
    }

    private fun contrast(light: Color, dark: Color): Float =
        (light.luminance() + 0.05f) / (dark.luminance() + 0.05f)
}
