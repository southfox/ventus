package org.forescoop.ventus.data.remote.openmeteo

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

class OpenMeteoException(val statusCode: Int?, message: String) : IOException(message)

open class OpenMeteoClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    open suspend fun get(url: HttpUrl): JsonObject = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url(url).build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw OpenMeteoException(response.code, "HTTP ${response.code}")
            parse(body)
        }
    }

    companion object {
        fun parse(body: String): JsonObject {
            val element = runCatching { JsonParser.parseString(body) }.getOrNull()
            if (element == null || !element.isJsonObject) throw OpenMeteoException(null, "Invalid response")
            val json = element.asJsonObject
            val error = json.get("error")
            if (error != null && error.isJsonPrimitive && error.asJsonPrimitive.isBoolean && error.asBoolean) {
                throw OpenMeteoException(null, json.get("reason")?.takeIf { it.isJsonPrimitive }?.asString.orEmpty())
            }
            return json
        }
    }
}
