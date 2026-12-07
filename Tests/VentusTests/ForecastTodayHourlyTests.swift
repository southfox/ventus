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
        let calendar = ForecastWidgetEntryBuilder.spotCalendar(for: forecast)
        let sameDay = hourly.hours.allSatisfy { calendar.isDate($0.date, inSameDayAs: now) }
        let within24Hours = hourly.hours.allSatisfy { $0.date <= now.addingTimeInterval(24 * 3_600) }
        XCTAssertTrue(sameDay || within24Hours)
        XCTAssertLessThan(hourly.hours.count, ForecastWidgetEntryBuilder.detailedHourlyForecast(for: forecast, environment: .preview).count + 1)
        XCTAssertTrue(hourly.hours.allSatisfy { !$0.windValue.contains(" ") && !$0.freezingLevelValue.contains("m") })
        let gaps = zip(hourly.hours, hourly.hours.dropFirst()).map { $1.date.timeIntervalSince($0.date) }
        XCTAssertTrue(gaps.allSatisfy { $0 <= 3_600 }, "\(gaps)")
    }

    func testHourLabelsUseTheSpotTimeZone() throws {
        let forecast = try XCTUnwrap(ForecastWindguruMockup().dashboardPreviewForecasts.first)
        let calendar = ForecastWidgetEntryBuilder.spotCalendar(for: forecast)
        XCTAssertEqual(calendar.timeZone, forecast.timezone ?? .current)
        let hours = ForecastWidgetEntryBuilder.detailedHourlyForecast(for: forecast, environment: .preview, hourStep: 1)
        XCTAssertFalse(hours.isEmpty)
        for hour in hours where !hour.isNow {
            XCTAssertEqual(hour.timeLabel, "\(calendar.component(.hour, from: hour.date))h")
            XCTAssertEqual(hour.dayLabel.isEmpty, calendar.isDateInToday(hour.date))
        }
    }

    func testDayLabelsFollowTheGivenTimeZone() {
        let date = Date(timeIntervalSince1970: 1_800_000_000)
        let locale = Locale(identifier: "en_US")
        let east = TimeZone(identifier: "Pacific/Kiritimati")!
        let west = TimeZone(identifier: "Pacific/Pago_Pago")!
        XCTAssertEqual(date.forecastShortWeekdayAndDay(locale: locale, timeZone: east), "fri 15")
        XCTAssertEqual(date.forecastShortWeekdayAndDay(locale: locale, timeZone: west), "thu 14")
        XCTAssertEqual(date.forecastShortWeekday(locale: locale, timeZone: east), "fri")
        XCTAssertEqual(date.forecastShortWeekday(locale: locale, timeZone: west), "thu")
    }
}
#endif
