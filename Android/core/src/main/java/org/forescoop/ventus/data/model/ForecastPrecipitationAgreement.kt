//
//  ForecastPrecipitationAgreement.kt
//  Ventus
//

package org.forescoop.ventus.data.model

import kotlin.math.roundToInt

data class ForecastPrecipitationAgreement(
    val rainyModelCount: Int,
    val modelCount: Int
) {
    val percentage: Int
        get() = if (modelCount > 0) (rainyModelCount * 100.0 / modelCount).roundToInt() else 0

    val isLow: Boolean
        get() = percentage <= 25
}

fun List<ForecastModel>.precipitationAgreement(
    hour: String?,
    baseInitStamp: Long? = null,
    threshold: Double = ForecastPrecipitationDisplay.MEASURABLE_MILLIMETERS
): ForecastPrecipitationAgreement? {
    if (hour == null) return null
    val amounts = filter { it.model != MIX_MODEL_ID }.mapNotNull { model ->
        val native = if (baseInitStamp != null && baseInitStamp > 0) model.alignedHour(hour, baseInitStamp) else hour
        native?.let { model.info?.precipitationPerHour(it) }
    }
    if (amounts.size < 2) return null
    return ForecastPrecipitationAgreement(amounts.count { it >= threshold }, amounts.size)
}
