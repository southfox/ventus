import VentusWidgets
import SwiftUI
import WidgetKit
#if VENTUS_DEV && canImport(VentusWindguru)
import Ventus
import VentusProviders
import VentusWindguru
#endif

@main
struct VentusWidgetBundle: WidgetBundle {
    init() {
#if VENTUS_DEV && canImport(VentusWindguru)
        VentusProviders.register()
        ForecastProviderRegistry.register(WindguruForecastService.option)
#endif
    }

    var body: some Widget {
        VentusForecastWidget()
    }
}
