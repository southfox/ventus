//
//  ForecastGraphPoint.swift
//  VentusGraph package
//
//  Created by Javier on 08/02/26.
//  Copyright © 2026 Mobile Patagonia. All rights reserved.
//

import Foundation

public struct ForecastGraphPoint: Identifiable, Sendable {
    public let id: String
    public let date: Date
    public let wind: Double
    public let gust: Double
    public let direction: Double?
    public let cloudCover: Double
    public let humidity: Double
    public let pressure: Double
    public let temperature: Double
    public let precipitation: Double
    public let wave: Double?
    public let cloudCoverLow: Double?
    public let cloudCoverMid: Double?
    public let cloudCoverHigh: Double?
    public let isNight: Bool

    public init(id: String, date: Date, wind: Double, gust: Double, direction: Double?, cloudCover: Double, humidity: Double, pressure: Double, temperature: Double, precipitation: Double, wave: Double? = nil, cloudCoverLow: Double? = nil, cloudCoverMid: Double? = nil, cloudCoverHigh: Double? = nil, isNight: Bool = false) {
        self.id = id
        self.date = date
        self.wind = wind
        self.gust = gust
        self.direction = direction
        self.cloudCover = cloudCover
        self.humidity = humidity
        self.pressure = pressure
        self.temperature = temperature
        self.precipitation = precipitation
        self.wave = wave
        self.cloudCoverLow = cloudCoverLow
        self.cloudCoverMid = cloudCoverMid
        self.cloudCoverHigh = cloudCoverHigh
        self.isNight = isNight
    }

    public var isAstronomyEvent: Bool {
        id.hasPrefix("sun:") || id.hasPrefix("moon:")
    }
}

public struct ForecastGraphSeries: Identifiable, Sendable {
    public let id: String
    public let name: String
    public let points: [ForecastGraphPoint]

    public init(id: String, name: String, points: [ForecastGraphPoint]) {
        self.id = id
        self.name = name
        self.points = points
    }
}
