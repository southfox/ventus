package org.forescoop.ventus.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class VentusColors(
    val accent: Color,
    val background: Color,
    val card: Color,
    val secondaryCard: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val separator: Color,
    val bannerTint: Color,
    val isDark: Boolean
)

val NeutralVentusColors = VentusColors(
    accent = Color(0xFF1F6FEB),
    background = Color(0xFFF4F4F6),
    card = Color.White,
    secondaryCard = Color(0xFFE8E8EC),
    primaryText = Color(0xFF111111),
    secondaryText = Color(0x99333338),
    separator = Color(0x40333338),
    bannerTint = Color(0x1F1F6FEB),
    isDark = false
)

val LocalVentusColors = staticCompositionLocalOf { NeutralVentusColors }

object VentusSpacing {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val screenHorizontal = 16.dp
}

object VentusShapes {
    val small = RoundedCornerShape(10.dp)
    val card = RoundedCornerShape(16.dp)
    val banner = RoundedCornerShape(20.dp)
    val capsule = RoundedCornerShape(50)
}
