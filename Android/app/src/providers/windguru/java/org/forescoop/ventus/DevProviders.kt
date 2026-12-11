package org.forescoop.ventus

import android.content.Context
import org.forescoop.ventus.data.provider.ForecastProviderRegistry
import org.forescoop.ventus.windguru.PreferencesWindguruStore
import org.forescoop.ventus.windguru.WindguruForecastProvider

object DevProviders {
    fun register(context: Context) {
        ForecastProviderRegistry.register(WindguruForecastProvider(PreferencesWindguruStore(context)))
    }
}
