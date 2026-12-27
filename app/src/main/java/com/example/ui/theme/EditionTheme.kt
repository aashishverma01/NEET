package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AppEditionTheme(
    val id: String,
    val displayName: String,
    val badgeLabel: String,
    val subtitle: String,
    val isPremium: Boolean
) {
    REGENERATION_CORE(
        id = "regeneration_core",
        displayName = "Regeneration Core",
        badgeLabel = "CORE",
        subtitle = "Pitch-black void, midnight telemetry & crimson nerves",
        isPremium = false
    ),
    DR_DOOM(
        id = "dr_doom",
        displayName = "Doom Edition",
        badgeLabel = "EMERALD",
        subtitle = "Obsidian armor, gunmetal plating, emerald & antique gold",
        isPremium = true
    ),
    CRIMSON_PROTOCOL(
        id = "crimson_protocol",
        displayName = "Crimson Protocol",
        badgeLabel = "CRIMSON",
        subtitle = "Carbon stealth slate, tactical crimson & amber telemetry",
        isPremium = true
    ),
    CYBER_GOLD(
        id = "cyber_gold",
        displayName = "Cyber-Gold Sovereign",
        badgeLabel = "SOVEREIGN",
        subtitle = "Smoked obsidian, champagne gold & electric cyan accents",
        isPremium = true
    ),
    QUANTUM_VIOLET(
        id = "quantum_violet",
        displayName = "Quantum Violet",
        badgeLabel = "QUANTUM",
        subtitle = "Deep-space obsidian, ultraviolet pulse & bioluminescent teal",
        isPremium = true
    );

    companion object {
        fun fromId(raw: String?): AppEditionTheme =
            entries.firstOrNull { it.id == raw } ?: REGENERATION_CORE
    }
}

@Immutable
data class EditionThemeSpec(
    val edition: AppEditionTheme,
    val backgroundVoid: Color,
    val surfaceChrome: Color,
    val cardTop: Color,
    val cardBottom: Color,
    val cardElevatedTop: Color,
    val cardElevatedBottom: Color,
    val cardBorder: Color,
    val cardDivider: Color,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val tertiaryAccent: Color,
    val dangerAccent: Color,
    val navSelectedColor: Color,
    val bevelHighlightColor: Color?,
    val metallicSurface: Color,
    val gunmetalBorder: Color,
    val isImperialArmorBackdrop: Boolean,
    val cardCornerRadius: Dp,
    val nerveTierColorsArgb: IntArray,
    val nerveNodeArgb: Int,
    val pulseTailColor: Color,
    val pulseBodyColor: Color,
    val pulseTipColor: Color,
    val darkColorScheme: ColorScheme,
    val lightColorScheme: ColorScheme,
    val shapes: Shapes
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EditionThemeSpec) return false
        return edition == other.edition
    }

    override fun hashCode(): Int = edition.hashCode()
}

private val DefaultCoreSpec = EditionThemeSpec(
    edition = AppEditionTheme.REGENERATION_CORE,
    backgroundVoid = PitchBlackBg,
    surfaceChrome = PitchBlackSurfaceChrome,
    cardTop = Color(0xFF0E1828),
    cardBottom = Color(0xFF080E18),
    cardElevatedTop = Color(0xFF142338),
    cardElevatedBottom = Color(0xFF0B1422),
    cardBorder = MidnightBorder,
    cardDivider = MidnightBorderSubtle,
    primaryAccent = ProductivityGreen,
    secondaryAccent = CyanAccent,
    tertiaryAccent = WarningAmber,
    dangerAccent = DangerRed,
    navSelectedColor = CyanAccent,
    bevelHighlightColor = null,
    metallicSurface = MidnightElevated,
    gunmetalBorder = MidnightBorder,
    isImperialArmorBackdrop = false,
    cardCornerRadius = 18.dp,
    nerveTierColorsArgb = intArrayOf(
        argbColorInt(195, 86, 12, 24),
        argbColorInt(175, 72, 10, 20),
        argbColorInt(150, 58, 8, 17),
        argbColorInt(122, 46, 6, 13),
        argbColorInt(92, 34, 5, 10)
    ),
    nerveNodeArgb = argbColorInt(140, 82, 12, 24),
    pulseTailColor = Color(0xFF6B0E1D),
    pulseBodyColor = Color(0xFFA61A30),
    pulseTipColor = Color(0xFFD9304A),
    darkColorScheme = darkColorScheme(
        primary = ProductivityGreen,
        onPrimary = OnProductivityGreen,
        primaryContainer = GreenContainerDark,
        onPrimaryContainer = GreenOnContainerDark,
        secondary = CyanAccent,
        onSecondary = Color(0xFF041D2B),
        secondaryContainer = CyanContainerDark,
        onSecondaryContainer = CyanOnContainerDark,
        tertiary = WarningAmber,
        onTertiary = Color(0xFF2B1A03),
        tertiaryContainer = AmberContainerDark,
        onTertiaryContainer = AmberOnContainerDark,
        error = DangerRed,
        onError = Color(0xFF2F050D),
        errorContainer = RedContainerDark,
        onErrorContainer = RedOnContainerDark,
        background = PitchBlackBg,
        onBackground = TextPrimaryDark,
        surface = PitchBlackSurfaceChrome,
        onSurface = TextPrimaryDark,
        surfaceVariant = MidnightElevated,
        onSurfaceVariant = TextSecondaryDark,
        surfaceContainerLowest = PitchBlackBg,
        surfaceContainerLow = PitchBlackSurfaceChrome,
        surfaceContainer = MidnightCard,
        surfaceContainerHigh = MidnightElevated,
        surfaceContainerHighest = MidnightHighest,
        outline = TextMutedDark,
        outlineVariant = MidnightBorder
    ),
    lightColorScheme = lightColorScheme(
        primary = EmeraldLightPrimary,
        onPrimary = Color.White,
        primaryContainer = EmeraldLightContainer,
        onPrimaryContainer = Color(0xFF044F3B),
        secondary = CyanLightSecondary,
        onSecondary = Color.White,
        secondaryContainer = CyanLightContainer,
        onSecondaryContainer = Color(0xFF064C6E),
        tertiary = AmberLightTertiary,
        onTertiary = Color.White,
        tertiaryContainer = AmberLightContainer,
        onTertiaryContainer = Color(0xFF6B3C00),
        error = Color(0xFFD92B45),
        onError = Color.White,
        errorContainer = Color(0xFFFFE2E7),
        onErrorContainer = Color(0xFF750E20),
        background = AlabasterBg,
        onBackground = InkPrimary,
        surface = WhiteSurface,
        onSurface = InkPrimary,
        surfaceVariant = MistContainer,
        onSurfaceVariant = InkSecondary,
        surfaceContainerLowest = WhiteSurface,
        surfaceContainerLow = AlabasterBg,
        surfaceContainer = MistContainer,
        surfaceContainerHigh = SlateContainerHigh,
        surfaceContainerHighest = Color(0xFFCBD8E8),
        outline = Color(0xFF5D7694),
        outlineVariant = LightBorder
    ),
    shapes = Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(18.dp),
        extraLarge = RoundedCornerShape(24.dp)
    )
)

// =========================================================================
// DOOM EDITION — Obsidian Armor, Gunmetal, Emerald & Antique Gold
// =========================================================================
// Shared high-contrast dark-surface typography tokens (WCAG AA on #030405 / #101513 / #19201D)
val RegenerationPrimaryText = Color(0xFFF2F5F2)
val RegenerationSecondaryText = Color(0xFFAAB5AE)
val RegenerationMutedText = Color(0xFF7F8B84)
val RegenerationMetadataText = Color(0xFF929D96)
val RegenerationDisabledText = Color(0xFF66716B)

private val ImperialObsidianBg = Color(0xFF030405)
private val ImperialSecondaryBg = Color(0xFF080B0A)
private val ImperialElevatedSurface = Color(0xFF101513)
private val ImperialMetallicSurface = Color(0xFF19201D)
private val ImperialEmeraldPrimary = Color(0xFF00A878)
private val ImperialEmeraldLuminous = Color(0xFF19D6A0)
private val ImperialAntiqueGold = Color(0xFFB89A58)
private val ImperialGunmetal = Color(0xFF424B48)
private val ImperialTextPrimary = RegenerationPrimaryText
private val ImperialTextSecondary = RegenerationSecondaryText
private val ImperialTextMuted = RegenerationMutedText
private val ImperialCrimsonError = Color(0xFFB52C3D)

private val DrDoomSpec = EditionThemeSpec(
    edition = AppEditionTheme.DR_DOOM,
    backgroundVoid = ImperialObsidianBg,
    surfaceChrome = Color(0xF0080B0A),
    cardTop = ImperialElevatedSurface,
    cardBottom = ImperialSecondaryBg,
    cardElevatedTop = ImperialMetallicSurface,
    cardElevatedBottom = ImperialElevatedSurface,
    cardBorder = ImperialGunmetal,
    cardDivider = Color(0xFF232C28),
    primaryAccent = ImperialEmeraldPrimary,
    secondaryAccent = ImperialEmeraldLuminous,
    tertiaryAccent = ImperialAntiqueGold,
    dangerAccent = ImperialCrimsonError,
    navSelectedColor = ImperialEmeraldLuminous,
    bevelHighlightColor = ImperialAntiqueGold,
    metallicSurface = ImperialMetallicSurface,
    gunmetalBorder = ImperialGunmetal,
    isImperialArmorBackdrop = true,
    cardCornerRadius = 12.dp,
    nerveTierColorsArgb = intArrayOf(
        argbColorInt(205, 0, 128, 92),
        argbColorInt(175, 25, 110, 84),
        argbColorInt(145, 32, 68, 56),
        argbColorInt(115, 25, 42, 36),
        argbColorInt(90, 66, 75, 72)
    ),
    nerveNodeArgb = argbColorInt(165, 184, 154, 88),
    pulseTailColor = Color(0xFF006B4C),
    pulseBodyColor = ImperialEmeraldPrimary,
    pulseTipColor = ImperialEmeraldLuminous,
    darkColorScheme = darkColorScheme(
        primary = ImperialEmeraldPrimary,
        onPrimary = Color(0xFF021A13),
        primaryContainer = Color(0xFF062E22),
        onPrimaryContainer = Color(0xFFA7F3DA),
        secondary = ImperialEmeraldLuminous,
        onSecondary = Color(0xFF031C15),
        secondaryContainer = Color(0xFF0A2E25),
        onSecondaryContainer = Color(0xFFBEFFEA),
        tertiary = ImperialAntiqueGold,
        onTertiary = Color(0xFF1E1706),
        tertiaryContainer = Color(0xFF282112),
        onTertiaryContainer = Color(0xFFEBD9AA),
        error = ImperialCrimsonError,
        onError = Color(0xFFFAF2F3),
        errorContainer = Color(0xFF2E1015),
        onErrorContainer = Color(0xFFF7C7CE),
        background = ImperialObsidianBg,
        onBackground = ImperialTextPrimary,
        surface = ImperialSecondaryBg,
        onSurface = ImperialTextPrimary,
        surfaceVariant = ImperialMetallicSurface,
        onSurfaceVariant = ImperialTextSecondary,
        surfaceContainerLowest = ImperialObsidianBg,
        surfaceContainerLow = ImperialSecondaryBg,
        surfaceContainer = ImperialElevatedSurface,
        surfaceContainerHigh = ImperialMetallicSurface,
        surfaceContainerHighest = Color(0xFF232C28),
        outline = ImperialTextMuted,
        outlineVariant = ImperialGunmetal
    ),
    lightColorScheme = lightColorScheme(
        primary = Color(0xFF097A42),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD2FAE4),
        onPrimaryContainer = Color(0xFF034523),
        secondary = Color(0xFF0D7C6B),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFD5FAF3),
        onSecondaryContainer = Color(0xFF05473C),
        tertiary = Color(0xFF9B7108),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFF0C7),
        onTertiaryContainer = Color(0xFF593F00),
        error = Color(0xFFD1283C),
        onError = Color.White,
        errorContainer = Color(0xFFFFE0E5),
        onErrorContainer = Color(0xFF6B0B19),
        background = Color(0xFFF3F8F5),
        onBackground = Color(0xFF0B1912),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF0B1912),
        surfaceVariant = Color(0xFFE8F1EC),
        onSurfaceVariant = Color(0xFF3E574B),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF3F8F5),
        surfaceContainer = Color(0xFFE8F1EC),
        surfaceContainerHigh = Color(0xFFD6E5DD),
        surfaceContainerHighest = Color(0xFFC2D6CC),
        outline = Color(0xFF5A7567),
        outlineVariant = Color(0xFFBDD0C6)
    ),
    shapes = Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(10.dp),
        large = RoundedCornerShape(12.dp),
        extraLarge = RoundedCornerShape(18.dp)
    )
)

// =========================================================================
// CRIMSON PROTOCOL — Carbon Stealth & Tactical Crimson
// =========================================================================
private val CrimsonPrimary = Color(0xFFFF4B5C)
private val CrimsonSecondary = Color(0xFFF59E0B)
private val CrimsonTertiary = Color(0xFFFB7185)
private val CrimsonCard = Color(0xFF170D10)
private val CrimsonElevated = Color(0xFF211217)
private val CrimsonHighest = Color(0xFF2C181E)
private val CrimsonBorder = Color(0xFF42212A)

private val CrimsonProtocolSpec = EditionThemeSpec(
    edition = AppEditionTheme.CRIMSON_PROTOCOL,
    backgroundVoid = Color(0xFF000000),
    surfaceChrome = Color(0xD90A0507),
    cardTop = Color(0xFF1B0F13),
    cardBottom = Color(0xFF0B0608),
    cardElevatedTop = Color(0xFF24141A),
    cardElevatedBottom = Color(0xFF11090C),
    cardBorder = CrimsonBorder,
    cardDivider = Color(0xFF2E171D),
    primaryAccent = CrimsonPrimary,
    secondaryAccent = CrimsonSecondary,
    tertiaryAccent = CrimsonTertiary,
    dangerAccent = Color(0xFFFF334B),
    navSelectedColor = CrimsonPrimary,
    bevelHighlightColor = Color(0xFFB36672),
    metallicSurface = CrimsonElevated,
    gunmetalBorder = CrimsonBorder,
    isImperialArmorBackdrop = false,
    cardCornerRadius = 14.dp,
    nerveTierColorsArgb = intArrayOf(
        argbColorInt(205, 130, 18, 36),
        argbColorInt(180, 108, 14, 30),
        argbColorInt(155, 86, 11, 24),
        argbColorInt(125, 66, 8, 18),
        argbColorInt(95, 48, 6, 14)
    ),
    nerveNodeArgb = argbColorInt(155, 245, 158, 11),
    pulseTailColor = Color(0xFF8A1025),
    pulseBodyColor = Color(0xFFD92644),
    pulseTipColor = Color(0xFFFF8F9F),
    darkColorScheme = darkColorScheme(
        primary = CrimsonPrimary,
        onPrimary = Color(0xFF2E0308),
        primaryContainer = Color(0xFF421018),
        onPrimaryContainer = Color(0xFFFFC4CA),
        secondary = CrimsonSecondary,
        onSecondary = Color(0xFF2B1802),
        secondaryContainer = Color(0xFF382307),
        onSecondaryContainer = Color(0xFFFFDFAA),
        tertiary = CrimsonTertiary,
        onTertiary = Color(0xFF2E0710),
        tertiaryContainer = Color(0xFF3D111C),
        onTertiaryContainer = Color(0xFFFFC9D2),
        error = Color(0xFFFF334B),
        onError = Color(0xFF2F0409),
        errorContainer = RedContainerDark,
        onErrorContainer = RedOnContainerDark,
        background = Color(0xFF000000),
        onBackground = Color(0xFFFAF2F4),
        surface = Color(0xD90A0507),
        onSurface = Color(0xFFFAF2F4),
        surfaceVariant = CrimsonElevated,
        onSurfaceVariant = Color(0xFFB5969D),
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = Color(0xFF0B0608),
        surfaceContainer = CrimsonCard,
        surfaceContainerHigh = CrimsonElevated,
        surfaceContainerHighest = CrimsonHighest,
        outline = Color(0xFF7D5D65),
        outlineVariant = CrimsonBorder
    ),
    lightColorScheme = DefaultCoreSpec.lightColorScheme.copy(
        primary = Color(0xFFB81D33),
        secondary = Color(0xFFB86B00)
    ),
    shapes = Shapes(
        extraSmall = RoundedCornerShape(5.dp),
        small = RoundedCornerShape(9.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(14.dp),
        extraLarge = RoundedCornerShape(20.dp)
    )
)

// =========================================================================
// CYBER-GOLD SOVEREIGN — Luxury Obsidian & Champagne Gold
// =========================================================================
private val CyberGoldPrimary = Color(0xFFF5C451)
private val CyberGoldSecondary = Color(0xFF5CE1E6)
private val CyberGoldTertiary = Color(0xFFE5A93C)
private val CyberGoldCard = Color(0xFF16130C)
private val CyberGoldElevated = Color(0xFF201C12)
private val CyberGoldHighest = Color(0xFF2B2518)
private val CyberGoldBorder = Color(0xFF423721)

private val CyberGoldSpec = EditionThemeSpec(
    edition = AppEditionTheme.CYBER_GOLD,
    backgroundVoid = Color(0xFF000000),
    surfaceChrome = Color(0xD9090805),
    cardTop = Color(0xFF1A160E),
    cardBottom = Color(0xFF0B0905),
    cardElevatedTop = Color(0xFF241F13),
    cardElevatedBottom = Color(0xFF120F09),
    cardBorder = CyberGoldBorder,
    cardDivider = Color(0xFF2E2717),
    primaryAccent = CyberGoldPrimary,
    secondaryAccent = CyberGoldSecondary,
    tertiaryAccent = CyberGoldTertiary,
    dangerAccent = DangerRed,
    navSelectedColor = CyberGoldPrimary,
    bevelHighlightColor = Color(0xFFD1B36B),
    metallicSurface = CyberGoldElevated,
    gunmetalBorder = CyberGoldBorder,
    isImperialArmorBackdrop = false,
    cardCornerRadius = 16.dp,
    nerveTierColorsArgb = intArrayOf(
        argbColorInt(192, 128, 96, 26),
        argbColorInt(170, 106, 79, 21),
        argbColorInt(145, 84, 63, 17),
        argbColorInt(118, 64, 48, 13),
        argbColorInt(90, 46, 34, 9)
    ),
    nerveNodeArgb = argbColorInt(150, 92, 225, 230),
    pulseTailColor = Color(0xFF8C6919),
    pulseBodyColor = CyberGoldPrimary,
    pulseTipColor = Color(0xFFFFF0B8),
    darkColorScheme = darkColorScheme(
        primary = CyberGoldPrimary,
        onPrimary = Color(0xFF261C03),
        primaryContainer = Color(0xFF3A2D0B),
        onPrimaryContainer = Color(0xFFFFEAB5),
        secondary = CyberGoldSecondary,
        onSecondary = Color(0xFF042224),
        secondaryContainer = Color(0xFF0C3438),
        onSecondaryContainer = Color(0xFFC2FAFC),
        tertiary = CyberGoldTertiary,
        onTertiary = Color(0xFF261903),
        tertiaryContainer = Color(0xFF382608),
        onTertiaryContainer = Color(0xFFFFE3AE),
        error = DangerRed,
        onError = Color(0xFF2F050D),
        errorContainer = RedContainerDark,
        onErrorContainer = RedOnContainerDark,
        background = Color(0xFF000000),
        onBackground = Color(0xFFFAF6EC),
        surface = Color(0xD9090805),
        onSurface = Color(0xFFFAF6EC),
        surfaceVariant = CyberGoldElevated,
        onSurfaceVariant = Color(0xFFB3A78E),
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = Color(0xFF0A0906),
        surfaceContainer = CyberGoldCard,
        surfaceContainerHigh = CyberGoldElevated,
        surfaceContainerHighest = CyberGoldHighest,
        outline = Color(0xFF7D7158),
        outlineVariant = CyberGoldBorder
    ),
    lightColorScheme = DefaultCoreSpec.lightColorScheme.copy(
        primary = Color(0xFF9E7006),
        secondary = Color(0xFF087B82)
    ),
    shapes = DefaultCoreSpec.shapes
)

// =========================================================================
// QUANTUM VIOLET — Deep-Space Obsidian & Ultraviolet Pulse
// =========================================================================
private val QuantumPrimary = Color(0xFFA855F7)
private val QuantumSecondary = Color(0xFF2DD4BF)
private val QuantumTertiary = Color(0xFFF472B6)
private val QuantumCard = Color(0xFF120E20)
private val QuantumElevated = Color(0xFF1A142D)
private val QuantumHighest = Color(0xFF241C3D)
private val QuantumBorder = Color(0xFF332654)

private val QuantumVioletSpec = EditionThemeSpec(
    edition = AppEditionTheme.QUANTUM_VIOLET,
    backgroundVoid = Color(0xFF000000),
    surfaceChrome = Color(0xD907050D),
    cardTop = Color(0xFF161127),
    cardBottom = Color(0xFF090711),
    cardElevatedTop = Color(0xFF1F1736),
    cardElevatedBottom = Color(0xFF0E0B1A),
    cardBorder = QuantumBorder,
    cardDivider = Color(0xFF261C40),
    primaryAccent = QuantumPrimary,
    secondaryAccent = QuantumSecondary,
    tertiaryAccent = QuantumTertiary,
    dangerAccent = DangerRed,
    navSelectedColor = QuantumPrimary,
    bevelHighlightColor = Color(0xFF9B7CE8),
    metallicSurface = QuantumElevated,
    gunmetalBorder = QuantumBorder,
    isImperialArmorBackdrop = false,
    cardCornerRadius = 18.dp,
    nerveTierColorsArgb = intArrayOf(
        argbColorInt(195, 92, 42, 148),
        argbColorInt(172, 76, 35, 124),
        argbColorInt(148, 60, 27, 98),
        argbColorInt(120, 45, 21, 74),
        argbColorInt(90, 32, 15, 54)
    ),
    nerveNodeArgb = argbColorInt(150, 45, 212, 191),
    pulseTailColor = Color(0xFF5D219E),
    pulseBodyColor = QuantumPrimary,
    pulseTipColor = Color(0xFFE3C2FF),
    darkColorScheme = darkColorScheme(
        primary = QuantumPrimary,
        onPrimary = Color(0xFF22053D),
        primaryContainer = Color(0xFF341454),
        onPrimaryContainer = Color(0xFFEBD1FF),
        secondary = QuantumSecondary,
        onSecondary = Color(0xFF03211E),
        secondaryContainer = Color(0xFF0B3530),
        onSecondaryContainer = Color(0xFFB5FFF4),
        tertiary = QuantumTertiary,
        onTertiary = Color(0xFF2E071D),
        tertiaryContainer = Color(0xFF42112B),
        onTertiaryContainer = Color(0xFFFFCEE7),
        error = DangerRed,
        onError = Color(0xFF2F050D),
        errorContainer = RedContainerDark,
        onErrorContainer = RedOnContainerDark,
        background = Color(0xFF000000),
        onBackground = Color(0xFFF5F1FF),
        surface = Color(0xD907050D),
        onSurface = Color(0xFFF5F1FF),
        surfaceVariant = QuantumElevated,
        onSurfaceVariant = Color(0xFFA89CC4),
        surfaceContainerLowest = Color(0xFF000000),
        surfaceContainerLow = Color(0xFF08060F),
        surfaceContainer = QuantumCard,
        surfaceContainerHigh = QuantumElevated,
        surfaceContainerHighest = QuantumHighest,
        outline = Color(0xFF6E618C),
        outlineVariant = QuantumBorder
    ),
    lightColorScheme = DefaultCoreSpec.lightColorScheme.copy(
        primary = Color(0xFF7E22CE),
        secondary = Color(0xFF0D9488)
    ),
    shapes = DefaultCoreSpec.shapes
)

fun editionSpecFor(edition: AppEditionTheme): EditionThemeSpec = when (edition) {
    AppEditionTheme.REGENERATION_CORE -> DefaultCoreSpec
    AppEditionTheme.DR_DOOM -> DrDoomSpec
    AppEditionTheme.CRIMSON_PROTOCOL -> CrimsonProtocolSpec
    AppEditionTheme.CYBER_GOLD -> CyberGoldSpec
    AppEditionTheme.QUANTUM_VIOLET -> QuantumVioletSpec
}

val LocalEditionTheme = staticCompositionLocalOf<EditionThemeSpec> { DefaultCoreSpec }

private fun argbColorInt(alpha: Int, red: Int, green: Int, blue: Int): Int =
    ((alpha and 0xFF) shl 24) or
        ((red and 0xFF) shl 16) or
        ((green and 0xFF) shl 8) or
        (blue and 0xFF)
