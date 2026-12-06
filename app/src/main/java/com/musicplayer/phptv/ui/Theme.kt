package com.musicplayer.phptv.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

enum class TvAppTheme(
    val id: String,
    val label: String,
    val description: String,
    val background: Color,
    val railBackground: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val cardBorder: Color,
    val primaryAccent: Color,
    val primaryDark: Color,
    val secondaryAccent: Color,
    val tertiaryAccent: Color,
    val dangerAccent: Color,
    val warmAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color
) {
    OCEAN_CYAN(
        id = "ocean_cyan",
        label = "Oceano Neon",
        description = "Azul noturno com destaque ciano e violeta",
        background = Color(0xFF060A13),
        railBackground = Color(0xFF080E1B),
        surface = Color(0xFF0C1425),
        surfaceElevated = Color(0xFF131E36),
        cardBorder = Color(0xFF1E2D4A),
        primaryAccent = Color(0xFF38BDF8),
        primaryDark = Color(0xFF0284C7),
        secondaryAccent = Color(0xFF8B5CF6),
        tertiaryAccent = Color(0xFF10B981),
        dangerAccent = Color(0xFFF43F5E),
        warmAccent = Color(0xFFF59E0B),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFF94A3B8),
        textMuted = Color(0xFF64748B)
    ),
    CRIMSON_CINEMA(
        id = "crimson_cinema",
        label = "Cinema Vermelho",
        description = "Preto cinema com vermelho vibrante",
        background = Color(0xFF090608),
        railBackground = Color(0xFF11090C),
        surface = Color(0xFF170D11),
        surfaceElevated = Color(0xFF241319),
        cardBorder = Color(0xFF3F1D27),
        primaryAccent = Color(0xFFEF4444),
        primaryDark = Color(0xFFB91C1C),
        secondaryAccent = Color(0xFFFB7185),
        tertiaryAccent = Color(0xFFF59E0B),
        dangerAccent = Color(0xFFF43F5E),
        warmAccent = Color(0xFFFBBF24),
        textPrimary = Color(0xFFFFF7F8),
        textSecondary = Color(0xFFD1A3AC),
        textMuted = Color(0xFF8C626C)
    ),
    EMERALD_HIFI(
        id = "emerald_hifi",
        label = "Esmeralda Hi-Fi",
        description = "Grafite escuro com verde esmeralda",
        background = Color(0xFF050B09),
        railBackground = Color(0xFF08120E),
        surface = Color(0xFF0D1B15),
        surfaceElevated = Color(0xFF13281F),
        cardBorder = Color(0xFF1E3F31),
        primaryAccent = Color(0xFF10B981),
        primaryDark = Color(0xFF047857),
        secondaryAccent = Color(0xFF34D399),
        tertiaryAccent = Color(0xFF2DD4BF),
        dangerAccent = Color(0xFFF43F5E),
        warmAccent = Color(0xFFA3E635),
        textPrimary = Color(0xFFF2FBF7),
        textSecondary = Color(0xFF94BFA9),
        textMuted = Color(0xFF5D8572)
    ),
    VIOLET_GALAXY(
        id = "violet_galaxy",
        label = "Roxo Galáxia",
        description = "Índigo espacial com violeta e magenta",
        background = Color(0xFF080613),
        railBackground = Color(0xFF0E0921),
        surface = Color(0xFF140E2C),
        surfaceElevated = Color(0xFF1E1540),
        cardBorder = Color(0xFF342466),
        primaryAccent = Color(0xFFA855F7),
        primaryDark = Color(0xFF7E22CE),
        secondaryAccent = Color(0xFFEC4899),
        tertiaryAccent = Color(0xFF38BDF8),
        dangerAccent = Color(0xFFFB7185),
        warmAccent = Color(0xFFC084FC),
        textPrimary = Color(0xFFFAF5FF),
        textSecondary = Color(0xFFBBA8DC),
        textMuted = Color(0xFF7B68A1)
    ),
    AMBER_VINYL(
        id = "amber_vinyl",
        label = "Dourado Vinil",
        description = "Ônix quente com âmbar dourado retrô",
        background = Color(0xFF0C0905),
        railBackground = Color(0xFF140F08),
        surface = Color(0xFF1C150C),
        surfaceElevated = Color(0xFF291F12),
        cardBorder = Color(0xFF47361E),
        primaryAccent = Color(0xFFF59E0B),
        primaryDark = Color(0xFFB45309),
        secondaryAccent = Color(0xFFFB923C),
        tertiaryAccent = Color(0xFFFDE047),
        dangerAccent = Color(0xFFF43F5E),
        warmAccent = Color(0xFFFBBF24),
        textPrimary = Color(0xFFFFFBEB),
        textSecondary = Color(0xFFD6BE96),
        textMuted = Color(0xFF947B56)
    ),
    OLED_PURE(
        id = "oled_pure",
        label = "Preto Puro OLED",
        description = "Preto absoluto com azul elétrico de alto contraste",
        background = Color(0xFF000000),
        railBackground = Color(0xFF05070B),
        surface = Color(0xFF0B0E14),
        surfaceElevated = Color(0xFF131924),
        cardBorder = Color(0xFF232F42),
        primaryAccent = Color(0xFF60A5FA),
        primaryDark = Color(0xFF2563EB),
        secondaryAccent = Color(0xFF22D3EE),
        tertiaryAccent = Color(0xFF34D399),
        dangerAccent = Color(0xFFF87171),
        warmAccent = Color(0xFFFBBF24),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFA1B0C7),
        textMuted = Color(0xFF6B7B93)
    );

    companion object {
        fun fromId(id: String?): TvAppTheme =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: OCEAN_CYAN
    }
}

object TvColors {
    var activeTheme by mutableStateOf(TvAppTheme.OCEAN_CYAN)
    var Background by mutableStateOf(TvAppTheme.OCEAN_CYAN.background)
    var RailBackground by mutableStateOf(TvAppTheme.OCEAN_CYAN.railBackground)
    var Surface by mutableStateOf(TvAppTheme.OCEAN_CYAN.surface)
    var SurfaceElevated by mutableStateOf(TvAppTheme.OCEAN_CYAN.surfaceElevated)
    var CardBorder by mutableStateOf(TvAppTheme.OCEAN_CYAN.cardBorder)
    var Cyan by mutableStateOf(TvAppTheme.OCEAN_CYAN.primaryAccent)
    var CyanDark by mutableStateOf(TvAppTheme.OCEAN_CYAN.primaryDark)
    var Violet by mutableStateOf(TvAppTheme.OCEAN_CYAN.secondaryAccent)
    var Emerald by mutableStateOf(TvAppTheme.OCEAN_CYAN.tertiaryAccent)
    var Rose by mutableStateOf(TvAppTheme.OCEAN_CYAN.dangerAccent)
    var Amber by mutableStateOf(TvAppTheme.OCEAN_CYAN.warmAccent)
    var TextPrimary by mutableStateOf(TvAppTheme.OCEAN_CYAN.textPrimary)
    var TextSecondary by mutableStateOf(TvAppTheme.OCEAN_CYAN.textSecondary)
    var TextMuted by mutableStateOf(TvAppTheme.OCEAN_CYAN.textMuted)

    fun applyTheme(theme: TvAppTheme) {
        activeTheme = theme
        Background = theme.background
        RailBackground = theme.railBackground
        Surface = theme.surface
        SurfaceElevated = theme.surfaceElevated
        CardBorder = theme.cardBorder
        Cyan = theme.primaryAccent
        CyanDark = theme.primaryDark
        Violet = theme.secondaryAccent
        Emerald = theme.tertiaryAccent
        Rose = theme.dangerAccent
        Amber = theme.warmAccent
        TextPrimary = theme.textPrimary
        TextSecondary = theme.textSecondary
        TextMuted = theme.textMuted
    }
}

@Composable
fun PhPlayerTvTheme(
    theme: TvAppTheme = TvColors.activeTheme,
    content: @Composable () -> Unit
) {
    SideEffect {
        if (TvColors.activeTheme != theme) {
            TvColors.applyTheme(theme)
        }
    }
    val colorScheme = darkColorScheme(
        primary = TvColors.Cyan,
        secondary = TvColors.Violet,
        tertiary = TvColors.Emerald,
        background = TvColors.Background,
        surface = TvColors.Surface,
        surfaceVariant = TvColors.SurfaceElevated,
        onPrimary = Color(0xFF03111F),
        onSecondary = Color.White,
        onBackground = TvColors.TextPrimary,
        onSurface = TvColors.TextPrimary,
        onSurfaceVariant = TvColors.TextSecondary,
        error = TvColors.Rose
    )
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
