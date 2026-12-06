import CoreLocation
import XCTest
@testable import Ventus

final class DeviceLocationErrorTests: XCTestCase {
    func testDeniedSystemErrorAsksForPermission() {
        XCTAssertEqual(DeviceLocationError(locationError: CLError(.denied)), .permissionDenied)
    }

    func testOtherSystemErrorsReportLocationUnavailable() {
        XCTAssertEqual(DeviceLocationError(locationError: CLError(.locationUnknown)), .locationUnavailable)
        XCTAssertEqual(DeviceLocationError(locationError: CLError(.network)), .locationUnavailable)
        XCTAssertEqual(DeviceLocationError(locationError: URLError(.timedOut)), .locationUnavailable)
    }

    func testSettingsLinkOnlyForLocationAccessMessages() {
        XCTAssertTrue(DeviceLocationError.isLocationMessage(DeviceLocationError.permissionDenied.errorDescription ?? ""))
        XCTAssertTrue(DeviceLocationError.isLocationMessage(DeviceLocationError.locationUnavailable.errorDescription ?? ""))
        XCTAssertFalse(DeviceLocationError.isLocationMessage(DeviceLocationError.noWindguruSpot.errorDescription ?? ""))
        XCTAssertFalse(DeviceLocationError.isLocationMessage("This location has no map position."))
    }

    func testSettingsURLExistsOnMac() {
#if os(macOS)
        XCTAssertEqual(DeviceLocationError.settingsURL?.scheme, "x-apple.systempreferences")
#endif
    }
}
