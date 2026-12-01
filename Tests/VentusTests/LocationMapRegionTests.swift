#if !os(watchOS)
import MapKit
import XCTest
@testable import Ventus

@MainActor
final class LocationMapRegionTests: XCTestCase {
    func testSingleLocationUsesMinimumSpan() throws {
        let region = try XCTUnwrap(DashboardLocationWorkspace.region(fitting: [
            CLLocationCoordinate2D(latitude: -41.1281, longitude: -71.3480)
        ]))

        XCTAssertEqual(region.center.latitude, -41.1281, accuracy: 0.0001)
        XCTAssertEqual(region.center.longitude, -71.3480, accuracy: 0.0001)
        XCTAssertEqual(region.span.latitudeDelta, DashboardLocationWorkspace.minimumSpan, accuracy: 0.0001)
        XCTAssertEqual(region.span.longitudeDelta, DashboardLocationWorkspace.minimumSpan, accuracy: 0.0001)
    }

    func testSeveralLocationsFitWithPadding() throws {
        let region = try XCTUnwrap(DashboardLocationWorkspace.region(fitting: [
            CLLocationCoordinate2D(latitude: -41.1281, longitude: -71.3480),
            CLLocationCoordinate2D(latitude: -41.4693, longitude: -72.9424),
            CLLocationCoordinate2D(latitude: -38.9516, longitude: -68.0591)
        ]))

        XCTAssertEqual(region.center.latitude, (-41.4693 + -38.9516) / 2, accuracy: 0.0001)
        XCTAssertEqual(region.center.longitude, (-72.9424 + -68.0591) / 2, accuracy: 0.0001)
        XCTAssertEqual(region.span.latitudeDelta, (41.4693 - 38.9516) * 1.4, accuracy: 0.0001)
        XCTAssertEqual(region.span.longitudeDelta, (72.9424 - 68.0591) * 1.4, accuracy: 0.0001)
    }

    func testNoLocationsHasNoRegion() {
        XCTAssertNil(DashboardLocationWorkspace.region(fitting: []))
    }
}
#endif
