//
//  VisionVentusApp.swift
//  Ventus
//
//  Created by Javier Fuchs on 07/23/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

#if os(visionOS)
import SwiftUI
import Ventus
import VentusProviders
#if DEBUG && canImport(VentusWindguru)
import VentusWindguru
#endif
import VentusFirebase

@main
struct VisionVentusApp: App {
    @Environment(\.scenePhase) private var scenePhase
    private let environment = AppEnvironment(analytics: VentusFirebase())

    init() {
        VentusProviders.register()
#if DEBUG && canImport(VentusWindguru)
        ForecastProviderRegistry.registerDevelopmentProvider(WindguruForecastService.option)
#endif
        environment.analytics.configure()
        environment.syncRemoteConfig()
    }

    var body: some Scene {
        WindowGroup {
            VisionForecastView(environment: environment)
        }
        .defaultSize(width: 1_280, height: 900)
        .backgroundTask(.appRefresh(ForecastAlertBackgroundRefresh.taskIdentifier)) {
            await ForecastAlertSweep.run()
            ForecastAlertBackgroundRefresh.schedule()
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .background {
                ForecastAlertBackgroundRefresh.schedule()
            }
        }
    }
}
#endif
