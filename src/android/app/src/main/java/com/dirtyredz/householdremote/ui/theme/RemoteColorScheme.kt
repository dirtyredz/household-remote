package com.dirtyredz.householdremote.ui.theme

import androidx.compose.material3.darkColorScheme

internal val remoteColors = with(RemotePalette) {
    darkColorScheme(
        primary = accent, onPrimary = text,
        primaryContainer = glow, onPrimaryContainer = text,
        secondary = accent, onSecondary = text,
        secondaryContainer = control, onSecondaryContainer = text,
        tertiary = connected, onTertiary = background,
        tertiaryContainer = control, onTertiaryContainer = text,
        background = background, onBackground = text,
        surface = surface, onSurface = text,
        surfaceVariant = control, onSurfaceVariant = muted,
        surfaceTint = accent, inverseSurface = text, inverseOnSurface = surface,
        inversePrimary = glow,
        surfaceDim = surface, surfaceBright = control,
        surfaceContainerLowest = background, surfaceContainerLow = surface,
        surfaceContainer = surface, surfaceContainerHigh = control,
        surfaceContainerHighest = disabledSurface,
        outline = accent, outlineVariant = muted,
        error = error, onError = onError,
        errorContainer = onError, onErrorContainer = error,
        scrim = background,
        primaryFixed = accent, primaryFixedDim = glow,
        onPrimaryFixed = text, onPrimaryFixedVariant = text,
        secondaryFixed = accent, secondaryFixedDim = glow,
        onSecondaryFixed = text, onSecondaryFixedVariant = text,
        tertiaryFixed = connected, tertiaryFixedDim = control,
        onTertiaryFixed = background, onTertiaryFixedVariant = text
    )
}
