#if !os(watchOS)
import MapKit

enum LocationMapRegion {
    static let minimumSpan: CLLocationDegrees = 0.05
    static let maximumLatitude: CLLocationDegrees = 85

    static func region(fitting coordinates: [CLLocationCoordinate2D]) -> MKCoordinateRegion? {
        let latitudes = coordinates.map(\.latitude)
        let longitudes = coordinates.map(\.longitude)
        guard let minLatitude = latitudes.min(), let maxLatitude = latitudes.max(),
              let minLongitude = longitudes.min(), let maxLongitude = longitudes.max() else { return nil }
        let (south, north) = padded(minLatitude, maxLatitude, limit: maximumLatitude)
        let (west, east) = padded(minLongitude, maxLongitude, limit: 180)
        return MKCoordinateRegion(
            center: CLLocationCoordinate2D(latitude: (south + north) / 2, longitude: (west + east) / 2),
            span: MKCoordinateSpan(latitudeDelta: north - south, longitudeDelta: east - west)
        )
    }

    private static func padded(_ low: Double, _ high: Double, limit: Double) -> (Double, Double) {
        let padding = max(minimumSpan, (high - low) * 1.4) / 2
        let center = (low + high) / 2
        var lower = center - padding
        var upper = center + padding
        if lower < -limit {
            upper = min(limit, upper + (-limit - lower))
            lower = -limit
        }
        if upper > limit {
            lower = max(-limit, lower - (upper - limit))
            upper = limit
        }
        return (lower, upper)
    }
}
#endif
