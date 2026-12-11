package com.shakilnwz.wallet.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import com.shakilnwz.wallet.R
import com.shakilnwz.wallet.data.prefs.ThemeMode
import com.shakilnwz.wallet.data.prefs.UserPrefs

@Immutable
data class WalletFinanceColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val transfer: Color,
    val transferContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val categoryPalette: List<Color>
)

private val DarkFinanceColors = WalletFinanceColors(
    income = Color(0xFF10B981),
    incomeContainer = Color(0x2810B981),
    expense = Color(0xFFF43F5E),
    expenseContainer = Color(0x28F43F5E),
    transfer = Color(0xFF818CF8),
    transferContainer = Color(0x286366F1),
    warning = Color(0xFFF59E0B),
    warningContainer = Color(0x28F59E0B),
    categoryPalette = listOf(
        Color(0xFFF43F5E), // Rose
        Color(0xFF3B82F6), // Blue
        Color(0xFFF59E0B), // Amber
        Color(0xFF8B5CF6), // Violet
        Color(0xFF06B6D4), // Cyan
        Color(0xFFEC4899), // Pink
        Color(0xFF14B8A6)  // Teal
    )
)

private val LightFinanceColors = WalletFinanceColors(
    income = Color(0xFF059669),
    incomeContainer = Color(0x1F059669),
    expense = Color(0xFFE11D48),
    expenseContainer = Color(0x1FE11D48),
    transfer = Color(0xFF4F46E5),
    transferContainer = Color(0x1F4F46E5),
    warning = Color(0xFFD97706),
    warningContainer = Color(0x1FD97706),
    categoryPalette = listOf(
        Color(0xFFE11D48), // Rose
        Color(0xFF2563EB), // Blue
        Color(0xFFD97706), // Amber
        Color(0xFF7C3AED), // Violet
        Color(0xFF0891B2), // Cyan
        Color(0xFFDB2777), // Pink
        Color(0xFF0D9488)  // Teal
    )
)

val LocalWalletFinanceColors = staticCompositionLocalOf { DarkFinanceColors }

object WalletThemeExtras {
    val financeColors: WalletFinanceColors
        @Composable get() = LocalWalletFinanceColors.current
}

val TabularNumericStyle = TextStyle(fontFeatureSettings = "tnum")

val WalletFontFamily = FontFamily(
    Font(DeviceFontFamilyName("sans-serif"), weight = FontWeight.Normal),
    Font(DeviceFontFamilyName("sans-serif"), weight = FontWeight.Medium),
    Font(DeviceFontFamilyName("sans-serif"), weight = FontWeight.SemiBold),
    Font(DeviceFontFamilyName("sans-serif"), weight = FontWeight.Bold),
    Font(R.font.noto_sans_bengali_regular, weight = FontWeight.Normal)
)

private val BaseTypography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.copy(fontFamily = WalletFontFamily),
        displayMedium = base.displayMedium.copy(fontFamily = WalletFontFamily),
        displaySmall = base.displaySmall.copy(fontFamily = WalletFontFamily),
        headlineLarge = base.headlineLarge.copy(fontFamily = WalletFontFamily),
        headlineMedium = base.headlineMedium.copy(fontFamily = WalletFontFamily),
        headlineSmall = base.headlineSmall.copy(fontFamily = WalletFontFamily),
        titleLarge = base.titleLarge.copy(fontFamily = WalletFontFamily),
        titleMedium = base.titleMedium.copy(fontFamily = WalletFontFamily),
        titleSmall = base.titleSmall.copy(fontFamily = WalletFontFamily),
        bodyLarge = base.bodyLarge.copy(fontFamily = WalletFontFamily),
        bodyMedium = base.bodyMedium.copy(fontFamily = WalletFontFamily),
        bodySmall = base.bodySmall.copy(fontFamily = WalletFontFamily),
        labelLarge = base.labelLarge.copy(fontFamily = WalletFontFamily),
        labelMedium = base.labelMedium.copy(fontFamily = WalletFontFamily),
        labelSmall = base.labelSmall.copy(fontFamily = WalletFontFamily)
    )
}

private val BrandDarkColorScheme = darkColorScheme(
    primary = Color(0xFF3B82F6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF10B981),
    onSecondary = Color(0xFF002116),
    secondaryContainer = Color(0xFF064E3B),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = Color(0xFF818CF8),
    onTertiary = Color(0xFF1E1B4B),
    background = Color(0xFF0F1117),
    onBackground = Color(0xFFF4F4F5),
    surface = Color(0xFF151822),
    onSurface = Color(0xFFF4F4F5),
    surfaceVariant = Color(0xFF1E2230),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF3F4458),
    outlineVariant = Color(0xFF262A3B),
    error = Color(0xFFF43F5E),
    onError = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFF0B0C11),
    surfaceContainerLow = Color(0xFF131620),
    surfaceContainer = Color(0xFF171B26),
    surfaceContainerHigh = Color(0xFF1E2332),
    surfaceContainerHighest = Color(0xFF262C3E)
)

private val BrandLightColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF059669),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = Color(0xFF4F46E5),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFE11D48),
    onError = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFCBD5E1)
)

private fun ColorScheme.withOledBlackSurface(): ColorScheme = copy(
    background = Color(0xFF090A0F),
    surface = Color(0xFF090A0F),
    surfaceContainerLowest = Color(0xFF06070B),
    surfaceContainerLow = Color(0xFF10121A),
    surfaceContainer = Color(0xFF12141C),
    surfaceContainerHigh = Color(0xFF1A1D29),
    surfaceContainerHighest = Color(0xFF222636),
    outlineVariant = Color(0xFF262A3B)
)

@Composable
fun WalletTheme(
    userPrefs: UserPrefs,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (userPrefs.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    var colorScheme = if (userPrefs.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (isDark) BrandDarkColorScheme else BrandLightColorScheme
    }

    if (isDark && userPrefs.oledDark) {
        colorScheme = colorScheme.withOledBlackSurface()
    }

    val financeColors = if (isDark) DarkFinanceColors else LightFinanceColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity()
            if (activity != null) {
                val controller = WindowCompat.getInsetsController(activity.window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalWalletFinanceColors provides financeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BaseTypography,
            content = content
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
