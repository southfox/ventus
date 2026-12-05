//
//  Type.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//
package org.forescoop.ventus.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

fun ventusTypography(family: FontFamily = FontFamily.Default): Typography {
    fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
        TextStyle(fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = 0.sp)
    return Typography(
        displayLarge = style(64, 72, FontWeight.SemiBold),
        displayMedium = style(48, 56, FontWeight.SemiBold),
        displaySmall = style(40, 48, FontWeight.SemiBold),
        headlineLarge = style(34, 41, FontWeight.Bold),
        headlineMedium = style(28, 34, FontWeight.Bold),
        headlineSmall = style(22, 28, FontWeight.Bold),
        titleLarge = style(20, 25, FontWeight.SemiBold),
        titleMedium = style(17, 22, FontWeight.SemiBold),
        titleSmall = style(15, 20, FontWeight.SemiBold),
        bodyLarge = style(17, 22),
        bodyMedium = style(15, 20),
        bodySmall = style(13, 18),
        labelLarge = style(15, 20, FontWeight.Medium),
        labelMedium = style(13, 18, FontWeight.Medium),
        labelSmall = style(11, 13, FontWeight.Medium)
    )
}

val Typography = ventusTypography()
