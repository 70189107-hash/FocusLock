package com.ashannauman.focuslock.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ashannauman.focuslock.R

/** Manrope ships inside the app, so text looks right with no network and no Play services. */
@OptIn(ExperimentalTextApi::class)
val Manrope = FontFamily(
    listOf(300, 400, 500, 600, 700, 800).map { weight ->
        Font(
            R.font.manrope,
            FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight))
        )
    }
)

private fun style(size: Int, line: Int, weight: Int, tracking: TextUnit = 0.em) = TextStyle(
    fontFamily = Manrope,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = FontWeight(weight),
    letterSpacing = tracking
)

val AppTypography = Typography(
    displayLarge = style(64, 70, 300, (-0.04).em),
    displayMedium = style(48, 54, 300, (-0.035).em),
    displaySmall = style(38, 44, 400, (-0.03).em),
    headlineLarge = style(32, 38, 600, (-0.025).em),
    headlineMedium = style(27, 33, 600, (-0.02).em),
    headlineSmall = style(22, 28, 600, (-0.015).em),
    titleLarge = style(20, 26, 600, (-0.01).em),
    titleMedium = style(16, 22, 600, (-0.005).em),
    titleSmall = style(14, 20, 600),
    bodyLarge = style(16, 24, 400),
    bodyMedium = style(14, 21, 400),
    bodySmall = style(13, 18, 400),
    labelLarge = style(15, 20, 600),
    labelMedium = style(13, 18, 600),
    labelSmall = style(12, 16, 500)
)

/** Digits of equal width, so changing numbers do not wobble. */
val TextStyle.tabular: TextStyle get() = copy(fontFeatureSettings = "tnum")
