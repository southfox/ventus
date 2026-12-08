//
//  WatchAboutView.swift
//  Ventus package
//

#if os(watchOS)
import SwiftUI

/// A deliberately compact About screen for the watch app.
struct WatchAboutView: View {
    var body: some View {
        List {
            Section {
                VStack(spacing: 5) {
                    Image(systemName: "wind")
                        .font(.title)
                        .foregroundStyle(.tint)
                    Text("Ventus").font(.headline)
                    Text("Wind and weather forecasts")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                }
                .frame(maxWidth: .infinity)

                LabeledContent("Version", value: versionDescription)
                CreditLink(destination: VentusStoreLinks.website) {
                    Label("Ventus website", systemImage: "globe")
                }
                CreditLink(destination: URL(string: "https://github.com/southfox/ventus")!) {
                    Label("Ventus on GitHub", systemImage: "chevron.left.forwardslash.chevron.right")
                }
            }
            Section {
                Text("Weather data by Open-Meteo.com")
                    .font(.footnote)
                Text("Ventus is an independently developed application and is not affiliated with or endorsed by Open-Meteo or its forecast model providers.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
            Section {
                Text(VentusStoreLinks.googlePlay == nil ? LocalizedStringKey("Coming soon to Android phones, tablets and Wear OS watches.") : LocalizedStringKey("Also on Android phones, tablets and Wear OS watches."))
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
        .navigationTitle("About")
    }

    private var versionDescription: String {
        let bundle = Bundle.main
        let version = bundle.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0.1.0"
        let build = bundle.object(forInfoDictionaryKey: "CFBundleVersion") as? String
        guard let build, build != version else { return version }
        return "\(version) (\(build))"
    }
}
#endif
