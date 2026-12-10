import XCTest
@testable import Ventus

final class ForecastConditionIconTests: XCTestCase {
    private func day(_ count: Int = 24, _ build: (Int) -> ForecastHourCondition = { _ in ForecastHourCondition() }) -> [ForecastHourCondition] {
        (0..<count).map(build)
    }

    private func symbol(_ hours: [ForecastHourCondition]) -> String {
        ForecastConditionIconResolver.icon(for: hours).symbolName
    }

    func testSunnyDayWithOneWindyHourStaysSunny() {
        let hours = day { $0 == 15 ? ForecastHourCondition(beaufort: 7) : ForecastHourCondition() }
        let icon = ForecastConditionIconResolver.icon(for: hours)
        XCTAssertEqual(icon.symbolName, "sun.max.fill")
        XCTAssertFalse(icon.showsWindBadge)
    }

    func testPersistentStrongWindAddsBadgeButKeepsSky() {
        let hours = day { $0 < 10 ? ForecastHourCondition(oktas: 3, beaufort: 6) : ForecastHourCondition(oktas: 3) }
        let icon = ForecastConditionIconResolver.icon(for: hours)
        XCTAssertEqual(icon.symbolName, "cloud.sun.fill")
        XCTAssertTrue(icon.showsWindBadge)
    }

    func testGaleDayShowsWind() {
        XCTAssertEqual(symbol(day { $0 < 8 ? ForecastHourCondition(beaufort: 8) : ForecastHourCondition() }), "wind")
    }

    func testStormShowsStrengthSymbol() {
        let hours = day { $0 == 14 || $0 == 15 ? ForecastHourCondition(beaufort: 11) : ForecastHourCondition() }
        XCTAssertEqual(symbol(hours), SpotForecast.windSymbolName(forBeaufort: 11))
    }

    func testOneShowerOnASunnyDayStaysSunny() {
        XCTAssertEqual(symbol(day { $0 == 16 ? ForecastHourCondition(precipitation: 0.6) : ForecastHourCondition() }), "sun.max.fill")
    }

    func testRainyDay() {
        let hours = day { $0 < 8 ? ForecastHourCondition(precipitation: 0.8, oktas: 7) : ForecastHourCondition(oktas: 7) }
        XCTAssertEqual(symbol(hours), "cloud.rain.fill")
    }

    func testSteadyDrizzleBelowTheWetHourThresholdIsRain() {
        let drizzle = day { $0 < 15 ? ForecastHourCondition(precipitation: 0.1 + Double($0 % 2) * 0.05, oktas: 7) : ForecastHourCondition(oktas: 7) }
        XCTAssertEqual(symbol(drizzle), "cloud.drizzle.fill")
        let longer = day { $0 < 20 ? ForecastHourCondition(precipitation: 0.15, oktas: 7) : ForecastHourCondition(oktas: 7) }
        XCTAssertEqual(symbol(longer), "cloud.rain.fill")
    }

    func testTraceAmountsStayDry() {
        XCTAssertEqual(symbol(day { $0 < 4 ? ForecastHourCondition(precipitation: 0.1, oktas: 7) : ForecastHourCondition(oktas: 7) }), "cloud")
        XCTAssertEqual(symbol(day { _ in ForecastHourCondition(precipitation: 0.04, oktas: 7) }), "cloud")
        XCTAssertEqual(symbol(day { $0 < 4 ? ForecastHourCondition(precipitation: 0.3, oktas: 7) : ForecastHourCondition(oktas: 7) }), "cloud")
    }

    func testFrozenTracesDoNotCountAsDrizzle() {
        let hours = day { $0 < 15 ? ForecastHourCondition(precipitation: 0.1, phase: .snow, oktas: 7) : ForecastHourCondition(oktas: 7) }
        XCTAssertEqual(symbol(hours), "cloud")
    }

    func testHeavyRainAndShowers() {
        XCTAssertEqual(symbol(day { $0 < 4 ? ForecastHourCondition(precipitation: 6, oktas: 8) : ForecastHourCondition(oktas: 8) }), "cloud.heavyrain.fill")
        XCTAssertEqual(symbol(day { $0 < 6 ? ForecastHourCondition(precipitation: 0.3, oktas: 2) : ForecastHourCondition(oktas: 2) }), "cloud.sun.rain.fill")
    }

    func testSnowAndWindySnow() {
        let snowy = day { $0 < 6 ? ForecastHourCondition(precipitation: 0.5, phase: .snow, oktas: 8) : ForecastHourCondition(oktas: 8) }
        XCTAssertEqual(symbol(snowy), "cloud.snow.fill")
        let blizzard = day { $0 < 8 ? ForecastHourCondition(precipitation: 0.5, phase: .snow, oktas: 8, beaufort: 8) : ForecastHourCondition(oktas: 8) }
        XCTAssertEqual(symbol(blizzard), "wind.snow")
    }

    func testCloudLevelsAndHeat() {
        XCTAssertEqual(symbol(day { _ in ForecastHourCondition(oktas: 6) }), "cloud")
        XCTAssertEqual(symbol(day { _ in ForecastHourCondition(oktas: 8) }), "cloud.fill")
        XCTAssertEqual(symbol(day { _ in ForecastHourCondition(temperature: 33) }), "sun.haze.fill")
    }

    func testFog() {
        XCTAssertEqual(symbol(day { $0 < 10 ? ForecastHourCondition(oktas: 8, isFoggy: true) : ForecastHourCondition(oktas: 5) }), "cloud.fog.fill")
    }

    func testNightWithAndWithoutMoon() {
        XCTAssertEqual(symbol(day(8) { _ in ForecastHourCondition(isNight: true, isMoonVisible: true) }), "moon.stars.fill")
        XCTAssertEqual(symbol(day(8) { _ in ForecastHourCondition(isNight: true, isMoonVisible: false) }), "sparkles")
        XCTAssertEqual(symbol(day(8) { _ in ForecastHourCondition(oktas: 3, isNight: true, isMoonVisible: true) }), "cloud.moon.fill")
        XCTAssertEqual(symbol(day(8) { _ in ForecastHourCondition(oktas: 3, isNight: true, isMoonVisible: false) }), "cloud")
        XCTAssertEqual(symbol(day(8) { _ in ForecastHourCondition(precipitation: 0.4, oktas: 2, isNight: true, isMoonVisible: true) }), "cloud.moon.rain.fill")
        XCTAssertEqual(symbol(day(8) { _ in ForecastHourCondition(precipitation: 0.4, oktas: 2, isNight: true, isMoonVisible: false) }), "cloud.rain.fill")
    }

    func testMixedDayAndNightUsesDaySymbols() {
        let hours = day { ForecastHourCondition(isNight: $0 < 6 || $0 > 20, isMoonVisible: true) }
        XCTAssertEqual(symbol(hours), "sun.max.fill")
    }

    func testSnapshotDaysSavedBeforeTheBadgeStillDecode() throws {
        let json = #"{"label":"Mon","symbolName":"sun.max.fill","low":"6°","high":"18°","lowValue":6,"highValue":18}"#
        let day = try JSONDecoder().decode(SharedForecastSnapshot.Day.self, from: Data(json.utf8))
        XCTAssertNil(day.showsWindBadge)
        let encoded = try JSONEncoder().encode(SharedForecastSnapshot.Day(label: "Tue", symbolName: "cloud.sun.fill", low: "5°", high: "16°", lowValue: 5, highValue: 16, showsWindBadge: true))
        XCTAssertEqual(try JSONDecoder().decode(SharedForecastSnapshot.Day.self, from: encoded).showsWindBadge, true)
    }

    func testSingleHourBehaviour() {
        XCTAssertEqual(symbol([ForecastHourCondition(precipitation: 1.5, oktas: 7)]), "cloud.drizzle.fill")
        XCTAssertEqual(symbol([ForecastHourCondition(beaufort: 8)]), "wind")
        XCTAssertEqual(symbol([ForecastHourCondition(beaufort: 10)]), SpotForecast.windSymbolName(forBeaufort: 10))
        XCTAssertEqual(symbol([]), "sun.max.fill")
    }
}
