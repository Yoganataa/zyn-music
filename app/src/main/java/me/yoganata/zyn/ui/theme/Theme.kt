package me.yoganata.zyn.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.yoganata.zyn.data.local.ArtistPageLayout
import me.yoganata.zyn.data.local.CoverQuality

/**
 * Zyn palette from the "Zyn Music Redesign": near-black background, warm gray
 * cards, and lavender accent. Dark colors are kept so OLED devices stay
 * power-efficient.
 */
object AppColors {
    val Background = Color(0xFF0F0F12)
    val Surface = Color(0xFF1B1B21)
    val SurfaceElevated = Color(0xFF1E1A26)
    val SurfaceVariant = Color(0xFF2A2A32)
    val SurfaceStrong = Color(0xFF3B3352)
    val Primary = Color(0xFFC9B8FF)
    val OnPrimary = Color(0xFF1A1530)
    val OnBackground = Color(0xFFF5F4F8)
    val OnSurfaceVariant = Color(0xFFABAAB7)
    val Outline = Color(0xFF34343D)
    val Error = Color(0xFFFF8A80)
}

private val DarkColors = darkColorScheme(
    primary = AppColors.Primary,
    onPrimary = AppColors.OnPrimary,
    primaryContainer = AppColors.SurfaceStrong,
    onPrimaryContainer = AppColors.Primary,
    secondary = AppColors.Primary,
    onSecondary = AppColors.OnPrimary,
    secondaryContainer = AppColors.SurfaceStrong,
    onSecondaryContainer = AppColors.Primary,
    background = AppColors.Background,
    onBackground = AppColors.OnBackground,
    surface = AppColors.Surface,
    onSurface = AppColors.OnBackground,
    surfaceVariant = AppColors.SurfaceVariant,
    onSurfaceVariant = AppColors.OnSurfaceVariant,
    outline = AppColors.Outline,
    error = AppColors.Error,
    onError = AppColors.OnPrimary
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.9).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.8).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.6).sp
    ),
    titleLarge = TextStyle(
        fontSize = 21.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** Lite mode lowers the image decode size and disables heavy animations. */
val LocalLiteMode = staticCompositionLocalOf { false }

/** Artist page header treatment, read by the remote artist page. */
val LocalArtistPageLayout = staticCompositionLocalOf { ArtistPageLayout.BANNER }

/** Cover quality used by [me.yoganata.zyn.ui.components.SongThumbnail]. */
val LocalCoverQuality = staticCompositionLocalOf { CoverQuality.MEDIUM }

/**
 * Zyn theme. On Android 12+ the accent colors (primary/secondary) can follow the
 * wallpaper through Material You, while the near-black background and cards stay
 * so Zyn's identity and cover contrast do not change.
 */
@Composable
fun AppTheme(
    dynamicColorEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colors = if (dynamicColorEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dynamic = dynamicDarkColorScheme(context)
        DarkColors.copy(
            primary = dynamic.primary,
            onPrimary = dynamic.onPrimary,
            primaryContainer = AppColors.SurfaceStrong,
            onPrimaryContainer = dynamic.primary,
            secondary = dynamic.primary,
            onSecondary = dynamic.onPrimary,
            secondaryContainer = AppColors.SurfaceStrong,
            onSecondaryContainer = dynamic.primary,
            tertiary = dynamic.tertiary,
            onTertiary = dynamic.onTertiary,
            surfaceTint = dynamic.primary,
            inversePrimary = dynamic.inversePrimary
        )
    } else {
        DarkColors
    }
    MaterialTheme(
        colorScheme = colors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
