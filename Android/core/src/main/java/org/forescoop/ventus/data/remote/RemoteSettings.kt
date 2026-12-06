package org.forescoop.ventus.data.remote

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

data class RemoteBanner(
    val id: String,
    val title: String,
    val text: String,
    val link: String?,
    val severity: Severity,
    val platforms: Set<String>,
    val minVersion: String?,
    val maxVersion: String?
) {
    enum class Severity { INFO, WARNING, CRITICAL }

    fun appliesTo(platform: String, version: String): Boolean {
        if (platforms.isNotEmpty() && platform !in platforms) return false
        if (minVersion != null && RemoteSettings.compareVersions(version, minVersion) < 0) return false
        if (maxVersion != null && RemoteSettings.compareVersions(version, maxVersion) > 0) return false
        return true
    }
}

data class RemoteSettings(
    val minimumVersion: String? = null,
    val banner: RemoteBanner? = null,
    val windguruBaseUrl: String = DEFAULT_BASE_URL,
    val windguruClient: String = DEFAULT_CLIENT,
    val skippedModelIds: Set<String> = setOf("100"),
    val defaultModelId: String = "3",
    val hiddenModelIds: Set<String> = emptySet(),
    val ventusMixEnabled: Boolean = true,
    val forecastFreshnessMinutes: Int = 30,
    val storedMaxAgeHours: Int = 24,
    val recentForecastsKept: Int = 20,
    val helpUrl: String = "https://www.windguru.cz/help.php",
    val modelsHelpUrl: String = "https://www.windguru.cz/help.php?sec=models",
    val storeUrl: String = "https://play.google.com/store/apps/details?id=org.forescoop.ventus",
    val appStoreUrl: String = "https://apps.apple.com/app/id6799129931",
    val websiteUrl: String = "https://ventus-52c5b.web.app"
) {
    val freshnessMillis: Long get() = forecastFreshnessMinutes * 60_000L
    val storedMaxAgeMillis: Long get() = storedMaxAgeHours * 3_600_000L

    fun requiresUpdate(version: String): Boolean =
        minimumVersion != null && compareVersions(version, minimumVersion) < 0

    fun bannerFor(version: String): RemoteBanner? = banner?.takeIf { it.appliesTo(PLATFORM, version) }

    fun withImmediateValues(from: RemoteSettings): RemoteSettings =
        copy(minimumVersion = from.minimumVersion, banner = from.banner)

    companion object {
        const val PLATFORM = "android"
        const val DEFAULT_BASE_URL = "https://www.windguru.cz/"
        const val DEFAULT_CLIENT = "wgapp"
        const val KEY_MINIMUM_VERSION = "minimum_version"
        const val KEY_MESSAGE_BANNER = "message_banner"
        const val KEY_WINDGURU_API = "windguru_api"
        const val KEY_FORECAST_MODELS = "forecast_models"
        const val KEY_FEATURES = "features"
        const val KEY_TUNING = "tuning"
        const val KEY_LINKS = "links"
        val KEYS = listOf(
            KEY_MINIMUM_VERSION, KEY_MESSAGE_BANNER, KEY_WINDGURU_API,
            KEY_FORECAST_MODELS, KEY_FEATURES, KEY_TUNING, KEY_LINKS
        )

        @Volatile
        var current = RemoteSettings()

        private val _live = MutableStateFlow(RemoteSettings())
        val live: StateFlow<RemoteSettings> = _live.asStateFlow()

        fun publish(settings: RemoteSettings) {
            _live.value = settings
        }

        fun parse(values: Map<String, String>): RemoteSettings {
            val defaults = RemoteSettings()
            val minimum = json(values[KEY_MINIMUM_VERSION])?.string(PLATFORM)?.takeIf(::isVersion)
            val api = json(values[KEY_WINDGURU_API])
            val models = json(values[KEY_FORECAST_MODELS])
            val features = json(values[KEY_FEATURES])
            val tuning = json(values[KEY_TUNING])
            val links = json(values[KEY_LINKS])
            return RemoteSettings(
                minimumVersion = minimum,
                banner = json(values[KEY_MESSAGE_BANNER])?.let(::banner),
                windguruBaseUrl = api?.string("baseUrl")?.takeIf(::isHttps)?.let { if (it.endsWith("/")) it else "$it/" }
                    ?: defaults.windguruBaseUrl,
                windguruClient = api?.string("client")?.takeIf { it.matches(Regex("[A-Za-z0-9_.-]{1,32}")) }
                    ?: defaults.windguruClient,
                skippedModelIds = models?.ids("skip") ?: defaults.skippedModelIds,
                defaultModelId = models?.string("default")?.takeIf(::isModelId) ?: defaults.defaultModelId,
                hiddenModelIds = models?.ids("hidden") ?: defaults.hiddenModelIds,
                ventusMixEnabled = features?.boolean("ventusMix") ?: defaults.ventusMixEnabled,
                forecastFreshnessMinutes = tuning?.int("forecastFreshnessMinutes", 5..240) ?: defaults.forecastFreshnessMinutes,
                storedMaxAgeHours = tuning?.int("storedMaxAgeHours", 1..168) ?: defaults.storedMaxAgeHours,
                recentForecastsKept = tuning?.int("recentForecastsKept", 1..100) ?: defaults.recentForecastsKept,
                helpUrl = links?.string("help")?.takeIf(::isHttps) ?: defaults.helpUrl,
                modelsHelpUrl = links?.string("models")?.takeIf(::isHttps) ?: defaults.modelsHelpUrl,
                storeUrl = links?.string("playStore")?.takeIf(::isHttps) ?: defaults.storeUrl,
                appStoreUrl = links?.string("appStore")?.takeIf(::isAppStore) ?: defaults.appStoreUrl,
                websiteUrl = links?.string("website")?.takeIf(::isWebsite) ?: defaults.websiteUrl
            )
        }

        fun compareVersions(lhs: String, rhs: String): Int {
            val left = lhs.split(".").map { it.toIntOrNull() ?: 0 }
            val right = rhs.split(".").map { it.toIntOrNull() ?: 0 }
            for (index in 0 until maxOf(left.size, right.size)) {
                val difference = left.getOrElse(index) { 0 }.compareTo(right.getOrElse(index) { 0 })
                if (difference != 0) return difference
            }
            return 0
        }

        private fun banner(json: JsonObject): RemoteBanner? {
            val title = json.string("title").orEmpty()
            val text = json.string("text").orEmpty()
            if (title.isBlank() && text.isBlank()) return null
            val severity = when (json.string("severity")?.lowercase()) {
                "warning" -> RemoteBanner.Severity.WARNING
                "critical" -> RemoteBanner.Severity.CRITICAL
                else -> RemoteBanner.Severity.INFO
            }
            val platforms = (json.get("platforms") as? JsonArray)
                ?.mapNotNull { runCatching { it.asString.lowercase() }.getOrNull() }?.toSet().orEmpty()
            return RemoteBanner(
                id = json.string("id") ?: "$title|$text".hashCode().toString(),
                title = title,
                text = text,
                link = json.string("link")?.takeIf(::isHttps),
                severity = severity,
                platforms = platforms,
                minVersion = json.string("minVersion")?.takeIf(::isVersion),
                maxVersion = json.string("maxVersion")?.takeIf(::isVersion)
            )
        }

        private fun json(raw: String?): JsonObject? =
            raw?.takeIf { it.isNotBlank() }?.let { runCatching { JsonParser.parseString(it) as? JsonObject }.getOrNull() }

        private fun JsonObject.primitive(key: String): JsonElement? = get(key)?.takeIf { it.isJsonPrimitive }

        private fun JsonObject.string(key: String): String? =
            primitive(key)?.asString?.trim()?.takeIf { it.isNotEmpty() }

        private fun JsonObject.boolean(key: String): Boolean? =
            primitive(key)?.asJsonPrimitive?.takeIf { it.isBoolean }?.asBoolean

        private fun JsonObject.int(key: String, range: IntRange): Int? =
            primitive(key)?.asJsonPrimitive?.takeIf { it.isNumber }?.asDouble
                ?.takeIf { it % 1.0 == 0.0 }?.toInt()?.takeIf { it in range }

        private fun JsonObject.ids(key: String): Set<String>? {
            val array = get(key) as? JsonArray ?: return null
            val ids = array.mapNotNull { runCatching { it.asString }.getOrNull() }
            return if (ids.all(::isModelId)) ids.toSet() else null
        }

        private fun isModelId(value: String) = value.matches(Regex("[0-9]{1,5}"))
        private fun isVersion(value: String) = value.matches(Regex("[0-9]+(\\.[0-9]+){0,3}"))
        private fun isWebsite(value: String) =
            isHttps(value) && value.toHttpUrlOrNull()?.let { it.username.isEmpty() && it.password.isEmpty() } == true

        private fun isAppStore(value: String) =
            isHttps(value) && value.toHttpUrlOrNull()?.host == "apps.apple.com"

        private fun isHttps(value: String) =
            value.startsWith("https://") && value.toHttpUrlOrNull()?.let { it.isHttps && it.host.isNotEmpty() } == true
    }
}
