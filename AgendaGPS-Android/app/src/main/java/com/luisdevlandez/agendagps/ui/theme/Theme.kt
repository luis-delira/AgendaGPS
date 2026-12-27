package com.luisdevlandez.agendagps.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Sistema de diseño rosa, dorado y blanco. Mismos valores que Theme.swift en iOS. */
object Girly {
    val Pink = Color(0xFFF06394)
    val LightPink = Color(0xFFFABFD4)
    val Blush = Color(0xFFFCF0F5)
    val DeepRose = Color(0xFFC73870)
    val Gold = Color(0xFFD4AD52)
    val LightGold = Color(0xFFF0D999)
    val SoftText = Color(0xFF8C6B7A)
    val Danger = Color(0xFFD32F2F)
    val WhatsApp = Color(0xFF34C759)
    val Confirmed = Color(0xFF1E8E3E)
    val Warning = Color(0xFFB45309)

    // El último tono es el rosa claro al 25 % sobre blanco, ya mezclado para que sea opaco
    val Background = Brush.verticalGradient(listOf(Blush, Color.White, Color(0xFFFEEFF4)))
    val PinkGradient = Brush.linearGradient(listOf(Color(0xFFF78FB8), Pink))
    val GoldGradient = Brush.horizontalGradient(listOf(LightGold, Gold))
    val GlamGradient = Brush.linearGradient(listOf(Pink, Color(0xFFE6739E), Gold.copy(alpha = 0.85f)))
}

/** Tarjeta blanca con borde dorado y sombra rosa. */
fun Modifier.girlyCard(corner: Dp = 20.dp): Modifier {
    val shape = RoundedCornerShape(corner)
    return shadow(6.dp, shape, ambientColor = Girly.Pink.copy(alpha = 0.5f), spotColor = Girly.Pink.copy(alpha = 0.5f))
        .background(Color.White, shape)
        .border(1.dp, Girly.GoldGradient, shape)
        .clip(shape)
}

/** La app siempre usa el aspecto claro, como en iOS. */
@Composable
fun AgendaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Girly.Pink,
            onPrimary = Color.White,
            primaryContainer = Girly.LightPink,
            onPrimaryContainer = Girly.DeepRose,
            secondary = Girly.DeepRose,
            onSecondary = Color.White,
            secondaryContainer = Girly.Blush,
            onSecondaryContainer = Girly.DeepRose,
            tertiary = Girly.Gold,
            tertiaryContainer = Girly.LightGold,
            onTertiaryContainer = Girly.DeepRose,
            background = Girly.Blush,
            onBackground = Color(0xFF2B1D23),
            surface = Color.White,
            onSurface = Color(0xFF2B1D23),
            surfaceVariant = Girly.Blush,
            onSurfaceVariant = Girly.SoftText,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color.White,
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White,
            surfaceContainerHighest = Girly.Blush,
            outline = Girly.LightPink,
            outlineVariant = Girly.LightPink.copy(alpha = 0.6f),
            error = Girly.Danger,
        ),
        content = content,
    )
}
