import XCTest
@testable import Ventus

#if canImport(WidgetKit) && !os(watchOS)
@MainActor
final class ForecastTodayHourlyTests: XCTestCase {
    func testTodayHourlyKeepsOnlyTodayOrTheNext24Hours() throws {
        let forecast = try XCTUnwrap(ForecastWindguruMockup().dashboardPreviewForecasts.first)
        let now = Date()
        let hourly = ForecastWidgetEntryBuilder.todayHourlyForecast(for: forecast, environment: .preview, now: now)
        XCTAssertFalse(hourly.hours.isEmpty)
        let sameDay = hourly.hours.allSatisfy { Calendar.current.isDate($0.date, inSameDayAs: now) }
        let within24Hours = hourly.hours.allSatisfy { $0.date <= now.addingTimeInterval(24 * 3_600) }
        XCTAssertTrue(sameDay || within24Hours)
        XCTAssertLessThan(hourly.hours.count, ForecastWidgetEntryBuilder.detailedHourlyForecast(for: forecast, environment: .preview).count + 1)
        XCTAssertTrue(hourly.hours.allSatisfy { !$0.windValue.contains(" ") && !$0.freezingLevelValue.contains("m") })
        let gaps = zip(hourly.hours, hourly.hours.dropFirst()).map { $1.date.timeIntervalSince($0.date) }
        XCTAssertTrue(gaps.allSatisfy { $0 <= 3_600 }, "\(gaps)")
    }
}
#endif
