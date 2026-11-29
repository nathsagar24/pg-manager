package com.pgmanager.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.pgmanager.app.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Calm Sage palette
val Brand = Color(0xFF3D6B5A)
val BrandDark = Color(0xFF2C5244)
val BrandSoft = Color(0xFFDDE8E1)
val Amber = Color(0xFFF3EFE4)     // sand: used for the button on the sage due card
val AmberSoft = Color(0xFFF4EBDD)
val AmberInk = Color(0xFF8A6A2E)
val Bg = Color(0xFFF5F6F2)
val Ink = Color(0xFF1F2A25)
val Muted = Color(0xFF66726B)
val Line = Color(0xFFE6E9E3)
val Good = Color(0xFF2F6B4F)
val GoodSoft = Color(0xFFDDEDE3)
val Bad = Color(0xFFA04A3A)
val BadSoft = Color(0xFFF6E4E0)
val Info = Color(0xFF3E6488)
val InfoSoft = Color(0xFFE3ECF4)
val Plum = Color(0xFF6A5690)
val PlumSoft = Color(0xFFECE8F3)
val Track = Color(0xFFE4EAE5)

private val colors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = BrandSoft,
    onPrimaryContainer = BrandDark,
    secondary = Amber,
    onSecondary = Ink,
    secondaryContainer = AmberSoft,
    onSecondaryContainer = AmberInk,
    background = Bg,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEEF0EB),
    onSurfaceVariant = Muted,
    surfaceContainer = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainerHigh = Color(0xFFF0F2EE),
    surfaceContainerHighest = Color(0xFFE9ECE7),
    outline = Color(0xFFC9CFC9),
    outlineVariant = Line,
    error = Bad,
)

private fun jakarta(w: Int) = Font(R.font.plus_jakarta, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Jakarta = FontFamily(jakarta(400), jakarta(500), jakarta(600), jakarta(700), jakarta(800))

private val base = Typography()
private fun TextStyle.j() = copy(fontFamily = Jakarta)
private val type = Typography(
    displaySmall = base.displaySmall.j(),
    headlineLarge = base.headlineLarge.j(),
    headlineMedium = base.headlineMedium.j().copy(fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = (-0.3).sp),
    headlineSmall = base.headlineSmall.j().copy(fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.2).sp),
    titleLarge = base.titleLarge.j().copy(fontWeight = FontWeight.Bold, fontSize = 21.sp, letterSpacing = (-0.2).sp),
    titleMedium = base.titleMedium.j().copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    titleSmall = base.titleSmall.j().copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    bodyLarge = base.bodyLarge.j(),
    bodyMedium = base.bodyMedium.j().copy(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = base.bodySmall.j().copy(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = base.labelLarge.j().copy(fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.j().copy(fontWeight = FontWeight.Medium),
    labelSmall = base.labelSmall.j(),
)

val Amount = TextStyle(fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = 34.sp, letterSpacing = (-1).sp)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = colors,
        typography = type,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(24.dp),
        ),
        content = content,
    )
}
