//
//  ForecastOverviewHour.swift
//  Ventus package
//
//  Created by Javier Fuchs on 08/22/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

import Foundation

public struct ForecastOverviewHour: Identifiable, Sendable {
    public let id = UUID()
    public let dayLabel: String
    public let timeLabel: String
    public let symbolName: String
    public let temperature: String
    public let wind: String
    public let gust: String
    public let windDirectionDegrees: Double
    public let windChill: String?
    public let freezingLevel: String
    public let rain: String?
    public let sleet: String?
    public let snow: String?
    public let daylightTime: String?
    public let daylightSymbolName: String?
    public var date = Date.distantPast
    public var isNow = false
    public var temperatureValue = ""
    public var windValue = ""
    public var gustValue = ""
    public var freezingLevelValue = ""
    public var precipitationValue: String?
    public var precipitationSymbolName: String?

    public init(
        dayLabel: String,
        timeLabel: String,
        symbolName: String,
        temperature: String,
        wind: String,
        gust: String,
        windDirectionDegrees: Double,
        windChill: String? = nil,
        freezingLevel: String,
        rain: String? = nil,
        sleet: String? = nil,
        snow: String? = nil,
        daylightTime: String? = nil,
        daylightSymbolName: String? = nil
    ) {
        self.dayLabel = dayLabel
        self.timeLabel = timeLabel
        self.symbolName = symbolName
        self.temperature = temperature
        self.wind = wind
        self.gust = gust
        self.windDirectionDegrees = windDirectionDegrees
        self.windChill = windChill
        self.freezingLevel = freezingLevel
        self.rain = rain
        self.sleet = sleet
        self.snow = snow
        self.daylightTime = daylightTime
        self.daylightSymbolName = daylightSymbolName
    }
}

public struct ForecastOverviewHourly: Sendable {
    public let hours: [ForecastOverviewHour]
    public let temperatureUnit: String
    public let windUnit: String
    public let freezingLevelUnit: String
    public let precipitationUnit: String
    public let sunrise: String?
    public let sunset: String?
    public var moon: ForecastMoonInfo?
    public var moonrise: String?
    public var moonset: String?

    public var showsPrecipitation: Bool {
        hours.contains { $0.precipitationValue != nil }
    }
}
