package org.forescoop.ventus.data.model

import kotlinx.coroutines.flow.MutableStateFlow
import org.forescoop.ventus.ui.common.Precipitation
import org.forescoop.ventus.ui.common.PrecipitationUnit
import java.util.Locale
import kotlin.math.pow

enum class PrecipitationMixMode(val key: String) {
    MEDIAN("median"),
    FINE_TUNE("fineTune");

    companion object {
        fun from(key: String?): PrecipitationMixMode = entries.firstOrNull { it.key == key } ?: MEDIAN
    }
}

object ForecastPrecipitationSettings {
    const val KEY_SHOWS_RAIN_AGREEMENT = "forecast_shows_rain_model_agreement"
    const val KEY_MIX_MODE = "forecast_precipitation_mix_mode"

    val showsRainAgreement = MutableStateFlow(false)
    val mixMode = MutableStateFlow(PrecipitationMixMode.MEDIAN)
}

data class ForecastPrecipitationDisplay(val kind: Kind, val value: Double?, val text: String) {
    enum class Kind { UNAVAILABLE, NONE, TRACE, AMOUNT, OTHER_MODELS }

    companion object {
        const val MEASURABLE_MILLIMETERS = 0.1

        fun make(
            millimetersPerHour: Double?,
            ceilingMillimetersPerHour: Double? = null,
            unit: PrecipitationUnit,
            locale: Locale = Locale.US
        ): ForecastPrecipitationDisplay {
            if (millimetersPerHour == null || !millimetersPerHour.isFinite() || millimetersPerHour < 0) {
                return ForecastPrecipitationDisplay(Kind.UNAVAILABLE, null, "—")
            }
            val precision = if (unit == PrecipitationUnit.INCHES) 2 else 1
            val smallest = 10.0.pow(-precision)
            fun format(value: Double) = String.format(locale, "%.${precision}f", value)
            val converted = Precipitation(millimetersPerHour).value(unit)
            if (converted >= smallest / 2) return ForecastPrecipitationDisplay(Kind.AMOUNT, converted, format(converted))
            if (ceilingMillimetersPerHour != null && ceilingMillimetersPerHour >= MEASURABLE_MILLIMETERS) {
                val ceiling = maxOf(Precipitation(ceilingMillimetersPerHour).value(unit), smallest)
                return ForecastPrecipitationDisplay(Kind.OTHER_MODELS, ceiling, "≤" + format(ceiling))
            }
            if (millimetersPerHour > 0) return ForecastPrecipitationDisplay(Kind.TRACE, converted, "<" + format(smallest))
            return ForecastPrecipitationDisplay(Kind.NONE, 0.0, "")
        }
    }
}
