//
//  WindguruForecastGridView.swift
//  Ventus package
//
//  Created by Javier on 07/27/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

#if !os(watchOS)
import SwiftUI
#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

public struct WindguruForecastGridView: View {
    public let forecast: SpotForecast
    public let coordinateLocationName: String?
    @ObservedObject private var viewModel: ForecastDashboardViewModel
    public let availableModelIDs: [String]
    public let selectedModelIDs: [String]
    @Binding public var windDirectionDisplayMode: WindDirectionDisplayMode
    @Binding public var gridHourStep: Int
    private let showsLocationHeader: Bool
    private let onSelectLocation: () -> Void
    private let onShowMap: () -> Void
    private let onToggleModel: (String) -> Void
    private let onResetModels: (() -> Void)?
    private let onSelectHour: (String) -> Void
    private let onModelComparisonChanged: (Bool) -> Void

    @State private var expandedComparisonRows = Set<String>()
    @AppStorage(ForecastPrecipitationPreferences.agreementKey, store: ForecastPrecipitationPreferences.store)
    private var showsRainAgreement = false
    @State private var modelComparisonMode: ModelComparisonMode = .off
    @AppStorage("grid.showsCloudLayers") private var showsCloudLayers = false
    @AppStorage("grid.showsRowTitles") private var showsRowTitles = false
    @Environment(\.displayScale) private var displayScale
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.ventusTheme) private var theme
    @Environment(\.colorScheme) private var colorScheme
    @State private var scrollState = ForecastGridScrollState()
    @State private var displayedHoursCache = ForecastGridHoursCache()
#if os(iOS)
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @Environment(\.verticalSizeClass) private var verticalSizeClass
#endif
#if os(tvOS)
    @FocusState private var focusedGridHour: String?
#endif

    private var usesRoomyCollapsedColumn: Bool {
#if os(iOS)
        UIDevice.current.userInterfaceIdiom == .pad
#else
        true
#endif
    }

    private var usesCompactLayout: Bool {
#if os(iOS)
        horizontalSizeClass == .compact || isPhoneLandscape
#else
        false
#endif
    }

    private var isPhoneLandscape: Bool {
#if os(iOS)
        verticalSizeClass == .compact
#else
        false
#endif
    }

    private var locationHeader: ForecastLocationHeader {
        ForecastLocationHeader(
            locationName: forecast.locationDisplayName(coordinateLocationName: coordinateLocationName),
            onSelectLocation: onSelectLocation,
            onShowMap: onShowMap
        )
    }

    private var columnWidth: CGFloat {
#if os(tvOS)
        112
#else
        guard usesCompactLayout else { return 56 }
        switch dynamicTypeSize {
        case .xSmall, .small, .medium, .large:
            return 34
        case .xLarge, .xxLarge:
            return 40
        case .xxxLarge:
            return 46
        default:
            return 56
        }
#endif
    }

    public init(
        forecast: SpotForecast,
        coordinateLocationName: String? = nil,
        viewModel: ForecastDashboardViewModel,
        availableModelIDs: [String] = [],
        selectedModelIDs: [String] = [],
        windDirectionDisplayMode: Binding<WindDirectionDisplayMode>,
        gridHourStep: Binding<Int>,
        showsLocationHeader: Bool = true,
        onSelectLocation: @escaping () -> Void,
        onToggleModel: @escaping (String) -> Void,
        onResetModels: (() -> Void)? = nil,
        onSelectHour: @escaping (String) -> Void,
        onShowMap: @escaping () -> Void = {},
        onModelComparisonChanged: @escaping (Bool) -> Void = { _ in },
        showsModelComparisonInitially: Bool = false
    ) {
        self.forecast = forecast
        self.coordinateLocationName = coordinateLocationName
        _viewModel = ObservedObject(wrappedValue: viewModel)
        self.availableModelIDs = availableModelIDs
        self.selectedModelIDs = selectedModelIDs
        _windDirectionDisplayMode = windDirectionDisplayMode
        _gridHourStep = gridHourStep
        self.showsLocationHeader = showsLocationHeader
        self.onSelectLocation = onSelectLocation
        self.onShowMap = onShowMap
        self.onToggleModel = onToggleModel
        self.onResetModels = onResetModels
        self.onSelectHour = onSelectHour
        self.onModelComparisonChanged = onModelComparisonChanged
        _modelComparisonMode = State(initialValue: showsModelComparisonInitially ? .all : .off)
    }

    public var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if showsLocationHeader, !isPhoneLandscape {
                locationHeader
            }

            frozenGrid(scrollsVertically: true)
            ForecastGridModelSelector(
                modelSummaryTitle: forecast.forecast?.modelName ?? "Forecast model",
                modelIDs: availableModelIDs,
                selectedModelIDs: selectedModelIDs,
                modelNamesByID: viewModel.modelNamesByID,
                showsSelection: isModelComparisonEnabled || selectedModelIDs.count < 2,
                alwaysShowsOptions: isModelComparisonEnabled,
                onToggleComparison: comparisonToggleAction,
                isUpdating: viewModel.isLoading,
                updateFailed: viewModel.errorMessage != nil,
                locationKey: forecast.identifier ?? forecast.locationDisplayName(coordinateLocationName: coordinateLocationName),
                modelForecasts: viewModel.displayedModelForecasts,
                onReset: onResetModels,
                onToggle: onToggleModel
            )
        }
        .padding(.horizontal, 2)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .onChange(of: viewModel.displayedModelForecasts.count) { _, count in
            guard count < 2 else { return }
            modelComparisonMode = .off
            expandedComparisonRows = []
            onModelComparisonChanged(false)
        }
        .onAppear { onModelComparisonChanged(isModelComparisonEnabled) }
#if os(tvOS)
        .onChange(of: focusedGridHour) { _, hour in
            guard let hour else { return }
            selectHour(hour)
        }
#endif
        .forecastAccessibilityContainer(
            "Forecast grid for \(forecast.locationDisplayName(coordinateLocationName: coordinateLocationName))",
            hint: "Select an hour to inspect it. The forecast columns can scroll horizontally.",
            identifier: "forecast.grid"
        )
        .toolbar {
            if showsLocationHeader, isPhoneLandscape {
                ToolbarItem(placement: .principal) {
                    locationHeader
                }
            }
#if os(tvOS)
            ToolbarItemGroup(placement: .primaryAction) {
                if showsComparisonButton {
                    Button {
                        advanceModelComparisonMode()
                    } label: {
                        Image(systemName: modelComparisonMode.symbolName)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(modelComparisonMode.title.localized)
                    .opacity(isModelComparisonEnabled ? 1 : 0.6)
                }
            }
#endif
        }
    }

    private var hours: [String] {
        forecast.steppedForecastHours(anchorHour: forecast.currentForecastHour, step: gridHourStep)
    }

    private var displayedHours: [String] {
        let key = "\(ObjectIdentifier(forecast).hashValue)|\(gridHourStep)|\(forecast.currentForecastHour ?? "")"
        if displayedHoursCache.key == key { return displayedHoursCache.hours }
        let computed = computeDisplayedHours()
        displayedHoursCache.key = key
        displayedHoursCache.hours = computed
        displayedHoursCache.daySegments = computeDaySegments(for: computed)
        return computed
    }

    private var daySegments: [ForecastGridDaySegment] {
        _ = displayedHours
        return displayedHoursCache.daySegments
    }

    private var forecastCalendar: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = forecast.timezone
            ?? TimeZone(secondsFromGMT: forecast.gmtHourOffset * 3_600)
            ?? .current
        return calendar
    }

    private func computeDaySegments(for hours: [String]) -> [ForecastGridDaySegment] {
        let calendar = forecastCalendar
        var segments = [ForecastGridDaySegment]()
        for (index, hour) in hours.enumerated() {
            guard let date = displayDate(for: hour) else { continue }
            let day = calendar.startOfDay(for: date)
            if let last = segments.last, last.day == day {
                segments[segments.count - 1].endIndex = index + 1
            } else {
                segments.append(ForecastGridDaySegment(day: day, firstHour: hour, startIndex: index, endIndex: index + 1))
            }
        }
        return segments
    }

    private func isFirstHourOfDay(_ hour: String) -> Bool {
        daySegments.dropFirst().contains { $0.firstHour == hour }
    }

    private func dayTitle(_ date: Date, compact: Bool) -> String {
        var style = Date.FormatStyle(timeZone: forecastCalendar.timeZone).locale(AppLanguageStore.currentLocale)
        style = compact
            ? style.weekday(.abbreviated).month(.abbreviated).day()
            : style.weekday(.wide).month(.wide).day()
        return date.formatted(style)
    }

    private func computeDisplayedHours() -> [String] {
        let hours = self.hours
        guard hours.count > 1 else { return hours }

        var result = [String]()
        var displayedDaylightSymbols = Set<String>()
        var displayedMoonPhaseDays = Set<Date>()
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = forecast.timezone
            ?? TimeZone(secondsFromGMT: forecast.gmtHourOffset * 3_600)
            ?? .current
        if let firstDate = forecast.forecastDate(hour: hours.first) {
            displayedMoonPhaseDays.insert(calendar.startOfDay(for: firstDate))
        }
        result.reserveCapacity(hours.count + 8)
        for index in hours.indices {
            let previousHour = hours[index]
            result.append(previousHour)
            guard index < hours.count - 1,
                  let start = forecast.forecastDate(hour: previousHour),
                  let end = forecast.forecastDate(hour: hours[index + 1]),
                  start < end else { continue }

            let daylightEvents = forecast.insertingDaylightEvents(
                into: [previousHour, hours[index + 1]],
                date: { forecast.forecastDate(hour: $0) ?? .distantPast },
                make: { previous, next, eventDate, symbolName in
                    ForecastEventKey(symbolName: symbolName, date: eventDate, previousHour: previous, nextHour: next).encoded
                }
            ).compactMap(ForecastEventKey.decode).filter { event in
                displayedDaylightSymbols.insert(event.symbolName).inserted
            }

            let moonEvents = ForecastMoonCalendar.events(for: forecast, from: start, until: end).map {
                ForecastEventKey(symbolName: $0.symbolName, date: $0.date, previousHour: previousHour, nextHour: hours[index + 1])
            }

            // A moon phase is a day-level value, unlike moonrise/moonset. Put
            // it in its own event column at the first forecast hour of each
            // new local day, so its averaged data column behaves just like a
            // sunrise or sunset column.
            let moonPhaseEvents: [ForecastEventKey]
            let nextDay = calendar.startOfDay(for: end)
            if displayedMoonPhaseDays.insert(nextDay).inserted,
               let moon = ForecastMoonCalendar.info(for: forecast, on: end) {
                moonPhaseEvents = [
                    ForecastEventKey(
                        symbolName: moon.symbolName,
                        date: end,
                        previousHour: previousHour,
                        nextHour: hours[index + 1]
                    )
                ]
            } else {
                moonPhaseEvents = []
            }

            result += (daylightEvents + moonEvents + moonPhaseEvents)
                .sorted { $0.date < $1.date }
                .map(\.encoded)
        }
        return result
    }

    private var weather: Forecast? { forecast.forecast }
    private var hasWaveData: Bool {
        hours.contains { weather?.waveHeight(hh: $0) != nil }
    }
    private var hasWindChillData: Bool {
        forecast.availableForecastHours.contains { weather?.windChill(hh: $0) != nil }
    }

    private func weather(for source: SpotForecast?) -> Forecast? {
        source?.forecast ?? weather
    }

    private func hh(_ canonicalHour: String, source: SpotForecast?) -> String {
        source?.nativeHour(canonicalHour, relativeTo: forecast) ?? canonicalHour
    }

    @ViewBuilder
    private func frozenGrid(scrollsVertically: Bool) -> some View {
        if scrollsVertically {
            ZStack(alignment: .topLeading) {
                ScrollView(.vertical) {
                    gridBody(includesHeader: false)
                }
#if canImport(UIKit)
                .background(ScrollViewBounceDisabler())
#endif

                stickyGridHeader
            }
            .frame(maxHeight: .infinity, alignment: .top)
        } else {
            gridBody(includesHeader: true)
        }
    }

    private func gridBody(includesHeader: Bool) -> some View {
        HStack(alignment: .top, spacing: cellSpacing) {
            VStack(alignment: .leading, spacing: cellSpacing) {
                if includesHeader {
                    labelHeader
                } else {
                    Color.clear.frame(width: rowLabelWidth, height: gridHeaderHeight)
                }
                gridRows(in: .labels)
            }
            .frame(width: rowLabelWidth, alignment: .leading)
#if os(tvOS)
            .focusSection()
#endif

            ScrollView(.horizontal) {
                LazyHStack(alignment: .top, spacing: 0) {
                    ForEach(displayedHours, id: \.self) { hour in
                        forecastColumn(for: hour, includesHeader: includesHeader)
                    }
                }
                .scrollTargetLayout()
                .padding(.top, includesHeader ? 0 : gridHeaderHeight)
            }
            .scrollPosition(Bindable(scrollState).position)
            .scrollTargetBehavior(.viewAligned(limitBehavior: .never))
            .contentMargins(.zero, for: .scrollContent)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
#if canImport(UIKit)
            .background(ScrollViewBounceDisabler())
#endif
            .onScrollGeometryChange(for: CGFloat.self) { geometry in
                geometry.contentOffset.x
            } action: { _, offset in
                scrollState.offset = offset
            }
            .onScrollGeometryChange(for: CGFloat.self) { geometry in
                geometry.containerSize.width
            } action: { _, width in
                scrollState.viewportWidth = width
                scrollToSelectedHour(animated: false)
            }
        }
        .onAppear { scrollToSelectedHour(animated: false) }
        .onChange(of: viewModel.selectedHour) { _, _ in
            scrollToSelectedHour(animated: true)
        }
        .onChange(of: showsCloudLayers) { _, _ in realignGridContent() }
        .onChange(of: expandedComparisonRows) { _, _ in realignGridContent() }
        .onChange(of: modelComparisonMode) { _, _ in realignGridContent() }
        .padding(.bottom)
    }

    private func scrollToSelectedHour(animated: Bool) {
        guard let hour = viewModel.selectedHour ?? forecast.currentForecastHour,
              let index = displayedHours.firstIndex(of: hour),
              scrollState.hour != hour,
              scrollState.viewportWidth > 0 else { return }
        let viewportWidth = scrollState.viewportWidth
        let contentWidth = CGFloat(displayedHours.count) * columnWidth
        let centered = CGFloat(index) * columnWidth + columnWidth / 2 - viewportWidth / 2
        let x = min(max(centered, 0), max(contentWidth - viewportWidth, 0))
        scrollState.hour = hour
        DispatchQueue.main.async {
            withAnimation(animated ? .easeInOut(duration: 0.2) : nil) {
                scrollState.position.scrollTo(point: CGPoint(x: x, y: 0))
            }
        }
    }

    private func realignGridContent() {
        DispatchQueue.main.async {
            scrollState.position.scrollTo(point: CGPoint(x: scrollState.offset, y: 0))
        }
    }

    private func modelName(for source: SpotForecast) -> String {
        guard let modelID = source.model else { return source.forecast?.modelName ?? "Forecast model" }
        return viewModel.modelNamesByID[modelID] ?? source.forecast?.modelName ?? "Model \(modelID)"
    }

    private func toggleComparisonRow(_ id: String) {
        if modelComparisonMode == .all {
            modelComparisonMode = .selective
        }
        if expandedComparisonRows.contains(id) {
            expandedComparisonRows.remove(id)
        } else {
            expandedComparisonRows.insert(id)
        }
    }

    private var isModelComparisonEnabled: Bool {
        modelComparisonMode != .off
    }

    private var showsComparisonButton: Bool {
        viewModel.displayedModelForecasts.count > 1
    }

    private var comparisonButton: some View {
        Button {
            advanceModelComparisonMode()
        } label: {
            Image(systemName: modelComparisonMode.symbolName)
                .font(.caption.bold())
                .padding(6)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .foregroundStyle(isModelComparisonEnabled ? gridAccentColor : .secondary)
        .accessibilityLabel(modelComparisonMode.title.localized)
    }

    private var rowLabelAlignment: Alignment {
        displaysRowTitles ? .leading : .center
    }

    private var displaysRowTitles: Bool {
        showsRowTitles
    }

    private var comparisonRowIDs: Set<String> {
        var ids: Set<String> = [
            "windSpeed", "windGusts", "windDirection", "temperature", "temperatureReal", "windChill",
            "freezingLevel", "cloudCover", "precipitation", "pressure", "humidity"
        ]
        if hasWaveData {
            ids.formUnion(["waveHeight", "wavePeriod", "waveDirection"])
        }
        return ids
    }

    private var comparisonToggleAction: (() -> Void)? {
        guard showsComparisonButton else { return nil }
        return { toggleModelComparison() }
    }

    private func toggleModelComparison() {
        withAnimation(.easeInOut(duration: 0.2)) {
            if isModelComparisonEnabled {
                modelComparisonMode = .off
            } else {
                modelComparisonMode = .selective
            }
            expandedComparisonRows = []
        }
        onModelComparisonChanged(isModelComparisonEnabled)
    }

    private func advanceModelComparisonMode() {
        switch modelComparisonMode {
        case .off:
            modelComparisonMode = .selective
            expandedComparisonRows = []
        case .selective:
            modelComparisonMode = .all
            expandedComparisonRows = comparisonRowIDs
        case .all:
            modelComparisonMode = .off
            expandedComparisonRows = []
        }
        onModelComparisonChanged(isModelComparisonEnabled)
    }

    private var labelHeader: some View {
        Button {
            toggleRowTitles()
        } label: {
            VStack(alignment: .leading, spacing: 4) {
                Image(systemName: displaysRowTitles
                      ? "arrow.right.and.line.vertical.and.arrow.left"
                      : "arrow.left.and.line.vertical.and.arrow.right")
                    .font(.caption.bold())
                if displaysRowTitles, let lastUpdatedAt = viewModel.lastUpdatedAt {
                    VStack(alignment: .leading, spacing: 0) {
                        Text("Updated")
                        Text(updatedTimestamp(lastUpdatedAt))
                            .bold()
                    }
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                }
            }
            .padding(.horizontal, 4)
            .frame(width: rowLabelWidth, height: gridHeaderHeight, alignment: displaysRowTitles ? .leading : .center)
            .background(gridLabelBackground)
            .ventusGlassEffect(theme: theme, in: Rectangle())
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .foregroundStyle(displaysRowTitles ? gridAccentColor : .secondary)
        .accessibilityLabel(displaysRowTitles ? "Hide row titles" : "Show row titles")
        .highPriorityGesture(
            TapGesture().onEnded { toggleRowTitles() }
        )
#if !os(tvOS)
        .overlay(alignment: displaysRowTitles ? .topTrailing : .bottom) {
            if showsComparisonButton {
                comparisonButton
            }
        }
#endif
    }

    private func updatedTimestamp(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = AppLanguageStore.currentLocale
        formatter.setLocalizedDateFormatFromTemplate("ddMMHHmm")
        return formatter.string(from: date)
    }

    private func toggleRowTitles() {
        withAnimation(.easeInOut(duration: 0.2)) {
            showsRowTitles.toggle()
        }
    }

    private var timeHeader: some View {
        ForecastGridHourHeader(
            hours: displayedHours,
            columnWidth: columnWidth,
            columnSpacing: 0,
            height: gridHeaderHeight - dayBandHeight,
            day: day(for:),
            time: time(for:),
            weatherSymbols: weatherSymbols(for:),
            daylightSymbol: daylightSymbol(for:),
            precipitationAgreement: precipitationAgreement(for:),
            precipitationSymbol: precipitationSymbol(for:),
            daylightOverlay: daylightColumnOverlay(for:),
            selectedHour: viewModel.selectedHour,
            onSelectHour: selectHour,
            isCompact: usesCompactLayout,
            showsSymbols: !isPhoneLandscape,
            firstHoursOfDay: Set(daySegments.dropFirst().map(\.firstHour))
        )
    }

    private var stickyGridHeader: some View {
        HStack(spacing: cellSpacing) {
            Color.clear.frame(width: rowLabelWidth, height: gridHeaderHeight)

            VStack(spacing: 0) {
                ForecastGridDayBand(
                    state: scrollState,
                    segments: daySegments,
                    columnWidth: columnWidth,
                    height: dayBandHeight,
                    font: dayBandFont,
                    color: gridAccentColor,
                    usesCompactTitles: usesCompactLayout,
                    title: dayTitle(_:compact:)
                )
                .background(gridLabelBackground)
                Color.clear
                    .frame(maxWidth: .infinity)
                    .frame(height: gridHeaderHeight - dayBandHeight)
                    .overlay(alignment: .leading) {
                        timeHeader
                            .modifier(ForecastGridScrollOffset(state: scrollState))
                    }
                    .clipped()
            }
        }
        .overlay(alignment: .leading) {
            labelHeader
        }
        .frame(height: gridHeaderHeight)
        .background(pinnedGridHeaderBackground)
        .ventusGlassEffect(theme: theme, in: Rectangle())
        .zIndex(1)
    }

    private var dayBandHeight: CGFloat {
#if os(tvOS)
        36
#else
        isPhoneLandscape ? 16 : (usesCompactLayout ? 20 : 24)
#endif
    }

    private var dayBandFont: Font {
#if os(tvOS)
        .headline
#else
        isPhoneLandscape ? .caption2.weight(.semibold) : (usesCompactLayout ? .caption.weight(.semibold) : .subheadline.weight(.semibold))
#endif
    }

    private enum GridColumn {
        case labels
        case value(String)
    }

    private struct ForecastEventKey {
        let symbolName: String
        let date: Date
        let previousHour: String
        let nextHour: String

        private static let prefix = "event:"

        var encoded: String { "\(Self.prefix)\(symbolName):\(Int(date.timeIntervalSince1970)):\(previousHour):\(nextHour)" }

        static func decode(_ key: String) -> ForecastEventKey? {
            guard key.hasPrefix(prefix) else { return nil }
            let parts = key.dropFirst(prefix.count).split(separator: ":", omittingEmptySubsequences: false).map(String.init)
            guard parts.count == 4, let timestamp = TimeInterval(parts[1]) else { return nil }
            return ForecastEventKey(symbolName: parts[0], date: Date(timeIntervalSince1970: timestamp), previousHour: parts[2], nextHour: parts[3])
        }
    }

    private enum ModelComparisonMode {
        case off
        case selective
        case all

        var title: String {
            switch self {
            case .off: "Compare models"
            case .selective: "Compare all"
            case .all: "Stop comparing"
            }
        }

        var symbolName: String {
            switch self {
            case .off: "square.stack.3d.up"
            case .selective: "rectangle.expand.vertical"
            case .all: "rectangle.compress.vertical"
            }
        }
    }

    @ViewBuilder private func gridRows(in column: GridColumn) -> some View {
        gridRow(id: "windSpeed", label: unitLabel("Wind speed (\(viewModel.windSpeedUnit.label))", icon: "wind", selection: $viewModel.windSpeedUnit, unitLabel: \.label), values: { windSpeed($0) }, comparisonValues: { windSpeed($1, source: $0) }, background: windColor, in: column)
        gridRow(id: "windGusts", label: unitLabel("Wind gusts (\(viewModel.windSpeedUnit.label))", icon: "wind.circle.fill", selection: $viewModel.windSpeedUnit, unitLabel: \.label), values: { windGusts($0) }, comparisonValues: { windGusts($1, source: $0) }, background: gustColor, in: column)
        gridRow(id: "windDirection", label: windDirectionLabel, values: { windDirection($0) }, comparisonValues: { windDirection($1, source: $0) }, in: column)
        gridRow(id: "temperature", label: unitLabel("Temperature (\(viewModel.temperatureUnit.label))", icon: "thermometer.medium", selection: $viewModel.temperatureUnit, unitLabel: \.label), values: { temperature($0) }, comparisonValues: { temperature($1, source: $0) }, background: temperatureColor, in: column)
        gridRow(id: "temperatureReal", label: unitLabel("Real temperature (\(viewModel.temperatureUnit.label))", icon: "thermometer.variable.and.figure", selection: $viewModel.temperatureUnit, unitLabel: \.label), values: { temperatureReal($0) }, comparisonValues: { temperatureReal($1, source: $0) }, background: temperatureColor, in: column)
        if hasWindChillData {
            gridRow(id: "windChill", label: unitLabel("Wind chill (\(viewModel.temperatureUnit.label))", icon: "thermometer.snowflake", selection: $viewModel.temperatureUnit, unitLabel: \.label), values: { windChill($0) }, comparisonValues: { windChill($1, source: $0) }, background: temperatureColor, in: column)
        }
        gridRow(id: "freezingLevel", label: unitLabel("0° isotherm (\(viewModel.freezingLevelUnit.label))", icon: "snowflake", selection: $viewModel.freezingLevelUnit, unitLabel: \.label), values: { freezingLevel($0) }, comparisonValues: { freezingLevel($1, source: $0) }, in: column)
        cloudRows(in: column)
        gridRow(id: "precipitation", label: unitLabel("Precip. (\(viewModel.precipitationUnit.label)/1h)", icon: "cloud.rain", selection: $viewModel.precipitationUnit, unitLabel: \.label), values: { precipitation($0) }, comparisonValues: { precipitation($1, source: $0) }, background: precipitationColor, in: column)
        gridRow(id: "pressure", label: unitLabel("Pressure (\(viewModel.pressureUnit.label))", icon: "gauge.medium", selection: $viewModel.pressureUnit, unitLabel: \.label), values: { pressure($0) }, comparisonValues: { pressure($1, source: $0) }, background: pressureColor, in: column)
        gridRow(id: "humidity", label: rowLabel("Humidity (%)", icon: "humidity"), values: { humidity($0) }, comparisonValues: { humidity($1, source: $0) }, background: humidityColor, in: column)
        if hasWaveData {
            gridRow(id: "waveHeight", label: unitLabel("Wave (\(viewModel.waveHeightUnit.label))", icon: "water.waves", selection: $viewModel.waveHeightUnit, unitLabel: \.label), values: { waveHeight($0) }, comparisonValues: { waveHeight($1, source: $0) }, background: waveColor, in: column)
            gridRow(id: "wavePeriod", label: rowLabel("Wave period (s)", icon: "waveform"), values: { wavePeriod($0) }, comparisonValues: { wavePeriod($1, source: $0) }, background: wavePeriodColor, in: column)
            gridRow(id: "waveDirection", label: rowLabel("Wave direction", icon: "location.north.line"), values: { waveDirection($0) }, comparisonValues: { waveDirection($1, source: $0) }, in: column)
        }
    }

    @ViewBuilder private func gridRow<Label: View>(
        id: String,
        label: Label,
        values: @escaping (String) -> GridCell,
        comparisonValues: @escaping (SpotForecast, String) -> GridCell,
        showsComparisonControl: Bool = true,
        background: @escaping (GridCell) -> Color = { _ in .clear },
        in column: GridColumn
    ) -> some View {
        let isExpanded = expandedComparisonRows.contains(id)
        let titleHeight = gridRowHeight
        switch column {
        case .labels:
            VStack(spacing: cellSpacing) {
                HStack(alignment: .center, spacing: 4) {
                    if showsComparisonControl, isModelComparisonEnabled, viewModel.displayedModelForecasts.count > 1 {
                        Button {
                            toggleComparisonRow(id)
                        } label: {
                            Image(systemName: isExpanded ? "rectangle.compress.vertical" : "rectangle.expand.vertical")
                        }
                        .buttonStyle(.plain)
                        .foregroundStyle(gridAccentColor)
                    }
                    label
                        .lineLimit(2)
                        .multilineTextAlignment(.leading)
                        .fixedSize(horizontal: false, vertical: true)
                        .frame(maxWidth: .infinity, alignment: rowLabelAlignment)
                }
                .font(gridRowTitleFont)
                .padding(.horizontal, 2)
                .frame(width: rowLabelWidth, height: titleHeight, alignment: displaysRowTitles ? .leading : .center)
                .background(gridLabelBackground)

                if isExpanded {
                    ForEach(Array(viewModel.displayedModelForecasts.enumerated()), id: \.offset) { _, source in
                        Text(modelName(for: source))
                            .font(.caption2)
                            .lineLimit(1)
                            .padding(.horizontal, 2)
                            .frame(width: rowLabelWidth, height: comparisonRowHeight, alignment: displaysRowTitles ? .leading : .center)
                            .background(gridLabelBackground)
                    }
                }
            }
        case .value(let hour):
            VStack(spacing: cellSpacing) {
                forecastValueCell(hour: hour, values: values, background: background)
                if isExpanded {
                    ForEach(Array(viewModel.displayedModelForecasts.enumerated()), id: \.offset) { _, source in
                        forecastValueCell(
                            hour: hour,
                            values: { comparisonValues(source, $0) },
                            background: background,
                            height: comparisonRowHeight
                        )
                    }
                }
            }
        }
    }

    @ViewBuilder private func cloudRows(in column: GridColumn) -> some View {
        if showsCloudLayers {
            cloudLayerRows(in: column)
        } else {
            gridRow(id: "cloudCover", label: cloudCoverLabel("Cloud cover (%)"), values: { cloudCover($0) }, comparisonValues: { cloudCover($1, source: $0) }, background: cloudColor, in: column)
        }
    }

    @ViewBuilder private func cloudLayerRows(in column: GridColumn) -> some View {
        let isComparisonExpanded = expandedComparisonRows.contains("cloudCover")
        let titleHeight = gridRowHeight * 3 + cellSpacing * 2
        switch column {
        case .labels:
            VStack(spacing: cellSpacing) {
                HStack(spacing: 4) {
                    if isModelComparisonEnabled, viewModel.displayedModelForecasts.count > 1 {
                        Button {
                            toggleComparisonRow("cloudCover")
                        } label: {
                            Image(systemName: isComparisonExpanded ? "rectangle.compress.vertical" : "rectangle.expand.vertical")
                        }
                        .buttonStyle(.plain)
                        .foregroundStyle(gridAccentColor)
                    }

                    Button {
                        showsCloudLayers.toggle()
                    } label: {
                        HStack(spacing: 4) {
                            cloudToggleIcon
                            if displaysRowTitles {
                                VStack(alignment: .leading, spacing: 0) {
                                    Text("Cloud cover (%)")
                                    Text("high / mid / low")
                                }
                                .lineLimit(1)
                                .minimumScaleFactor(usesCompactLayout ? 0.75 : 1)
                            }
                        }
                        .foregroundStyle(gridAccentColor)
                        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: rowLabelAlignment)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Cloud cover")
                    .accessibilityHint("Shows total cloud cover")
#if os(tvOS)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: rowLabelAlignment)
                    .contentShape(Rectangle())
#endif
                }
                .font(gridRowTitleFont)
                .padding(.horizontal, 2)
                .frame(width: rowLabelWidth, height: titleHeight, alignment: displaysRowTitles ? .leading : .center)
                .background(gridLabelBackground)

                if isComparisonExpanded {
                    ForEach(Array(viewModel.displayedModelForecasts.enumerated()), id: \.offset) { _, source in
                        HStack {
                            Text(modelName(for: source))
                                .lineLimit(1)
                            Spacer(minLength: 0)
                        }
                        .font(.caption2)
                        .padding(.horizontal, 8)
                        .frame(width: rowLabelWidth, height: comparisonRowHeight * 3 + cellSpacing * 2, alignment: .leading)
                        .background(gridLabelBackground)
                    }
                }
            }
        case .value(let hour):
            VStack(spacing: cellSpacing) {
                cloudLayerValueRows(hour: hour)

                if isComparisonExpanded {
                    ForEach(Array(viewModel.displayedModelForecasts.enumerated()), id: \.offset) { _, source in
                        cloudLayerValueRows(hour: hour, source: source, height: comparisonRowHeight)
                    }
                }
            }
        }
    }

    @ViewBuilder private func cloudLayerValueRows(
        hour: String,
        source: SpotForecast? = nil,
        height: CGFloat? = nil
    ) -> some View {
        forecastValueCell(hour: hour, values: { cloudCoverHigh($0, source: source) }, background: cloudColor, height: height)
        forecastValueCell(hour: hour, values: { cloudCoverMid($0, source: source) }, background: cloudColor, height: height)
        forecastValueCell(hour: hour, values: { cloudCoverLow($0, source: source) }, background: cloudColor, height: height)
    }

    private func hourColumn(for hour: String) -> some View {
        VStack(spacing: cellSpacing) {
            gridRows(in: .value(hour))
        }
        .frame(width: columnWidth)
    }

    private func forecastColumn(for hour: String, includesHeader: Bool) -> some View {
        VStack(spacing: cellSpacing) {
            if includesHeader {
#if os(tvOS)
                ForecastGridHourCell(
                    hour: hour,
                    columnWidth: columnWidth,
                    height: gridHeaderHeight,
                    day: day(for:),
                    time: time(for:),
                    weatherSymbols: weatherSymbols(for:),
                    daylightSymbol: daylightSymbol(for:),
                    precipitationAgreement: precipitationAgreement(for:),
                    precipitationSymbol: precipitationSymbol(for:),
                    daylightOverlay: daylightColumnOverlay(for:),
                    isSelected: viewModel.selectedHour == hour,
                    onSelect: selectHour,
                    focusedHour: $focusedGridHour
                )
#else
                ForecastGridHourCell(
                    hour: hour,
                    columnWidth: columnWidth,
                    height: gridHeaderHeight,
                    day: day(for:),
                    time: time(for:),
                    weatherSymbols: weatherSymbols(for:),
                    daylightSymbol: daylightSymbol(for:),
                    precipitationAgreement: precipitationAgreement(for:),
                    precipitationSymbol: precipitationSymbol(for:),
                    daylightOverlay: daylightColumnOverlay(for:),
                    isSelected: viewModel.selectedHour == hour,
                    onSelect: selectHour,
                    isCompact: usesCompactLayout,
                    showsSymbols: !isPhoneLandscape
                )
#endif
            }
            hourColumn(for: hour)
        }
        .overlay(alignment: .leading) {
            if isFirstHourOfDay(hour) {
                Rectangle()
                    .fill(gridAccentColor.opacity(0.45))
                    .frame(width: 1)
            }
        }
    }

    private func forecastValueCell(
        hour: String,
        values: @escaping (String) -> GridCell,
        background: @escaping (GridCell) -> Color,
        height: CGFloat? = nil
    ) -> some View {
        let cell = values(hour)
        let cellHeight = height ?? gridRowHeight
        let isSelected = viewModel.selectedHour == hour
#if os(tvOS)
        return Text(cell.text)
            .font(cell.isDirection ? .title3 : (cell.isSnow || isSelected ? .body.bold() : .body))
            .monospacedDigit()
            .foregroundStyle(cell.isSnow ? .blue : (cell.isHint ? .secondary : .primary))
            .frame(width: columnWidth, height: cellHeight)
            .background(background(cell))
            .focusable(false)
#else
        return Text(cell.text)
            .font(valueFont(for: cell, isSelected: isSelected))
            .lineLimit(1)
            .minimumScaleFactor(0.6)
            .monospacedDigit()
            .foregroundStyle(cell.isSnow ? .blue : (cell.isHint ? .secondary : .primary))
            .frame(width: max(0, columnWidth - 2))
            .frame(width: columnWidth, height: cellHeight)
            .background(background(cell))
            .accessibilityAddTraits(isSelected ? .isSelected : [])
#endif
    }

    @ViewBuilder
    private func unitLabel<Unit>(
        _ title: LocalizedStringKey,
        icon: String,
        selection: Binding<Unit>,
        unitLabel: @escaping (Unit) -> String
    ) -> some View where Unit: CaseIterable & Identifiable & Hashable, Unit.AllCases: RandomAccessCollection, Unit.AllCases.Element == Unit {
        ForecastUnitSelector(title, selection: selection, unitTitle: unitLabel) {
            rowLabel(title, icon: icon, isInteractive: true)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: rowLabelAlignment)
                .contentShape(Rectangle())
        }
    }

    private var windDirectionLabel: some View {
        Button {
            windDirectionDisplayMode = windDirectionDisplayMode.next
        } label: {
            rowLabel("Wind direction (\(windDirectionDisplayMode.indicator))", icon: "location.north.line", isInteractive: true)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: rowLabelAlignment)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
#if os(tvOS)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: rowLabelAlignment)
        .contentShape(Rectangle())
#endif
    }

    private func cloudCoverLabel(_ title: LocalizedStringKey, showsIcon: Bool = true) -> some View {
        Button {
            showsCloudLayers.toggle()
        } label: {
            if showsIcon {
                HStack(spacing: 4) {
                    cloudToggleIcon
                    if displaysRowTitles {
                        Text(title)
                            .lineLimit(usesCompactLayout ? 1 : 2)
                            .minimumScaleFactor(usesCompactLayout ? 0.75 : 1)
                    }
                }
                .foregroundStyle(gridAccentColor)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: rowLabelAlignment)
                .contentShape(Rectangle())
            } else {
                Text(title)
                    .foregroundStyle(gridAccentColor)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: rowLabelAlignment)
                    .contentShape(Rectangle())
            }
        }
        .buttonStyle(.plain)
#if os(tvOS)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: rowLabelAlignment)
        .contentShape(Rectangle())
#endif
        .help("Cloud cover")
        .accessibilityLabel("Cloud cover")
        .accessibilityHint(showsCloudLayers ? "Shows total cloud cover" : "Shows high, mid, and low cloud cover")
    }

    private func rowLabel(
        _ title: LocalizedStringKey,
        icon: String,
        isInteractive: Bool = false
    ) -> some View {
        Group {
            if displaysRowTitles {
                HStack(spacing: 4) {
                    rowIcon(icon)
                    Text(title)
                        .lineLimit(usesCompactLayout ? 1 : 2)
                        .minimumScaleFactor(usesCompactLayout ? 0.75 : 1)
                }
            } else {
                rowIcon(icon)
            }
        }
        .foregroundStyle(isInteractive ? gridAccentColor : Color.primary)
        .help(title)
    }

    @ViewBuilder private var cloudToggleIcon: some View {
        let arrow = showsCloudLayers ? "arrow.down.and.line.horizontal.and.arrow.up" : "arrow.up.and.down"
        if displaysRowTitles {
            HStack(spacing: 2) {
                rowIcon("cloud.fill")
                Image(systemName: arrow)
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(gridAccentColor)
            }
        } else {
            VStack(spacing: 1) {
                rowIcon("cloud.fill")
                Image(systemName: arrow)
                    .font(.system(size: usesRoomyCollapsedColumn ? 10 : 8, weight: .bold))
                    .foregroundStyle(gridAccentColor)
            }
        }
    }

    @ViewBuilder private func rowIcon(_ name: String) -> some View {
        if displaysRowTitles {
            Image(systemName: name)
                .foregroundColor(.blue)
                .frame(width: usesCompactLayout ? 14 : 16, alignment: .center)
        } else {
            Image(systemName: name)
                .font(.system(size: usesRoomyCollapsedColumn ? 19 : 16))
                .foregroundColor(.blue)
                .frame(width: usesRoomyCollapsedColumn ? 24 : 20, alignment: .center)
        }
    }

    private var rowLabelWidth: CGFloat {
#if os(tvOS)
        return displaysRowTitles ? 250 : 64
#else
        guard displaysRowTitles else {
            if usesRoomyCollapsedColumn {
                return isModelComparisonEnabled ? 88 : 72
            }
            return isModelComparisonEnabled ? 60 : 44
        }
        if usesCompactLayout {
            switch dynamicTypeSize {
            case .xSmall, .small, .medium, .large:
                return 140
            case .xLarge, .xxLarge:
                return 160
            case .xxxLarge:
                return 180
            default:
                break
            }
        }
        switch dynamicTypeSize {
        case .accessibility1, .accessibility2:
            return 208
        case .accessibility3, .accessibility4, .accessibility5:
            return 240
        case .xxxLarge:
            return 180
        default:
            return 152
        }
#endif
    }
    private var gridHeaderHeight: CGFloat {
#if os(tvOS)
        146
#else
        isPhoneLandscape ? 52 : (usesCompactLayout ? 70 : 86)
#endif
    }
    private var gridRowHeight: CGFloat {
#if os(tvOS)
        52
#else
        if usesCompactLayout {
            switch dynamicTypeSize {
            case .xSmall, .small, .medium, .large:
                return 22
            case .xLarge, .xxLarge:
                return 26
            case .xxxLarge:
                return 30
            default:
                break
            }
        }
        switch dynamicTypeSize {
        case .xSmall, .small, .medium, .large:
            return 30
        case .xLarge, .xxLarge:
            return 38
        case .xxxLarge:
            return 46
        case .accessibility1, .accessibility2:
            return 60
        case .accessibility3, .accessibility4, .accessibility5:
            return 78
        @unknown default:
            return 46
        }
#endif
    }
    private var comparisonRowHeight: CGFloat {
#if os(tvOS)
        42
#else
        switch dynamicTypeSize {
        case .accessibility1, .accessibility2:
            return 36
        case .accessibility3, .accessibility4, .accessibility5:
            return 44
        case .xxxLarge:
            return 30
        default:
            return usesCompactLayout ? 20 : 24
        }
#endif
    }
    private var cellSpacing: CGFloat { 1 / displayScale }
    private var gridRowTitleFont: Font {
#if os(tvOS)
        .caption2
#else
        usesCompactLayout || theme == .sunset ? .caption2 : .caption
#endif
    }
    private func valueFont(for cell: GridCell, isSelected: Bool = false) -> Font {
        if cell.isDirection {
            let font: Font = usesCompactLayout ? .footnote : .title3
            return isSelected ? font.bold() : font
        }
        let font: Font = usesCompactLayout ? .caption2 : .caption
        return cell.isSnow || isSelected ? font.bold() : font
    }
    private var gridAccentColor: Color { theme.accentColor(for: colorScheme) }
    @ViewBuilder private var gridLabelBackground: some View {
        Group {
            if theme.usesMaterial {
                Rectangle().fill(.thinMaterial)
            } else {
                Color.primary.opacity(colorScheme == .dark ? 0.14 : 0.06)
            }
        }
        .overlay(alignment: .trailing) {
            Rectangle()
                .fill(Color.primary.opacity(colorScheme == .dark ? 0.18 : 0.10))
                .frame(width: 1)
        }
    }
    @ViewBuilder private var pinnedGridHeaderBackground: some View {
        if theme.usesMaterial {
            Rectangle().fill(.regularMaterial)
        } else if theme != .system {
            theme.backgroundColor(for: colorScheme)
        } else {
#if os(iOS) || os(visionOS)
            Color(uiColor: .systemBackground)
#elseif os(tvOS)
            Color.black.opacity(0.9)
#elseif canImport(AppKit)
            Color(nsColor: .windowBackgroundColor)
#else
            Color.primary.opacity(0.1)
#endif
        }
    }

    private func displayDate(for hour: String) -> Date? {
        if let event = ForecastEventKey.decode(hour) { return event.date }
        return forecast.forecastDate(hour: hour)
    }

    private func day(for hour: String) -> String {
        guard let date = displayDate(for: hour) else { return "" }
        let timeZone = forecastCalendar.timeZone
        guard usesCompactLayout else { return date.forecastShortWeekdayAndDay(timeZone: timeZone) }
        let locale = AppLanguageStore.currentLocale
        var weekdayStyle = Date.FormatStyle.dateTime.weekday(.short).locale(locale)
        weekdayStyle.timeZone = timeZone
        var dayStyle = Date.FormatStyle.dateTime.day().locale(locale)
        dayStyle.timeZone = timeZone
        let weekday = date.formatted(weekdayStyle)
            .trimmingCharacters(in: CharacterSet(charactersIn: "."))
        return "\(weekday.prefix(1).uppercased(with: locale))\(weekday.dropFirst().lowercased(with: locale))\n\(date.formatted(dayStyle))"
    }

    private func time(for hour: String) -> String {
        guard let date = displayDate(for: hour) else { return hour }
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.timeZone = forecastCalendar.timeZone
        if ForecastEventKey.decode(hour) != nil {
            formatter.dateFormat = "HH:mm"
            return formatter.string(from: date)
        }
        formatter.dateFormat = "HH"
        return "\(formatter.string(from: date))h"
    }

    private func daylightColumnOverlay(for hour: String) -> Color {
        guard ForecastEventKey.decode(hour) == nil, let date = forecast.forecastDate(hour: hour) else { return .clear }
        switch forecast.daylightPhase(at: date) {
        case .night:
            return .black.opacity(theme.usesMaterial ? 0.22 : 0.30)
        case .daylight:
            return .clear
        }
    }

    private func daylightSymbol(for hour: String) -> String? {
        ForecastEventKey.decode(hour)?.symbolName
    }

    private func weatherSymbols(for hour: String) -> [String] {
        let sourceHour: String
        if let event = ForecastEventKey.decode(hour) {
            guard event.symbolName.hasPrefix("moonphase.") else { return [] }
            sourceHour = event.nextHour
        } else {
            sourceHour = hour
        }
        return forecast.weatherSymbolNames(hour: sourceHour).filter { symbol in
            !symbol.contains("rain") &&
            !symbol.contains("drizzle") &&
            !symbol.contains("snow") &&
            !symbol.contains("sleet")
        }
    }

    private func precipitationAgreement(for hour: String) -> ForecastPrecipitationAgreement? {
        guard showsRainAgreement else { return nil }
        if let event = ForecastEventKey.decode(hour) {
            guard event.symbolName.hasPrefix("moonphase.") else { return nil }
            return viewModel.displayedModelForecasts.precipitationAgreement(hour: event.nextHour, relativeTo: forecast)
        }
        return viewModel.displayedModelForecasts.precipitationAgreement(hour: hour, relativeTo: forecast)
    }

    private func precipitationSymbol(for hour: String) -> String {
        let sourceHour = ForecastEventKey.decode(hour)?.nextHour ?? hour
        return switch forecast.precipitationPhase(hh: sourceHour) {
        case .rain: "cloud.rain.fill"
        case .sleet: "cloud.sleet.fill"
        case .snow: "snowflake"
        }
    }

    private func selectHour(_ hour: String) {
        if let event = ForecastEventKey.decode(hour) {
            onSelectHour(event.previousHour)
        } else {
            onSelectHour(hour)
        }
    }

    private func averagedRaw(_ hour: String, source: SpotForecast?, raw: (String) -> Double?) -> Double? {
        if let event = ForecastEventKey.decode(hour) {
            let values = [event.previousHour, event.nextHour].compactMap { raw(hh($0, source: source)) }
            guard !values.isEmpty else { return nil }
            return values.reduce(0, +) / Double(values.count)
        }
        return raw(hh(hour, source: source))
    }

    private func windSpeed(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.windSpeed(hh: $0) }),
              let converted = Knots(value).value(in: viewModel.windSpeedUnit) else { return .empty }
        return GridCell(value: converted, text: number(converted), colorValue: value * 1.852)
    }

    private func windGusts(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.windGustsKnots(hh: $0) }), let converted = Knots(value).value(in: viewModel.windSpeedUnit) else { return .empty }
        return GridCell(value: converted, text: number(converted), colorValue: value * 1.852)
    }

    private func windDirection(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let direction = averagedRaw(hour, source: source, raw: { weather(for: source)?.windDirection(hh: $0) }) else { return .empty }
        return GridCell(value: direction, text: windDirectionText(direction), isDirection: windDirectionDisplayMode == .arrow)
    }

    private func temperature(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.temperature(hh: $0) }) else { return .empty }
        let converted = Temperature(celsius: value).value(in: viewModel.temperatureUnit)
        return GridCell(value: converted, text: number(converted), colorValue: value)
    }

    private func temperatureReal(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.temperatureReal(hh: $0) }) else { return .empty }
        let converted = Temperature(celsius: value).value(in: viewModel.temperatureUnit)
        return GridCell(value: converted, text: number(converted), colorValue: value)
    }

    private func windChill(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.windChill(hh: $0) }) else { return .empty }
        let converted = Temperature(celsius: value).value(in: viewModel.temperatureUnit)
        return GridCell(value: converted, text: number(converted), colorValue: value)
    }

    private func freezingLevel(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.freezingLevelHeightInMeters(hh: $0) }) else { return .empty }
        let converted = FreezingLevel(meters: value).value(in: viewModel.freezingLevelUnit)
        let text = usesCompactLayout && abs(converted) >= 1_000
            ? "\(number(converted / 1_000, precision: 1))k"
            : number(converted, precision: 0)
        return GridCell(value: converted, text: text)
    }

    private func cloudCover(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.cloudCoverTotal(hh: $0).map(Double.init) }) else { return .blank }
        return GridCell(value: value, text: percentageText(value))
    }

    private func cloudCoverHigh(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.cloudCoverHigh(hh: $0).map(Double.init) }) else { return .blank }
        return GridCell(value: value, text: percentageText(value))
    }

    private func cloudCoverMid(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.cloudCoverMid(hh: $0).map(Double.init) }) else { return .blank }
        return GridCell(value: value, text: percentageText(value))
    }

    private func cloudCoverLow(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.cloudCoverLow(hh: $0).map(Double.init) }) else { return .blank }
        return GridCell(value: value, text: percentageText(value))
    }

    private func precipitation(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        if let event = ForecastEventKey.decode(hour) {
            let a = precipitation(event.previousHour, source: source)
            let b = precipitation(event.nextHour, source: source)
            guard let av = a.value, let bv = b.value else { return .blank }
            let averaged = (av + bv) / 2
            return GridCell(
                value: averaged,
                text: precipitationText(averaged),
                colorValue: ((a.colorValue ?? av) + (b.colorValue ?? bv)) / 2,
                isSnow: a.isSnow || b.isSnow,
                usesAccumulatedPrecipitation: a.usesAccumulatedPrecipitation || b.usesAccumulatedPrecipitation
            )
        }
        let resolvedHour = hh(hour, source: source)
        let display = ForecastPrecipitationDisplay.make(
            millimetersPerHour: weather(for: source)?.precipitationPerHour(hh: resolvedHour),
            ceilingMillimetersPerHour: source == nil ? weather?.precipitationCeilingPerHour(hh: resolvedHour) : nil,
            unit: viewModel.precipitationUnit,
            format: { value, precision in number(value, precision: precision) }
        )
        let millimeters = weather(for: source)?.precipitationPerHour(hh: resolvedHour) ?? 0
        let phase = (source ?? forecast).precipitationPhase(hh: resolvedHour)
        switch display.kind {
        case .unavailable:
            return .empty
        case .otherModels:
            return GridCell(value: 0, text: display.text, colorValue: 0, isHint: true)
        case .none, .trace, .amount:
            return GridCell(
                value: display.value,
                text: display.text,
                colorValue: millimeters,
                isSnow: millimeters > 0 && phase != .rain,
                usesAccumulatedPrecipitation: false
            )
        }
    }

    private func pressure(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.seaLevelPressure(hh: $0) }) else { return .empty }
        let converted = AtmosphericPressure(hectopascals: value).value(in: viewModel.pressureUnit)
        if usesCompactLayout, viewModel.pressureUnit != .inchesOfMercury {
            let lastTwoDigits = Int(converted.rounded()) % 100
            return GridCell(value: converted, text: String(format: "%02d", lastTwoDigits))
        }
        let text = converted.formatted(.number.grouping(.never).precision(.fractionLength(0)).locale(AppLanguageStore.currentLocale))
        return GridCell(value: converted, text: text)
    }

    private func humidity(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.relativeHumidity(hh: $0).map(Double.init) }) else { return .empty }
        return GridCell(value: value, text: "\(Int(value.rounded()))")
    }

    private func waveHeight(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.waveHeight(hh: $0) }) else { return .empty }
        let converted = WaveHeight(meters: value).value(in: viewModel.waveHeightUnit)
        return GridCell(value: converted, text: number(converted, precision: viewModel.waveHeightUnit == .meters ? 1 : 0))
    }

    private func wavePeriod(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.wavePeriod(hh: $0) }) else { return .empty }
        return GridCell(value: value, text: number(value))
    }

    private func waveDirection(_ hour: String, source: SpotForecast? = nil) -> GridCell {
        guard let value = averagedRaw(hour, source: source, raw: { weather(for: source)?.waveDirection(hh: $0) }) else { return .empty }
        return GridCell(value: value, text: WindDirectionDisplayMode.arrow(forTravelToward: value), isDirection: true)
    }

    private func percentageText(_ value: Double) -> String {
        let rounded = Int(value.rounded())
        return rounded == 0 ? "" : "\(rounded)"
    }

    private func precipitationText(_ value: Double) -> String {
        guard value != 0 else { return "" }
        return number(value, precision: viewModel.precipitationUnit == .inches ? 2 : 1)
    }

    private func number(_ value: Double, precision: Int = 0) -> String {
        value.forecastFormatted(precision: precision)
    }

    private func windDirectionText(_ direction: Double) -> String {
        windDirectionDisplayMode.text(forWindFrom: direction)
    }

    private func windColor(_ cell: GridCell) -> Color {
        let kilometersPerHour = cell.colorValue ?? cell.value
        return profileColor(viewModel.userProfile?.windColor, value: kilometersPerHour)
            ?? .cyan.opacity(min((kilometersPerHour ?? 0) / 80, 1) * 0.55)
    }

    private func gustColor(_ cell: GridCell) -> Color {
        let kilometersPerHour = cell.colorValue ?? cell.value
        return profileColor(viewModel.userProfile?.windColor, value: kilometersPerHour)
            ?? .mint.opacity(min((kilometersPerHour ?? 0) / 100, 1) * 0.65)
    }

    private func temperatureColor(_ cell: GridCell) -> Color {
        guard let displayedTemperature = cell.value else { return .clear }
        let celsius = cell.colorValue ?? (viewModel.temperatureUnit == .celsius
            ? displayedTemperature
            : (displayedTemperature - 32) * 5 / 9)
        if let profileColor = profileColor(viewModel.userProfile?.temperatureColor, value: celsius) {
            return profileColor
        }
        let intensity = min(max((celsius + 10) / 40, 0), 1)
        return .yellow.opacity(0.08 + (intensity * 0.62))
    }
    private func cloudColor(_ cell: GridCell) -> Color { profileColor(viewModel.userProfile?.cloudColor, value: cell.value) ?? .gray.opacity(min((cell.value ?? 0) / 100, 1) * 0.65) }
    private func precipitationColor(_ cell: GridCell) -> Color {
        let profile = cell.usesAccumulatedPrecipitation
            ? viewModel.userProfile?.precipitationColor
            : viewModel.userProfile?.precip1Color
        let millimeters = cell.colorValue ?? cell.value
        return profileColor(profile, value: millimeters) ?? .blue.opacity(min((millimeters ?? 0) / 5, 1) * 0.5)
    }
    private func humidityColor(_ cell: GridCell) -> Color { profileColor(viewModel.userProfile?.rhColor, value: cell.value) ?? .yellow.opacity(min((cell.value ?? 0) / 100, 1) * 0.4) }
    private func pressureColor(_ cell: GridCell) -> Color { profileColor(viewModel.userProfile?.pressureColor, value: cell.value) ?? .clear }
    private func waveColor(_ cell: GridCell) -> Color { profileColor(viewModel.userProfile?.waveHeightColor, value: cell.value) ?? .cyan.opacity(min((cell.value ?? 0) / 4, 1) * 0.5) }
    private func wavePeriodColor(_ cell: GridCell) -> Color { profileColor(viewModel.userProfile?.wavePeriodColor, value: cell.value) ?? .clear }

    private func profileColor(_ colors: [CustomColor]?, value: Double?) -> Color? {
        guard let value, let colors, !colors.isEmpty else { return nil }
        let palette = colors.compactMap { color -> (threshold: Double, color: CustomColor)? in
            guard let threshold = Double(color.info ?? "") else { return nil }
            return (threshold, color)
        }
        guard let selected = palette
            .sorted(by: { $0.threshold < $1.threshold })
            .last(where: { value >= $0.threshold }) ?? palette.min(by: { $0.threshold < $1.threshold }) else {
            return nil
        }
        let red = Double(selected.color.red / 255)
        let green = Double(selected.color.green / 255)
        let blue = Double(selected.color.blue / 255)
        let sourceOpacity = Double(selected.color.alpha)
        let opacity: Double
        if colorScheme == .dark {
            let luminance = 0.2126 * red + 0.7152 * green + 0.0722 * blue
            opacity = luminance > 0.72
                ? min(sourceOpacity, 0.30)
                : min(sourceOpacity, 0.78)
        } else {
            opacity = sourceOpacity
        }

        return Color(red: red, green: green, blue: blue, opacity: opacity)
    }

    private struct GridCell {
        let value: Double?
        let text: String
        var colorValue: Double? = nil
        var isDirection = false
        var isSnow = false
        var usesAccumulatedPrecipitation = false
        var isHint = false

        static let empty = GridCell(value: nil, text: "—", colorValue: nil)
        static let blank = GridCell(value: nil, text: "", colorValue: nil)
    }
}

@Observable
private final class ForecastGridScrollState {
    var offset: CGFloat = 0
    var viewportWidth: CGFloat = 0
    var hour: String?
    var position = ScrollPosition()
}

private final class ForecastGridHoursCache {
    var key: String?
    var hours: [String] = []
    var daySegments: [ForecastGridDaySegment] = []
}

private struct ForecastGridDaySegment {
    let day: Date
    let firstHour: String
    let startIndex: Int
    var endIndex: Int
}

private struct ForecastGridDayBand: View {
    let state: ForecastGridScrollState
    let segments: [ForecastGridDaySegment]
    let columnWidth: CGFloat
    let height: CGFloat
    let font: Font
    let color: Color
    let usesCompactTitles: Bool
    let title: (Date, Bool) -> String

    var body: some View {
        let offset = state.offset
        let viewport = state.viewportWidth
        let visible = segments.filter {
            CGFloat($0.endIndex) * columnWidth > offset && CGFloat($0.startIndex) * columnWidth < offset + viewport
        }
        ZStack(alignment: .topLeading) {
            ForEach(visible, id: \.startIndex) { segment in
                let start = CGFloat(segment.startIndex) * columnWidth
                let end = CGFloat(segment.endIndex) * columnWidth
                let visibleStart = max(start, offset)
                let visibleEnd = min(end, offset + viewport)
                Text(title(segment.day, usesCompactTitles || visibleEnd - visibleStart < 180))
                    .font(font)
                    .foregroundStyle(color)
                    .lineLimit(1)
                    .padding(.horizontal, 4)
                    .frame(width: max(0, visibleEnd - visibleStart), height: height)
                    .clipped()
                    .overlay(alignment: .leading) {
                        if start >= offset, segment.startIndex > 0 {
                            Rectangle()
                                .fill(color.opacity(0.45))
                                .frame(width: 1)
                        }
                    }
                    .offset(x: visibleStart - offset)
            }
        }
        .frame(maxWidth: .infinity, minHeight: height, maxHeight: height, alignment: .topLeading)
        .clipped()
        .accessibilityHidden(true)
    }
}

private struct ForecastGridScrollOffset: ViewModifier {
    let state: ForecastGridScrollState

    func body(content: Content) -> some View {
        content.offset(x: -state.offset)
    }
}

#if canImport(UIKit)
private struct ScrollViewBounceDisabler: UIViewRepresentable {
    func makeUIView(context: Context) -> UIView { UIView(frame: .zero) }

    func updateUIView(_ view: UIView, context: Context) {
        DispatchQueue.main.async {
            var ancestor = view.superview
            while let current = ancestor {
                if let scrollView = current as? UIScrollView {
                    scrollView.bounces = false
                    scrollView.alwaysBounceHorizontal = false
                    scrollView.alwaysBounceVertical = false
                    return
                }
                ancestor = current.superview
            }
        }
    }
}
#endif

#if DEBUG

#Preview("WindguruForecastGridView") {
    WindguruForecastGridPreview()
}

private struct WindguruForecastGridPreview: View {
    private let models: [SpotForecast]
    private let forecast: SpotForecast?
    @StateObject private var viewModel: ForecastDashboardViewModel

    init() {
        let mockup = ForecastWindguruMockup()
        let models = mockup.dashboardPreviewForecasts
        self.models = models
        forecast = models.first
        let viewModel = ForecastDashboardViewModel(forecastService: mockup, environment: .preview)
        if let forecast = models.first {
            viewModel.usePreviewForecast(forecast, spotID: forecast.identifier ?? SavedMapLocationStore.primarySpotID, modelForecasts: models)
        }
        _viewModel = StateObject(wrappedValue: viewModel)
    }

    var body: some View {
        if let forecast {
            let modelIDs = models.compactMap(\.model)
        NavigationStack {
            WindguruForecastGridView(
                forecast: forecast,
                viewModel: viewModel,
                availableModelIDs: modelIDs,
                selectedModelIDs: modelIDs,
                windDirectionDisplayMode: .constant(.arrow),
                gridHourStep: .constant(1),
                onSelectLocation: {},
                onToggleModel: { _ in },
                onSelectHour: { _ in },
                showsModelComparisonInitially: false
            )
        }
        } else {
            ContentUnavailableView("Preview forecast unavailable", systemImage: "exclamationmark.triangle")
        }
    }
}

#endif

#endif
