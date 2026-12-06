//
//  RetrofitClient.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//
package org.forescoop.ventus.data.remote

import com.google.gson.GsonBuilder
import okhttp3.OkHttpClient
import okhttp3.internal.platform.Platform
import okhttp3.logging.HttpLoggingInterceptor
import org.forescoop.ventus.core.BuildConfig
import org.forescoop.ventus.data.model.*
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class RetrofitClient {
    private val gson = GsonBuilder()
        .registerTypeAdapter(TimeWeather::class.java, TimeWeatherDeserializer())
        .registerTypeAdapter(Forecast::class.java, ForecastDeserializer())
        .registerTypeAdapter(SpotForecast::class.java, SpotForecastDeserializer())
        .registerTypeAdapter(SpotResult::class.java, SpotResultDeserializer())
        .create()

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request()
            val url = request.url.newBuilder()
                .setQueryParameter("client", RemoteSettings.current.windguruClient)
                .build()
            chain.proceed(request.newBuilder().url(url).build())
        }
        .addInterceptor(HttpLoggingInterceptor { message ->
            Platform.get().log(redactCredentials(message))
        }.apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BODY else HttpLoggingInterceptor.Level.NONE
        })
        .build()

    val windguruService: WindguruService by lazy {
        Retrofit.Builder()
            .baseUrl(RemoteSettings.current.windguruBaseUrl)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(WindguruService::class.java)
    }
}

private val credentialPattern = Regex("""(password|username)=[^&\s"]*""")

fun redactCredentials(message: String): String = credentialPattern.replace(message) { "${it.groupValues[1]}=██" }
