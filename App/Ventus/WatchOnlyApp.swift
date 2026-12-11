//
//  WatchOnlyApp.swift
//  Ventus
//
//  Created by Javier Fuchs on 07/23/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

#if os(watchOS)
import SwiftUI
import WatchKit
import Ventus
import VentusProviders
#if DEBUG && canImport(VentusWindguru)
import VentusWindguru
#endif
import VentusFirebase

@main
struct VentusWatchOnlyApp: App {
    @WKApplicationDelegateAdaptor(WatchExtensionDelegate.self) private var appDelegate

    var body: some Scene {
        WindowGroup {
            WatchForecastView(environment: appDelegate.environment)
        }
    }
}

class WatchExtensionDelegate: NSObject, WKApplicationDelegate {
    let environment = AppEnvironment(analytics: VentusFirebase())

    override init() {
        VentusProviders.register()
#if DEBUG && canImport(VentusWindguru)
        ForecastProviderRegistry.registerDevelopmentProvider(WindguruForecastService.option)
#endif
        super.init()
    }

    func applicationDidFinishLaunching() {
        environment.analytics.configure()
        environment.syncRemoteConfig()
        WatchAccountSync.shared.activate()
        ForecastAlertWatchBackgroundRefresh.schedule()
    }

    func handle(_ backgroundTasks: Set<WKRefreshBackgroundTask>) {
        Task {
            await ForecastAlertWatchBackgroundRefresh.handle(backgroundTasks)
        }
    }
}

#if DEBUG
#Preview {
    WatchForecastView(environment: .preview)
}
#endif

#endif
