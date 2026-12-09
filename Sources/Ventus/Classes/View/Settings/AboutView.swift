import Foundation
import SwiftUI

public struct AboutView: View {
    @Environment(\.dismiss) private var dismiss

    public init() {}

    public var body: some View {
        List {
            Section {
                HStack(spacing: 14) {
                    Image(systemName: "wind")
                        .font(.system(size: 36))
                        .foregroundStyle(.tint)
                        .frame(width: 52, height: 52)
                        .background(.tint.opacity(0.12), in: .rect(cornerRadius: 14))

                    VStack(alignment: .leading, spacing: 3) {
                        Text("Ventus")
                            .font(.title2.bold())
                        Text("Wind and weather forecasts")
                            .foregroundStyle(.secondary)
                    }
                }
                .padding(.vertical, 4)

                LabeledContent("Created by", value: "Javier Fuchs")
                LabeledContent("Version", value: versionDescription)
                CreditLink(destination: URL(string: "mailto:admin@ventus.ar")!) {
                    Label("admin@ventus.ar", systemImage: "envelope")
                }
                CreditLink(destination: VentusStoreLinks.website) {
                    Label("Ventus website", systemImage: "globe")
                }
                CreditLink(destination: URL(string: "https://github.com/southfox/ventus")!) {
                    Label("Ventus on GitHub", systemImage: "chevron.left.forwardslash.chevron.right")
                }
            }

            Section("Supported devices") {
                LabeledContent("Minimum Apple OS", value: "Version 26 or later")
                supportedDevice("macOS", symbol: "laptopcomputer")
                supportedDevice("iOS", symbol: "iphone")
                supportedDevice("iPadOS", symbol: "ipad")
                supportedDevice("watchOS", symbol: "applewatch")
            }

            Section {
                supportedDevice("Android phones and tablets", symbol: "candybarphone")
                supportedDevice("Wear OS", symbol: "watch.analog")
                if let googlePlay = VentusStoreLinks.googlePlay {
                    CreditLink(destination: googlePlay) {
                        Label("Get it on Google Play", systemImage: "arrow.down.app")
                    }
                }
            } header: {
                Text(VentusStoreLinks.googlePlay == nil ? LocalizedStringKey("Coming soon to Android") : LocalizedStringKey("Also on Android"))
            }

            Section("External libraries") {
                CreditLink(destination: URL(string: "https://github.com/airbnb/lottie-spm")!) {
                    Label {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Lottie")
                            Text("Animation framework by Airbnb")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                    } icon: {
                        Image(systemName: "play.rectangle")
                    }
                }
            }

            Section("Data sources") {
                CreditLink(destination: URL(string: "https://open-meteo.com")!) {
                    Label {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Weather data by Open-Meteo.com")
                            Text("Forecasts, waves and place search")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                    } icon: {
                        Image(systemName: "wind")
                    }
                }
                CreditLink(destination: URL(string: "https://creativecommons.org/licenses/by/4.0/")!) {
                    Label("Data license: CC BY 4.0", systemImage: "doc.text")
                }
                Text("Forecasts come from numerical weather models run by national weather services and other providers, such as NOAA, ECMWF, DWD, Environment and Climate Change Canada, Météo-France, the UK Met Office and JMA, served by Open-Meteo.com. Waves come from Open-Meteo's marine models. Grid and Compare models name the model behind each forecast. Ventus Mix is calculated by Ventus as an equal average of those models.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                Text("Ventus is an independently developed application and is not affiliated with or endorsed by Open-Meteo or its forecast model providers.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                Text("The MIT License covers the Ventus software only, not third-party weather data or trademarks.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            Section("Animation artwork") {
                CreditLink(destination: URL(string: "https://lottiefiles.com/d264bhmrid6j0w1s")!) {
                    Label {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Lottie – Adriana")
                            Text("Weather animations by Adriana Mandjarova")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                    } icon: {
                        Image(systemName: "heart")
                    }
                }
                Text("Thank you to Adriana Mandjarova for sharing these free Lottie weather animations.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)

                CreditLink(destination: URL(string: "https://lottiefiles.com/asadawan")!) {
                    Label {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Lottie – Asad")
                            Text("Weather animations by Asad Awan")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                    } icon: {
                        Image(systemName: "heart")
                    }
                }
                Text("Thank you to Asad Awan for sharing these free lottie weather animations.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }

            Section("Launch video") {
                CreditLink(destination: URL(string: "https://www.pexels.com/video/dramatic-storm-clouds-over-torres-del-paine-37271731/")!) {
                    Label {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Storm clouds over Torres del Paine")
                            Text("Video by Marek Piwnicki on Pexels")
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                    } icon: {
                        Image(systemName: "film")
                    }
                }
                CreditLink(destination: URL(string: "https://www.pexels.com/@marek-piwnicki-3907296/")!) {
                    Label("Marek Piwnicki on Pexels", systemImage: "person.crop.circle")
                }
                Text("Thank you to Marek Piwnicki for sharing this free video of Patagonia.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
        .navigationTitle("About")
#if os(macOS)
        .toolbar {
            ToolbarItem(placement: .cancellationAction) {
                Button("Close") { dismiss() }
                    .keyboardShortcut(.cancelAction)
            }
        }
#endif
        .trackScreenView("About")
    }

    private var versionDescription: String {
        versionDescription(from: Bundle.main.infoDictionary)
            ?? versionDescription(from: packageInfoDictionary)
            ?? "0.1.0"
    }

    private var packageInfoDictionary: [String: Any]? {
        guard let metadataURL = Bundle.module.url(forResource: "VentusPackageInfo", withExtension: "plist"),
              let metadataData = try? Data(contentsOf: metadataURL) else { return nil }
        return try? PropertyListSerialization.propertyList(from: metadataData, format: nil) as? [String: Any]
    }

    private func versionDescription(from metadata: [String: Any]?) -> String? {
        guard let version = metadata?["CFBundleShortVersionString"] as? String else { return nil }
        let build = metadata?["CFBundleVersion"] as? String
        guard let build, build != version else { return version }
        return "\(version) (\(build))"
    }

    @ViewBuilder
    private func supportedDevice(_ name: LocalizedStringKey, symbol: String) -> some View {
        Label(name, systemImage: symbol)
    }
}

#Preview {
    NavigationStack {
        AboutView()
    }
}
