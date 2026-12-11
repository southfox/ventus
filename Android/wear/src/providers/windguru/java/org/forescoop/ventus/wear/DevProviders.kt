package org.forescoop.ventus.wear

import org.forescoop.ventus.data.provider.ForecastProviderRegistry
import org.forescoop.ventus.windguru.WindguruForecastProvider

object DevProviders {
    fun register() {
        ForecastProviderRegistry.register(WindguruForecastProvider())
    }
}
