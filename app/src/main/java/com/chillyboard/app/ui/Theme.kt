package com.chillyboard.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object Chilly {
    val Ice = Color(0xFFEAF6FD)
    val Frost = Color(0xFFD5ECF9)
    val Sky = Color(0xFF8FCBF0)
    val Blue = Color(0xFF3A9AD9)
    val DeepBlue = Color(0xFF1C6AA3)
    val Ink = Color(0xFF10273A)
    val Muted = Color(0xFF5B7A92)
    val Line = Color(0xFFBFDDF0)
    val Alert = Color(0xFFC94A4A)
}

private val Sans = FontFamily.SansSerif

private val ChillyTypography = Typography(
    titleLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 34.sp, letterSpacing = (-0.5).sp),
    titleMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    bodyLarge = TextStyle(fontFamily = Sans, fontSize = 18.sp),
    bodyMedium = TextStyle(fontFamily = Sans, fontSize = 16.sp),
    bodySmall = TextStyle(fontFamily = Sans, fontSize = 14.sp),
    labelLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
)

@Composable
fun ChillyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Chilly.Blue,
            onPrimary = Color.White,
            secondary = Chilly.Sky,
            background = Chilly.Ice,
            onBackground = Chilly.Ink,
            surface = Color.White,
            onSurface = Chilly.Ink,
            outline = Chilly.Line,
            error = Chilly.Alert,
        ),
        typography = ChillyTypography,
        content = content,
    )
}
