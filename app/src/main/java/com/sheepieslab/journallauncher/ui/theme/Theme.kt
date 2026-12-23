/*
 * Copyright 2026 SheepiesLab
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.sheepieslab.journallauncher.ui.theme

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalEInkMode = staticCompositionLocalOf { false }

private val FallbackLightColorScheme = lightColorScheme()
private val FallbackDarkColorScheme = darkColorScheme()

/**
 * High-contrast Color E-Ink palette tuned for Kaleido 3 panels (e.g. Bigme HiBreak Pro Color):
 * - Pure #FFFFFF paper surfaces and #000000 ink to maximize monochrome 300 PPI clarity and prevent
 *   gray background dithering / ghosting.
 * - Saturated, distinct primary/secondary/tertiary chroma accents that stay legible through a
 *   150 PPI Kaleido 3 color filter array without collapsing into muddy gray.
 */
private val EInkLightColorScheme = lightColorScheme(
    primary = Color(0xFF0047AB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E6FF),
    onPrimaryContainer = Color(0xFF001A4D),
    secondary = Color(0xFF006B3C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD4F0DF),
    onSecondaryContainer = Color(0xFF002916),
    tertiary = Color(0xFFB33A00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDFCC),
    onTertiaryContainer = Color(0xFF4A1400),
    error = Color(0xFFC40000),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFD6D6),
    onErrorContainer = Color(0xFF5A0000),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFF1A1A1A),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFF2F2F2),
    outline = Color(0xFF000000),
    outlineVariant = Color(0xFF000000),
    inverseSurface = Color(0xFF000000),
    inverseOnSurface = Color(0xFFFFFFFF),
    inversePrimary = Color(0xFF80B3FF),
    scrim = Color(0xFF000000),
)

private val EInkDarkColorScheme = darkColorScheme(
    primary = Color(0xFF66B2FF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF002B5C),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFF5CE6A0),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF003B1F),
    onSecondaryContainer = Color(0xFFFFFFFF),
    tertiary = Color(0xFFFF945C),
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF521A00),
    onTertiaryContainer = Color(0xFFFFFFFF),
    error = Color(0xFFFF6666),
    onError = Color(0xFF000000),
    errorContainer = Color(0xFF5C0000),
    onErrorContainer = Color(0xFFFFFFFF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF000000),
    onSurfaceVariant = Color(0xFFE6E6E6),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF000000),
    surfaceContainer = Color(0xFF000000),
    surfaceContainerHigh = Color(0xFF000000),
    surfaceContainerHighest = Color(0xFF141414),
    outline = Color(0xFFFFFFFF),
    outlineVariant = Color(0xFFFFFFFF),
    inverseSurface = Color(0xFFFFFFFF),
    inverseOnSurface = Color(0xFF000000),
    inversePrimary = Color(0xFF0047AB),
    scrim = Color(0xFF000000),
)

private val DefaultTypography = Typography()

private val EInkTypography = Typography(
    displayLarge = DefaultTypography.displayLarge.copy(fontWeight = FontWeight.Bold),
    displayMedium = DefaultTypography.displayMedium.copy(fontWeight = FontWeight.Bold),
    displaySmall = DefaultTypography.displaySmall.copy(fontWeight = FontWeight.Bold),
    headlineLarge = DefaultTypography.headlineLarge.copy(fontWeight = FontWeight.Bold),
    headlineMedium = DefaultTypography.headlineMedium.copy(fontWeight = FontWeight.Bold),
    headlineSmall = DefaultTypography.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = DefaultTypography.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = DefaultTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = DefaultTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = DefaultTypography.bodyLarge.copy(fontWeight = FontWeight.Medium),
    bodyMedium = DefaultTypography.bodyMedium.copy(fontWeight = FontWeight.Medium),
    bodySmall = DefaultTypography.bodySmall.copy(fontWeight = FontWeight.Medium),
    labelLarge = DefaultTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = DefaultTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = DefaultTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalLauncherTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    eInkMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme: ColorScheme = when {
        eInkMode -> if (darkTheme) EInkDarkColorScheme else EInkLightColorScheme
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> FallbackDarkColorScheme
        else -> FallbackLightColorScheme
    }
    val typography = if (eInkMode) EInkTypography else DefaultTypography

    if (eInkMode) {
        CompositionLocalProvider(
            LocalEInkMode provides true,
            LocalOverscrollFactory provides null,
            LocalRippleConfiguration provides null,
        ) {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = typography,
                content = content
            )
        }
    } else {
        CompositionLocalProvider(LocalEInkMode provides false) {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = typography,
                content = content
            )
        }
    }
}

object WallpaperSurfaceDefaults {
    const val DefaultScrimAlpha: Float = 0.38f
    const val MinScrimAlpha: Float = 0.0f
    const val MaxScrimAlpha: Float = 0.85f
    const val EntryCardAlpha: Float = 0.86f
    const val DockSurfaceAlpha: Float = 0.88f

    @Composable
    fun scrimColor(alpha: Float): Color = if (LocalEInkMode.current) {
        MaterialTheme.colorScheme.background
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = alpha.coerceIn(MinScrimAlpha, MaxScrimAlpha))
    }

    @Composable
    fun entryCardColor(): Color = if (LocalEInkMode.current) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = EntryCardAlpha)
    }

    @Composable
    fun dockContainerColor(): Color = if (LocalEInkMode.current) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = DockSurfaceAlpha)
    }

    @Composable
    fun cardBorder(
        highlighted: Boolean = false,
        emphasized: Boolean = false,
    ): BorderStroke? = if (LocalEInkMode.current) {
        BorderStroke(
            width = if (highlighted) 3.dp else 2.dp,
            color = when {
                highlighted -> MaterialTheme.colorScheme.primary
                emphasized -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline
            }
        )
    } else {
        when {
            highlighted -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            emphasized -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
            else -> null
        }
    }

    @Composable
    fun chipBorder(selected: Boolean = false): BorderStroke? = if (LocalEInkMode.current) {
        BorderStroke(
            width = if (selected) 2.dp else 1.5.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    } else {
        null
    }

    @Composable
    fun dividerThickness(): Dp = if (LocalEInkMode.current) 1.5.dp else DividerDefaults.Thickness

    @Composable
    fun cardElevation(): CardElevation = if (LocalEInkMode.current) {
        CardDefaults.cardElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            focusedElevation = 0.dp,
            hoveredElevation = 0.dp,
            draggedElevation = 0.dp,
            disabledElevation = 0.dp,
        )
    } else {
        CardDefaults.cardElevation()
    }
}
