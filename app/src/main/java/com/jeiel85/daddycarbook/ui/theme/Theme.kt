package com.jeiel85.daddycarbook.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.jeiel85.daddycarbook.R

/**
 * 계기판의 색. 글과 단추는 아스팔트색이고, 색은 기록의 종류와 급한 정도에만 쓴다.
 * 색만으로 뜻을 전하지 않도록 옆에는 늘 아이콘이나 글을 둔다.
 */
@Immutable
data class Ink(
    val paper: Color,
    val sheet: Color,
    val ink: Color,
    val soft: Color,
    val line: Color,
    val fill: Color,
    val onInk: Color,
    val fuel: Color,
    val service: Color,
    val cost: Color,
    val soon: Color,
    val over: Color,
    /** 주행거리계의 바탕과 숫자. 밝은 화면에서도 어둡다. */
    val drum: Color = Color(0xFF1B1F24),
    val drumInk: Color = Color(0xFFF4F1E8),
)

private val Light = Ink(
    paper = Color(0xFFF1F3F5), sheet = Color(0xFFFFFFFF), ink = Color(0xFF16191D), soft = Color(0xFF58606A),
    line = Color(0xFFD8DDE2), fill = Color(0xFFE4E8EC), onInk = Color(0xFFFFFFFF),
    fuel = Color(0xFF00724F), service = Color(0xFF2456B0), cost = Color(0xFFA04A00), soon = Color(0xFF8F5600), over = Color(0xFFB3261E),
)

private val Dark = Ink(
    paper = Color(0xFF0F1214), sheet = Color(0xFF191D21), ink = Color(0xFFECEFF2), soft = Color(0xFFA3ACB5),
    line = Color(0xFF2B3137), fill = Color(0xFF262B31), onInk = Color(0xFF0F1214),
    fuel = Color(0xFF2FB888), service = Color(0xFF6C9EF0), cost = Color(0xFFCB8230), soon = Color(0xFFF0B455), over = Color(0xFFF59087),
    drum = Color(0xFF05070A),
)

val LocalInk = staticCompositionLocalOf { Light }

val Sans = FontFamily(
    Font(R.font.sans_regular, FontWeight.Normal),
    Font(R.font.sans_bold, FontWeight.Bold),
)

/** 숫자 폭을 같게 해 숫자의 자릿수가 줄마다 맞는다. */
private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Sans, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, fontFeatureSettings = "tnum")

private val Type = Typography(
    displaySmall = style(34, 42, FontWeight.Bold),
    headlineMedium = style(28, 36, FontWeight.Bold),
    headlineSmall = style(23, 31, FontWeight.Bold),
    titleLarge = style(20, 28, FontWeight.Bold),
    titleMedium = style(17, 24, FontWeight.Bold),
    titleSmall = style(15, 21, FontWeight.Bold),
    bodyLarge = style(17, 25),
    bodyMedium = style(15, 22),
    bodySmall = style(13, 19),
    labelLarge = style(16, 22, FontWeight.Bold),
    labelMedium = style(13, 18, FontWeight.Bold),
    labelSmall = style(12, 16, FontWeight.Bold),
)

@Composable
fun CarTheme(dark: Boolean, content: @Composable () -> Unit) {
    val ink = if (dark) Dark else Light
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = ink.ink, onPrimary = ink.onInk, primaryContainer = ink.fill, onPrimaryContainer = ink.ink,
        secondary = ink.ink, onSecondary = ink.onInk, secondaryContainer = ink.fill, onSecondaryContainer = ink.ink,
        tertiary = ink.service, onTertiary = ink.onInk,
        background = ink.paper, onBackground = ink.ink, surface = ink.sheet, onSurface = ink.ink,
        surfaceVariant = ink.fill, onSurfaceVariant = ink.soft, surfaceTint = ink.sheet,
        surfaceContainerLowest = ink.sheet, surfaceContainerLow = ink.sheet, surfaceContainer = ink.sheet,
        surfaceContainerHigh = ink.sheet, surfaceContainerHighest = ink.fill,
        inverseSurface = ink.ink, inverseOnSurface = ink.onInk, inversePrimary = ink.onInk,
        outline = ink.soft, outlineVariant = ink.line, error = ink.over, onError = ink.onInk,
    )
    CompositionLocalProvider(LocalInk provides ink) {
        MaterialTheme(colorScheme = scheme, typography = Type, content = content)
    }
}
