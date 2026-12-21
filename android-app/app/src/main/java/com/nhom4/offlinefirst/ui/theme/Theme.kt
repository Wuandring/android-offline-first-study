package com.nhom4.offlinefirst.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object BlueprintColors {
    val Canvas = Color(0xFFF8FAFC)
    val Surface = Color(0xFFFFFFFF)
    val Border = Color(0xFFE2E8F0)
    val Ink = Color(0xFF0F172A)
    val Muted = Color(0xFF475569)
    val Teal = Color(0xFF0F766E)
    val TealSoft = Color(0xFFCCFBF1)
    val SyncedGreen = Color(0xFF059669)
    val SyncedGreenSoft = Color(0xFFD1FAE5)
    val PendingAmber = Color(0xFFD97706)
    val PendingAmberSoft = Color(0xFFFEF3C7)
    val ConflictRed = Color(0xFFDC2626)
    val ConflictRedSoft = Color(0xFFFEE2E2)
    val OfflineBlue = Color(0xFF2563EB)
    val OfflineBlueSoft = Color(0xFFDBEAFE)
}

private val LightColors = lightColorScheme(
    primary = BlueprintColors.Teal,
    onPrimary = Color.White,
    primaryContainer = BlueprintColors.TealSoft,
    onPrimaryContainer = BlueprintColors.Teal,
    secondary = BlueprintColors.OfflineBlue,
    secondaryContainer = BlueprintColors.TealSoft,
    onSecondaryContainer = BlueprintColors.Teal,
    background = BlueprintColors.Canvas,
    onBackground = BlueprintColors.Ink,
    surface = BlueprintColors.Surface,
    onSurface = BlueprintColors.Ink,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = BlueprintColors.Muted,
    inverseSurface = BlueprintColors.Ink,
    inverseOnSurface = Color.White,
    outline = BlueprintColors.Border,
    error = BlueprintColors.ConflictRed,
)

private val AppTypography = Typography(
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun OfflineFirstTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = AppTypography,
        content = content,
    )
}
