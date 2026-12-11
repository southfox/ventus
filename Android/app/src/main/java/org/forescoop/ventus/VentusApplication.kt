//
//  VentusApplication.kt
//  Ventus
//
//  Created by Javier Fuchs on 2026-08-20.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//
package org.forescoop.ventus

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.forescoop.ventus.analytics.AnalyticsLogging
import org.forescoop.ventus.analytics.DebugAnalyticsLogger
import org.forescoop.ventus.data.local.PreferenceStore
import org.forescoop.ventus.data.model.ForecastPrecipitationSettings
import org.forescoop.ventus.data.model.PrecipitationMixMode
import org.forescoop.ventus.data.remote.RemoteConfigSync
import org.forescoop.ventus.data.provider.ForecastProvider
import org.forescoop.ventus.data.provider.ForecastProviderRegistry
import org.forescoop.ventus.openmeteo.OpenMeteoForecastProvider

class VentusApplication : Application() {
    val analytics: AnalyticsLogging by lazy { DebugAnalyticsLogger() }
    val forecastProvider: ForecastProvider get() = ForecastProviderRegistry.current

    override fun onCreate() {
        super.onCreate()
        ForecastProviderRegistry.register(OpenMeteoForecastProvider())
        DevProviders.register(this)
        RemoteConfigSync.start(this)
        
        // Apply settings on startup
        val prefs = PreferenceStore(this)
        MainScope().launch {
            launch { org.forescoop.ventus.sync.LegacyAccountCleanup.run(this@VentusApplication) }
            val mode = prefs.getString(PreferenceStore.KEY_APPEARANCE_MODE).first()
            when(mode) {
                "Light" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
                "Dark" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
                else -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            }
            
            launch {
                prefs.getBoolean(ForecastPrecipitationSettings.KEY_SHOWS_RAIN_AGREEMENT, false).collect {
                    ForecastPrecipitationSettings.showsRainAgreement.value = it
                }
            }
            launch {
                prefs.getString(ForecastPrecipitationSettings.KEY_MIX_MODE).collect {
                    ForecastPrecipitationSettings.mixMode.value = PrecipitationMixMode.from(it)
                }
            }
            launch {
                prefs.getBoolean(PreferenceStore.KEY_MOON_PHASES, true).collect {
                    org.forescoop.ventus.data.model.ForecastMoonCalendar.isEnabled = it
                }
            }
            val lang = prefs.getString(PreferenceStore.KEY_LANGUAGE_CODE).first()
            if (lang != null && lang != "System") {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
            }
        }
    }
}
