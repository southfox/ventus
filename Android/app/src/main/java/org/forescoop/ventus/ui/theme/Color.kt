//
//  Color.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//
package org.forescoop.ventus.ui.theme

import androidx.compose.ui.graphics.Color

val SystemBlueLight = Color(0xFF007AFF)
val SystemBlueDark = Color(0xFF0A84FF)
val GroupedBackgroundLight = Color(0xFFF2F2F7)
val GroupedBackgroundDark = Color(0xFF000000)
val CardBackgroundLight = Color(0xFFFFFFFF)
val CardBackgroundDark = Color(0xFF1C1C1E)
val SecondaryCardLight = Color(0xFFE9E9EE)
val SecondaryCardDark = Color(0xFF2C2C2E)
val LabelLight = Color(0xFF000000)
val LabelDark = Color(0xFFFFFFFF)
val SecondaryLabelLight = Color(0x993C3C43)
val SecondaryLabelDark = Color(0x99EBEBF5)
val SeparatorLight = Color(0x4A3C3C43)
val SeparatorDark = Color(0xA6545458)
val SystemRed = Color(0xFFFF3B30)
val SystemOrange = Color(0xFFFF9500)
val SystemYellow = Color(0xFFFFCC00)
val SystemCyan = Color(0xFF32ADE6)

enum class VentusPalette(val key: String) {
    System("System"),
    LiquidGlass("Liquid Glass"),
    Ocean("Ocean"),
    Forest("Forest"),
    Sunset("Sunset"),
    Arctic("Arctic"),
    Lavender("Lavender"),
    Desert("Desert");

    val isSystem: Boolean get() = this == System || this == LiquidGlass

    fun accent(dark: Boolean): Color = when (this) {
        System, LiquidGlass -> if (dark) SystemBlueDark else SystemBlueLight
        Ocean -> if (dark) rgb(0.30, 0.72, 1.0) else rgb(0.02, 0.43, 0.68)
        Forest -> if (dark) rgb(0.38, 0.83, 0.53) else rgb(0.10, 0.45, 0.27)
        Sunset -> if (dark) rgb(1.0, 0.51, 0.42) else rgb(0.77, 0.25, 0.20)
        Arctic -> if (dark) rgb(0.34, 0.78, 0.96) else rgb(0.08, 0.42, 0.60)
        Lavender -> if (dark) rgb(0.72, 0.60, 1.0) else rgb(0.42, 0.28, 0.72)
        Desert -> if (dark) rgb(0.96, 0.62, 0.30) else rgb(0.62, 0.32, 0.08)
    }

    fun background(dark: Boolean): Color = when (this) {
        System, LiquidGlass -> if (dark) GroupedBackgroundDark else GroupedBackgroundLight
        Ocean -> if (dark) rgb(0.025, 0.10, 0.17) else rgb(0.92, 0.97, 1.0)
        Forest -> if (dark) rgb(0.035, 0.12, 0.065) else rgb(0.94, 0.98, 0.93)
        Sunset -> if (dark) rgb(0.17, 0.055, 0.045) else rgb(1.0, 0.95, 0.91)
        Arctic -> if (dark) rgb(0.025, 0.105, 0.16) else rgb(0.92, 0.98, 1.0)
        Lavender -> if (dark) rgb(0.105, 0.06, 0.19) else rgb(0.97, 0.94, 1.0)
        Desert -> if (dark) rgb(0.15, 0.075, 0.025) else rgb(1.0, 0.96, 0.86)
    }

    fun primaryText(dark: Boolean): Color = when (this) {
        System, LiquidGlass -> if (dark) LabelDark else LabelLight
        Ocean -> if (dark) rgb(0.84, 0.94, 1.0) else rgb(0.02, 0.16, 0.27)
        Forest -> if (dark) rgb(0.86, 0.97, 0.86) else rgb(0.04, 0.20, 0.10)
        Sunset -> if (dark) rgb(1.0, 0.89, 0.82) else rgb(0.29, 0.10, 0.06)
        Arctic -> if (dark) rgb(0.84, 0.94, 1.0) else rgb(0.02, 0.18, 0.28)
        Lavender -> if (dark) rgb(0.93, 0.87, 1.0) else rgb(0.18, 0.10, 0.32)
        Desert -> if (dark) rgb(1.0, 0.91, 0.78) else rgb(0.25, 0.13, 0.03)
    }

    companion object {
        fun from(key: String?): VentusPalette = entries.firstOrNull { it.key == key } ?: System
    }
}

private fun rgb(red: Double, green: Double, blue: Double): Color =
    Color(red.toFloat(), green.toFloat(), blue.toFloat())
