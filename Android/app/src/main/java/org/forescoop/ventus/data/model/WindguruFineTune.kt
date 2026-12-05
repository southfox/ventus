package org.forescoop.ventus.data.model

import android.content.Context
import com.google.gson.Gson
import java.io.File

data class WindguruFineTune(
    val version: Int = 0,
    val ageScaleHours: Double = 12.0,
    val cutoffHours: Double = 36.0,
    val models: List<Model> = emptyList()
) {
    data class Model(
        val id: Int? = null,
        val model: String = "",
        val name: String = "",
        val resolutionKm: Double = FALLBACK_RESOLUTION_KM,
        val periodHours: Int? = null,
        val preference: Double = 1.0
    )

    fun model(id: String?, name: String?): Model? {
        val number = id?.toIntOrNull()
        if (number != null) {
            val match = models.firstOrNull { it.id == number }
            if (match != null) {
                if (name != null && !sameFamily(match.name, name)) {
                    return models.firstOrNull { it.name.equals(name, ignoreCase = true) }
                }
                return match
            }
        }
        if (name == null) return null
        return models.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }

    fun ageFactor(hours: Double): Double {
        if (hours >= cutoffHours) return 0.0
        return 1.0 / (1.0 + maxOf(0.0, hours) / ageScaleHours)
    }

    fun weight(id: String?, name: String?, ageHours: Double): Double {
        val match = model(id, name)
        val resolution = match?.resolutionKm ?: resolutionFromName(name) ?: FALLBACK_RESOLUTION_KM
        val preference = match?.preference ?: 1.0
        return preference * ageFactor(ageHours) / maxOf(resolution, 0.1)
    }

    companion object {
        const val FALLBACK_RESOLUTION_KM = 13.0
        const val ASSET_NAME = "WindguruFineTune.json"
        const val REMOTE_FILE_NAME = "WindguruFineTuneRemote.json"
        private val resolutionPattern = Regex("""([0-9]+(?:[.,][0-9]+)?)\s*km""")

        @Volatile
        private var cached: WindguruFineTune? = null

        val default = WindguruFineTune()

        fun fromJson(json: String): WindguruFineTune = parse(json) ?: default

        fun parse(json: String): WindguruFineTune? = runCatching {
            Gson().fromJson(json, WindguruFineTune::class.java)?.takeIf {
                it.version > 0 && it.models.isNotEmpty() && it.ageScaleHours > 0 && it.cutoffHours > 0 &&
                    it.models.all { model -> model.name.isNotBlank() && model.resolutionKm > 0 }
            }
        }.getOrNull()

        fun newer(current: WindguruFineTune, candidate: WindguruFineTune?): WindguruFineTune =
            if (candidate != null && candidate.version > current.version) candidate else current

        fun load(context: Context): WindguruFineTune {
            cached?.let { return it }
            val bundled = runCatching {
                context.assets.open(ASSET_NAME).bufferedReader().use { parse(it.readText()) }
            }.getOrNull() ?: default
            val stored = runCatching { parse(remoteFile(context).readText()) }.getOrNull()
            val loaded = newer(bundled, stored)
            cached = loaded
            return loaded
        }

        fun applyRemote(context: Context, json: String): Boolean {
            val current = load(context)
            val candidate = parse(json)
            val active = newer(current, candidate)
            if (active === current) return false
            runCatching { remoteFile(context).writeText(json) }
            cached = active
            return true
        }

        private fun remoteFile(context: Context) = File(context.filesDir, REMOTE_FILE_NAME)

        fun resolutionFromName(name: String?): Double? {
            val match = name?.let { resolutionPattern.find(it) } ?: return null
            return match.groupValues[1].replace(',', '.').toDoubleOrNull()
        }

        private fun sameFamily(lhs: String, rhs: String): Boolean =
            lhs.lowercase().split(" ").firstOrNull() == rhs.lowercase().split(" ").firstOrNull()
    }
}
