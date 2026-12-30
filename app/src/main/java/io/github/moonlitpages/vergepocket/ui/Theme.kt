package io.github.moonlitpages.vergepocket.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF096B57),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC1F2E3),
    onPrimaryContainer = Color(0xFF00201A),
    secondary = Color(0xFF99521F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDCC4),
    onSecondaryContainer = Color(0xFF341100),
    tertiary = Color(0xFF3E5F90),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD5E3FF),
    onTertiaryContainer = Color(0xFF001C3A),
    background = Color(0xFFF7F3E8),
    onBackground = Color(0xFF1C1C18),
    surface = Color(0xFFFFFDF7),
    onSurface = Color(0xFF1C1C18),
    surfaceVariant = Color(0xFFE7E2D5),
    onSurfaceVariant = Color(0xFF49473F),
    outline = Color(0xFF7A776E),
    outlineVariant = Color(0xFFCBC6B9),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF8F0),
    surfaceContainer = Color(0xFFF2EEE3),
    surfaceContainerHigh = Color(0xFFECE8DD),
    surfaceContainerHighest = Color(0xFFE6E2D7),
    surfaceTint = Color(0xFF096B57),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF84D5BE),
    onPrimary = Color(0xFF00382B),
    primaryContainer = Color(0xFF005141),
    onPrimaryContainer = Color(0xFFA0F2DA),
    secondary = Color(0xFFFFB783),
    onSecondary = Color(0xFF552000),
    secondaryContainer = Color(0xFF773700),
    onSecondaryContainer = Color(0xFFFFDCC4),
    tertiary = Color(0xFFA8C7FA),
    onTertiary = Color(0xFF0A305F),
    tertiaryContainer = Color(0xFF264777),
    onTertiaryContainer = Color(0xFFD5E3FF),
    background = Color(0xFF101410),
    onBackground = Color(0xFFE4E3DB),
    surface = Color(0xFF141915),
    onSurface = Color(0xFFE4E3DB),
    surfaceVariant = Color(0xFF3B403A),
    onSurfaceVariant = Color(0xFFC1C8BF),
    outline = Color(0xFF8B938A),
    outlineVariant = Color(0xFF434A43),
    surfaceContainerLowest = Color(0xFF0B0F0C),
    surfaceContainerLow = Color(0xFF181D19),
    surfaceContainer = Color(0xFF1C211D),
    surfaceContainerHigh = Color(0xFF272C27),
    surfaceContainerHighest = Color(0xFF323732),
    surfaceTint = Color(0xFF84D5BE),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val VergeTypography = Typography().let { base ->
    base.copy(
        displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp),
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 28.sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
        bodyLarge = base.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 21.sp),
        bodySmall = base.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
        labelMedium = base.labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 12.sp),
        labelSmall = base.labelSmall.copy(fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.4.sp),
    )
}

private val VergeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun VergePocketTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = VergeTypography,
        shapes = VergeShapes,
        content = content,
    )
}
