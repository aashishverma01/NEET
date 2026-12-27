package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun RegenerationTheme(
    darkTheme: Boolean = true,
    edition: AppEditionTheme = AppEditionTheme.REGENERATION_CORE,
    content: @Composable () -> Unit
) {
    val spec = editionSpecFor(edition)
    val colorScheme = if (darkTheme) spec.darkColorScheme else spec.lightColorScheme

    CompositionLocalProvider(LocalEditionTheme provides spec) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RegenerationTypography,
            shapes = spec.shapes,
            content = content
        )
    }
}
