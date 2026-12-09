package org.forescoop.ventus.ui.preview

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import org.forescoop.ventus.data.model.Forecast
import org.forescoop.ventus.data.model.ForecastGraphPoint
import org.forescoop.ventus.data.model.ForecastModel
import org.forescoop.ventus.data.model.SpotForecast
import org.forescoop.ventus.data.model.TimeWeather
import org.forescoop.ventus.data.model.TypeOfWeather
import org.forescoop.ventus.ui.common.FreezingLevelUnit
import org.forescoop.ventus.ui.common.ForecastEmptyView
import org.forescoop.ventus.ui.common.ForecastHourSelector
import org.forescoop.ventus.ui.common.ForecastOfflineView
import org.forescoop.ventus.ui.common.PrecipitationUnit
import org.forescoop.ventus.ui.common.PressureUnit
import org.forescoop.ventus.ui.common.TemperatureUnit
import org.forescoop.ventus.ui.common.WaveHeightUnit
import org.forescoop.ventus.ui.common.WindSpeedUnit
import org.forescoop.ventus.ui.forecast.DataCell
import org.forescoop.ventus.ui.forecast.ForecastColumn
import org.forescoop.ventus.ui.forecast.ForecastGraphContent
import org.forescoop.ventus.ui.forecast.ForecastGraphLegend
import org.forescoop.ventus.ui.forecast.GridColumnWidth
import org.forescoop.ventus.ui.forecast.GridDayBand
import org.forescoop.ventus.ui.forecast.GridDaySegment
import org.forescoop.ventus.ui.forecast.GridHeaderCell
import org.forescoop.ventus.ui.forecast.GridHour
import org.forescoop.ventus.ui.forecast.GridLabel
import org.forescoop.ventus.ui.forecast.GridSourceLabels
import org.forescoop.ventus.ui.forecast.LegendItem
import java.util.Date

internal object PreviewSamples {
    private const val HOURS = 24
    private val initStamp = System.currentTimeMillis() / 3_600_000 * 3_600 - 3 * 3_600

    private fun series(value: (Int) -> Any) = TimeWeather((0 until HOURS).associate { it.toString() to value(it) })

    private fun model(id: String, name: String, shift: Int) = ForecastModel(
        id,
        Forecast(
            initStamp = initStamp,
            modelName = name,
            weathers = mapOf(
                TypeOfWeather.WINDSPD.name to series { 8.0 + (it + shift) % 7 * 2 },
                TypeOfWeather.GUST.name to series { 14.0 + (it + shift) % 7 * 3 },
                TypeOfWeather.WINDDIR.name to series { (250.0 + it * 5) % 360 },
                TypeOfWeather.WINDIRNAME.name to series { "W" },
                TypeOfWeather.TMP.name to series { 12.0 + (it % 12) },
                TypeOfWeather.TMPE.name to series { 10.0 + (it % 12) },
                TypeOfWeather.TCDC.name to series { (it * 9) % 100.0 },
                TypeOfWeather.APCP.name to series { if (it % 6 == 0) 1.2 else 0.0 },
                TypeOfWeather.SLP.name to series { 1012.0 + it % 4 },
                TypeOfWeather.RH.name to series { 55.0 + it % 30 },
                TypeOfWeather.FLHGT.name to series { 1800.0 }
            )
        )
    )

    val forecast = SpotForecast(
        idSpot = "bariloche",
        spotName = "Bariloche",
        country = "Argentina",
        latitude = -41.13,
        longitude = -71.3,
        tz = "America/Argentina/Buenos_Aires",
        gmtHourOffset = -3,
        currentModel = "3",
        forecasts = listOf(model("3", "GFS 13 km", 0), model("45", "ICON 7 km", 2))
    )

    val graphPoints = (0 until HOURS).map {
        ForecastGraphPoint(
            id = it.toString(),
            date = Date((initStamp + it * 3_600L) * 1000),
            wind = 8.0 + it % 7 * 2,
            gust = 14.0 + it % 7 * 3,
            direction = 250.0,
            cloudCover = (it * 9) % 100.0,
            humidity = 55.0 + it % 30,
            pressure = 1012.0 + it % 4,
            temperature = 12.0 + it % 12,
            precipitation = if (it % 6 == 0) 1.2 else 0.0
        )
    }
}

@Composable
private fun PreviewSurface(content: @Composable () -> Unit) {
    MaterialTheme { Surface(content = content) }
}

@Preview(showBackground = true)
@Composable
private fun ForecastHourSelectorPreview() = PreviewSurface {
    ForecastHourSelector(PreviewSamples.forecast, selectedHour = "3", step = 1, onHourSelected = {})
}

@Preview(showBackground = true)
@Composable
private fun ForecastOfflineViewPreview() = PreviewSurface {
    ForecastOfflineView(onRetry = {}, onSearch = {})
}

@Preview(showBackground = true)
@Composable
private fun ForecastEmptyViewPreview() = PreviewSurface {
    ForecastEmptyView(onRetry = {}, onSearch = {})
}

@Preview(showBackground = true, widthDp = 420, heightDp = 520)
@Composable
private fun ForecastGraphContentPreview() = PreviewSurface {
    ForecastGraphContent(PreviewSamples.graphPoints, timeZone = PreviewSamples.forecast.tz)
}

@Preview(showBackground = true)
@Composable
private fun ForecastGraphLegendPreview() = PreviewSurface {
    ForecastGraphLegend()
}

@Preview(showBackground = true)
@Composable
private fun LegendItemPreview() = PreviewSurface {
    LegendItem(label = "Wind", brush = Brush.horizontalGradient(listOf(Color.Cyan, Color.Blue)))
}

@Preview(showBackground = true, widthDp = 420)
@Composable
private fun GridDayBandPreview() = PreviewSurface {
    val first = PreviewSamples.forecast.forecastDate("0") ?: Date()
    GridDayBand(rememberLazyListState(), listOf(GridDaySegment(first, 0, 24)), GridColumnWidth, PreviewSamples.forecast.tz)
}

@Preview(showBackground = true)
@Composable
private fun GridLabelPreview() = PreviewSurface {
    Column {
        GridLabel("Hour", isHeader = true)
        GridLabel("Wind speed", icon = Icons.Outlined.Air, unit = "kt")
        GridLabel("Wind speed", icon = Icons.Outlined.Air, unit = "kt", isExpanded = false)
    }
}

@Preview(showBackground = true)
@Composable
private fun ForecastColumnPreview() = PreviewSurface {
    Row {
        listOf("3", "4", "5").forEach { hour ->
            ForecastColumn(
                GridHour.Forecast(hour), PreviewSamples.forecast,
                WindSpeedUnit.KNOTS, TemperatureUnit.CELSIUS, PrecipitationUnit.MILLIMETERS,
                PressureUnit.HECTOPASCALS, FreezingLevelUnit.METERS, WaveHeightUnit.METERS,
                isSelected = hour == "4"
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun GridHeaderCellPreview() = PreviewSurface {
    Row {
        GridHeaderCell("3", symbols = listOf("sun.max.fill"))
        GridHeaderCell("4", symbols = listOf("cloud.sun.fill"), isSelected = true)
    }
}

@Preview(showBackground = true)
@Composable
private fun DataCellPreview() = PreviewSurface {
    Row {
        DataCell("14")
        DataCell("W", isDirection = true)
        DataCell("22", backgroundColor = Color(0xFF7FD3FF))
    }
}

@Preview(showBackground = true)
@Composable
private fun GridSourceLabelsPreview() = PreviewSurface {
    Column { GridSourceLabels(PreviewSamples.forecast.forecasts, isExpanded = true) }
}
