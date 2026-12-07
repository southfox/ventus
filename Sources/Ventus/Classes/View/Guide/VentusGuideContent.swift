import Foundation

public struct VentusGuidePage: Identifiable, Hashable, Sendable {
    public let symbol: String
    public let title: String
    public let detail: String

    public var id: String { title }
}

public enum VentusGuideIllustration: Sendable {
    case welcome, header, grid, graph, models, rain, widget, sources, dashboard, overview, settings, mac
}

public enum VentusGuideChapter: String, CaseIterable, Identifiable, Hashable, Sendable {
    case welcome
    case dashboard
    case grid
    case graph
    case locations
    case models
    case overview
    case widgets
    case settings
    case rain
    case mac
    case dataSources

    public var id: String { rawValue }

    public init(viewMode: ForecastViewMode) {
        switch viewMode {
        case .dashboard: self = .dashboard
        case .grid: self = .grid
        case .graph: self = .graph
        case .overview: self = .overview
        }
    }

    public static var available: [VentusGuideChapter] {
        allCases.filter(\.isAvailable)
    }

    public static var indexChapters: [VentusGuideChapter] {
        available.filter { $0 != .welcome }
    }

    var isAvailable: Bool {
        switch self {
        case .mac:
#if os(macOS)
            return true
#else
            return false
#endif
        case .widgets:
#if os(iOS) || os(macOS) || os(watchOS)
            return true
#else
            return false
#endif
        default:
            return true
        }
    }

    public var title: String {
        switch self {
        case .welcome: "Welcome"
        case .locations: "Locations"
        case .dashboard: "Dashboard"
        case .grid: "Grid"
        case .graph: "Graph"
        case .models: "Forecast models"
        case .overview: "Overview"
        case .rain: "Rain"
        case .settings: "Settings"
        case .widgets: "Widgets & watches"
        case .mac: "Ventus on Mac"
        case .dataSources: "Data sources"
        }
    }

    public var symbol: String {
        switch self {
        case .welcome: "wind"
        case .locations: "mappin.and.ellipse"
        case .dashboard: "rectangle.3.group"
        case .grid: "tablecells"
        case .graph: "chart.xyaxis.line"
        case .models: "cpu"
        case .overview: "square.grid.2x2"
        case .rain: "cloud.rain"
        case .settings: "gearshape"
        case .widgets: "applewatch"
        case .mac: "macwindow"
        case .dataSources: "info.circle"
        }
    }

    public var summary: String {
        switch self {
        case .welcome: "What Ventus shows, and why forecasts can differ."
        case .locations: "Search, select and save locations."
        case .dashboard: "Select an hour and interpret conditions."
        case .grid: "Read values and expand model comparisons."
        case .graph: "Control layers and inspect forecasts."
        case .models: "Select models and understand Ventus Mix."
        case .overview: "Understand daily forecast insights."
        case .rain: "Amounts, missing data and model agreement."
        case .settings: "Personalize the forecast experience."
        case .widgets: "Install and configure glanceable forecasts."
        case .mac: "Windows, pointer and keyboard."
        case .dataSources: "Where the forecasts come from."
        }
    }

    public var illustration: VentusGuideIllustration {
        switch self {
        case .welcome: .welcome
        case .locations: .header
        case .dashboard: .dashboard
        case .grid: .grid
        case .graph: .graph
        case .models: .models
        case .overview: .overview
        case .rain: .rain
        case .settings: .settings
        case .widgets: .widget
        case .mac: .mac
        case .dataSources: .sources
        }
    }

    public var pages: [VentusGuidePage] {
        switch self {
        case .welcome:
            [
                .init(symbol: "wind", title: "What Ventus does", detail: "Ventus shows wind and weather forecasts for spots and places around the world, organized for a quick decision before you head out."),
                .init(symbol: "clock.arrow.circlepath", title: "Forecasts, not observations", detail: "Everything in Ventus is a forecast from numerical weather models. It isn't a measurement of the conditions right now, and it can be wrong."),
                .init(symbol: "square.stack.3d.up", title: "Why models differ", detail: "Each model covers its own area, at its own resolution, from its own run time. When models disagree, the forecast is less certain."),
            ]
        case .locations:
            [
                .init(symbol: "mappin.circle", title: "The location header", detail: "Dashboard, Grid and Graph share one header: the location name, its country and spot number or coordinates, when the forecast was updated, the local time, and a map button."),
                .init(symbol: "magnifyingglass", title: "Find a location", detail: "Tap the location name to open the location selector. Search, or use the filters All, Favorites, Map locations and Discover. Results are grouped into Your locations, Windguru spots and Geographic places."),
                .init(symbol: "checkmark.circle", title: "Confirm or cancel", detail: "Tap a location to select it, then Done to show it, or Cancel to keep the current one. A checkmark marks the selected location and a star a favorite."),
                .init(symbol: "star", title: "Save and manage", detail: "Viewing a location doesn't save it. Turn on Also save to Favorites or Also save to Map locations to keep it, and use Manage to rename, reorder or delete."),
                .init(symbol: "location", title: "Current location and map", detail: "With a Windguru PRO account you can use your current location or any point on the map. The header's map button shows the location on a map."),
            ]
        case .dashboard:
            [
                .init(symbol: "calendar", title: "Pick an hour", detail: "Use the date and hour controls to move through the forecast. The hour you choose stays selected in Grid and Graph."),
                .init(symbol: "thermometer.medium", title: "Current conditions", detail: "Temperature, sky and wind for the selected hour, with sunrise and sunset and, if turned on in Settings, the moon."),
                .init(symbol: "list.bullet.rectangle", title: "Weather details", detail: "Wind, gusts and direction, cloud cover, relative humidity, precipitation, sea level pressure, freezing level and, at the coast, waves, when the models provide them. Tap a blue unit label to change the unit."),
            ]
        case .grid:
            [
                .init(symbol: "tablecells", title: "Read the grid", detail: "Hours run across and forecast fields down. The labels stay in place while you scroll through the hours."),
                .init(symbol: "hand.tap", title: "Select an hour", detail: "Tap a column to select that hour. It is highlighted and shown in Dashboard and Graph."),
                .init(symbol: "paintpalette", title: "Colors and units", detail: "Stronger colors mean stronger wind, more rain or warmer temperatures. Tap a row label to change its unit."),
                .init(symbol: "square.stack.3d.up", title: "Compare models", detail: "Use Compare models to show each model's values under the mix, row by row, or Compare all to expand every field at once."),
            ]
        case .graph:
            [
                .init(symbol: "chart.xyaxis.line", title: "One timeline", detail: "Wind and gusts, clouds, temperature, rain and waves on one timeline, colored by wind strength."),
                .init(symbol: "line.3.horizontal.decrease.circle", title: "The legend", detail: "Tap a legend item to hide or show that layer. Touch and hold it to show only that layer. With a pointer on Mac or iPad, hover over an item for a description."),
                .init(symbol: "scope", title: "Inspect an hour", detail: "Tap the chart to see the values for that hour in a floating panel. Tap outside the panel to close it."),
            ]
        case .models:
            [
                .init(symbol: "cpu", title: "Atmospheric and marine", detail: "Atmospheric models forecast wind and weather; marine models forecast waves. The models offered depend on the location and your account."),
                .init(symbol: "checklist", title: "Choose models", detail: "Tap Forecast models, select tiles, or use Select all or Reset to defaults, then tap Done. Cancel discards the change. The grid's model list has the same reset."),
                .init(symbol: "circle.hexagongrid", title: "Ventus Mix", detail: "With several models selected, Ventus combines them into one forecast. Each hour is a weighted average of the models with data for that hour, using Windguru's default fine-tune weights."),
                .init(symbol: "exclamationmark.triangle", title: "Agreement isn't certainty", detail: "Models that agree can still be wrong, and a model that disagrees can be right. Compare the models when conditions matter."),
            ]
        case .overview:
            [
                .init(symbol: "square.grid.2x2", title: "Days at a glance", detail: "Overview shows current conditions and the days ahead in the large widget layout, with daily highs and lows."),
                .init(symbol: "text.alignleft", title: "Written summary", detail: "A short summary flags strong wind and chill, refreeze or ice risk, long rain or snow, temperature extremes and swell when they matter."),
                .init(symbol: "info.circle", title: "Its limits", detail: "The summary is built from the same forecast by fixed rules. It isn't written by a forecaster and doesn't know more than the forecast."),
            ]
        case .rain:
            [
                .init(symbol: "drop", title: "Amounts per hour", detail: "Rain is shown per hour, in millimeters or inches. Models that report three- or six-hour totals are spread evenly over those hours."),
                .init(symbol: "minus", title: "Missing isn't zero", detail: "Ventus never fills missing rain data with 0: an hour without data simply has no value. Rain below 0.1 mm shows as <0.1."),
                .init(symbol: "lessthanorequalto", title: "Rain from some models", detail: "When the mix is dry but some models forecast at least 0.1 mm, the grid shows ≤ and the largest of those amounts in grey."),
                .init(symbol: "slider.horizontal.3", title: "Rain settings", detail: "In Settings, Show rain model agreement adds the share of models forecasting at least 0.1 mm. It isn't a chance of rain. Rain in the mix chooses Median of models or Windguru fine-tune."),
            ]
        case .settings:
            [
                .init(symbol: "ruler", title: "Units", detail: "Change units for temperature, wind, pressure, precipitation, waves and freezing level from their labels in Dashboard and Grid."),
                .init(symbol: "circle.righthalf.filled", title: "Look and feel", detail: "Choose System, Light or Dark, a color theme, the forecast background animation and a preferred reading size."),
                .init(symbol: "rectangle.split.3x1", title: "Layout and hours", detail: "Choose the view Ventus opens with, Dashboard, Grid, Graph or Overview, and the forecast hour step: every hour, or every few hours for a longer view."),
                .init(symbol: "globe", title: "Language", detail: "System follows your device. Choose a language to use another one in Ventus only."),
                .init(symbol: "person.crop.circle", title: "Account", detail: "Signing in with Windguru is optional. A regular account brings your Windguru favorites. PRO adds your current location, any map coordinate and extra models where Windguru offers them."),
            ]
        case .widgets:
#if os(watchOS)
            Array(Self.widgetPages.suffix(2))
#else
            Self.widgetPages
#endif
        case .mac:
            [
                .init(symbol: "arrow.up.left.and.arrow.down.right", title: "Windows", detail: "Resize the window to see more hours and details side by side."),
                .init(symbol: "cursorarrow", title: "Pointer and keyboard", detail: "Scroll with a trackpad or mouse, hover over Graph legend items for a description, and press Esc to close sheets such as Help."),
            ]
        case .dataSources:
            [
                .init(symbol: "wind", title: "Powered by Windguru", detail: "Forecasts, spots and models come from Windguru, which compiles models from national weather services and other providers."),
                .init(symbol: "person.2.slash", title: "Independent", detail: "Ventus is an independently developed application and is not affiliated with or endorsed by Windguru or its forecast model providers."),
                .init(symbol: "exclamationmark.shield", title: "Check before you go", detail: "Forecasts can be wrong. Check official warnings and the conditions on site before you head out."),
            ]
        }
    }

    static var widgetPages: [VentusGuidePage] {
        [
            .init(symbol: "plus.square", title: "Add a widget", detail: Self.addWidgetDetail),
            .init(symbol: "mappin.and.ellipse", title: "Which location", detail: "Widgets show the location selected in Ventus."),
            .init(symbol: "arrow.clockwise", title: "Updates", detail: "The system decides when widgets update, so they can lag behind the app. Open Ventus to load the latest forecast."),
            .init(symbol: "applewatch", title: "Apple Watch", detail: "Open Ventus on Apple Watch for the selected hour, then Hours and Days. Choose the location on the watch; your Windguru account comes from your iPhone."),
            .init(symbol: "watchface.applewatch.case", title: "Complications and Smart Stack", detail: "Add Ventus to a watch face as a complication, or find it in the Smart Stack."),
        ]
    }

    private static var addWidgetDetail: String {
#if os(macOS)
        "Control-click the desktop, choose Edit Widgets, and add Ventus. Small, medium and large sizes are available."
#else
        "Touch and hold the Home Screen, tap Edit, then Add Widget, and choose Ventus. Small, medium and large sizes, extra large on iPad, and Lock Screen widgets are available."
#endif
    }
}
