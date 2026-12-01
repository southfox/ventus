package org.forescoop.ventus.data.model

import java.util.Locale

class RecentForecastCache<T>(private val maxAgeMillis: Long = MAX_AGE_MILLIS) {
    data class Entry<T>(val value: T, val fetchedAtMillis: Long)

    private val entries = mutableMapOf<String, Entry<T>>()

    fun store(key: String, value: T, fetchedAtMillis: Long = System.currentTimeMillis()) {
        entries[key] = Entry(value, fetchedAtMillis)
    }

    fun fresh(key: String, nowMillis: Long = System.currentTimeMillis()): Entry<T>? {
        val entry = entries[key] ?: return null
        val age = nowMillis - entry.fetchedAtMillis
        return if (age in 0 until maxAgeMillis) entry else null
    }

    fun clear() {
        entries.clear()
    }

    companion object {
        const val MAX_AGE_MILLIS = 30 * 60 * 1000L
        const val STORED_MAX_AGE_MILLIS = 24 * 60 * 60 * 1000L
        const val STORED_LIMIT = 20

        fun spotKey(spotId: String) = "spot:$spotId"

        fun coordinateKey(latitude: Double, longitude: Double) =
            String.format(Locale.US, "coordinate:%.4f,%.4f", latitude, longitude)
    }
}
