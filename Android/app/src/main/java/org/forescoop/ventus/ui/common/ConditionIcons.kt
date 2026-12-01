package org.forescoop.ventus.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Cyclone
import androidx.compose.material.icons.outlined.Dehaze
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Storm
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.Tornado
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbCloudy
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.ui.graphics.vector.ImageVector

fun conditionImageVector(symbolName: String): ImageVector = when {
    symbolName == "sun.max.fill" -> Icons.Outlined.WbSunny
    symbolName == "sun.haze.fill" || symbolName == "sun.haze" -> Icons.Outlined.WbTwilight
    symbolName == "moon.stars.fill" -> Icons.Outlined.Bedtime
    symbolName == "sparkles" -> Icons.Outlined.AutoAwesome
    symbolName == "cloud.sun.fill" -> Icons.Outlined.WbCloudy
    symbolName == "cloud.moon.fill" -> Icons.Outlined.NightsStay
    symbolName == "cloud.fill" -> Icons.Filled.Cloud
    symbolName == "cloud" -> Icons.Outlined.Cloud
    symbolName == "cloud.fog.fill" -> Icons.Outlined.Dehaze
    symbolName == "cloud.drizzle.fill" -> Icons.Outlined.WaterDrop
    symbolName == "cloud.heavyrain.fill" -> Icons.Outlined.Thunderstorm
    symbolName.contains("rain") -> Icons.Outlined.Umbrella
    symbolName == "cloud.sleet.fill" -> Icons.Outlined.Grain
    symbolName.contains("snow") -> Icons.Outlined.AcUnit
    symbolName.startsWith("hurricane") -> Icons.Outlined.Cyclone
    symbolName.startsWith("tropicalstorm") -> Icons.Outlined.Storm
    symbolName.startsWith("tornado") -> Icons.Outlined.Tornado
    symbolName.startsWith("wind") -> Icons.Outlined.Air
    else -> Icons.Outlined.WbSunny
}
