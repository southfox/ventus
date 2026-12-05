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

fun conditionDrawable(symbolName: String): Int = when {
    symbolName == "sun.max.fill" -> org.forescoop.ventus.core.R.drawable.ic_cond_sun
    symbolName == "sun.haze.fill" || symbolName == "sun.haze" -> org.forescoop.ventus.core.R.drawable.ic_cond_haze
    symbolName == "moon.stars.fill" -> org.forescoop.ventus.core.R.drawable.ic_cond_moon
    symbolName == "sparkles" -> org.forescoop.ventus.core.R.drawable.ic_cond_stars
    symbolName == "cloud.sun.fill" -> org.forescoop.ventus.core.R.drawable.ic_cond_cloud_sun
    symbolName == "cloud.moon.fill" -> org.forescoop.ventus.core.R.drawable.ic_cond_cloud_moon
    symbolName == "cloud.fill" -> org.forescoop.ventus.core.R.drawable.ic_cond_cloud_fill
    symbolName == "cloud" -> org.forescoop.ventus.core.R.drawable.ic_cond_cloud
    symbolName == "cloud.fog.fill" -> org.forescoop.ventus.core.R.drawable.ic_cond_fog
    symbolName == "cloud.drizzle.fill" -> org.forescoop.ventus.core.R.drawable.ic_cond_drizzle
    symbolName == "cloud.heavyrain.fill" -> org.forescoop.ventus.core.R.drawable.ic_cond_heavy_rain
    symbolName.contains("rain") -> org.forescoop.ventus.core.R.drawable.ic_cond_rain
    symbolName == "cloud.sleet.fill" -> org.forescoop.ventus.core.R.drawable.ic_cond_sleet
    symbolName.contains("snow") -> org.forescoop.ventus.core.R.drawable.ic_cond_snow
    symbolName.startsWith("hurricane") -> org.forescoop.ventus.core.R.drawable.ic_cond_hurricane
    symbolName.startsWith("tropicalstorm") -> org.forescoop.ventus.core.R.drawable.ic_cond_storm
    symbolName.startsWith("tornado") -> org.forescoop.ventus.core.R.drawable.ic_cond_tornado
    symbolName.startsWith("wind") -> org.forescoop.ventus.core.R.drawable.ic_cond_wind
    else -> org.forescoop.ventus.core.R.drawable.ic_cond_sun
}
