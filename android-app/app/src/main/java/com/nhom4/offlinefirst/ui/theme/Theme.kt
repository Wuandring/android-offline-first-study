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
    val Canvas = Color(0xFFF5F6FC)
    val Surface = Color(0xFFFFFFFF)
    val Border = Color(0xFFDFE3F1)
    val Ink = Color(0xFF19213D)
    val Muted = Color(0xFF576382)
    val Indigo = Color(0xFF4F46D9)
    val IndigoSoft = Color(0xFFEAE9FF)
    val SyncedGreen = Color(0xFF04745B)
    val SyncedGreenSoft = Color(0xFFDDF8EE)
    val PendingAmber = Color(0xFF975005)
    val PendingAmberSoft = Color(0xFFFFF1CF)
    val ConflictRed = Color(0xFFBE244D)
    val ConflictRedSoft = Color(0xFFFFE7EF)
    val OfflineBlue = Color(0xFF465473)
    val OfflineBlueSoft = Color(0xFFE3E8F3)
}

private val LightColors = lightColorScheme(
    primary = BlueprintColors.Indigo,
    onPrimary = Color.White,
    primaryContainer = BlueprintColors.IndigoSoft,
    onPrimaryContainer = BlueprintColors.Indigo,
    secondary = BlueprintColors.OfflineBlue,
    secondaryContainer = BlueprintColors.IndigoSoft,
    onSecondaryContainer = BlueprintColors.Indigo,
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
