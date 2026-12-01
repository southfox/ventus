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

    func testWorldwideLocationsStayInsideValidBounds() throws {
        let coordinates = [
            CLLocationCoordinate2D(latitude: -41.1281, longitude: -71.3480),
            CLLocationCoordinate2D(latitude: 72.7, longitude: -67.0),
            CLLocationCoordinate2D(latitude: 36.09, longitude: -5.77),
            CLLocationCoordinate2D(latitude: 20.64, longitude: -103.3),
        ]
        let region = try XCTUnwrap(DashboardLocationWorkspace.region(fitting: coordinates))
        let south = region.center.latitude - region.span.latitudeDelta / 2
        let north = region.center.latitude + region.span.latitudeDelta / 2
        let west = region.center.longitude - region.span.longitudeDelta / 2
        let east = region.center.longitude + region.span.longitudeDelta / 2

        XCTAssertGreaterThanOrEqual(south, -DashboardLocationWorkspace.maximumLatitude - 0.0001)
        XCTAssertLessThanOrEqual(north, DashboardLocationWorkspace.maximumLatitude + 0.0001)
        XCTAssertGreaterThanOrEqual(west, -180.0001)
        XCTAssertLessThanOrEqual(east, 180.0001)
        for coordinate in coordinates {
            XCTAssertTrue((south...north).contains(coordinate.latitude))
            XCTAssertTrue((west...east).contains(coordinate.longitude))
        }
    }

    func testNoLocationsHasNoRegion() {
        XCTAssertNil(DashboardLocationWorkspace.region(fitting: []))
    }
}
#endif
