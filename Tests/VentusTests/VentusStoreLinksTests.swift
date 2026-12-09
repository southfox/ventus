import XCTest
@testable import Ventus

final class VentusStoreLinksTests: XCTestCase {
    private var original: UserDefaults!
    private var suiteName: String!

    override func setUp() {
        super.setUp()
        original = VentusStoreLinks.store
        suiteName = "VentusStoreLinksTests.\(UUID().uuidString)"
        VentusStoreLinks.store = UserDefaults(suiteName: suiteName)!
    }

    override func tearDown() {
        UserDefaults().removePersistentDomain(forName: suiteName)
        VentusStoreLinks.store = original
        super.tearDown()
    }

    func testWebsiteComesFromRemoteConfigWithAFallback() {
        XCTAssertEqual(VentusStoreLinks.website, VentusStoreLinks.defaultWebsite)
        VentusStoreLinks.applyRemoteLinks(Data(#"{"website":"https://ventus.com.ar"}"#.utf8))
        XCTAssertEqual(VentusStoreLinks.website.absoluteString, "https://ventus.com.ar")
        VentusStoreLinks.applyRemoteLinks(nil)
        XCTAssertEqual(VentusStoreLinks.website.absoluteString, "https://ventus.com.ar")
        VentusStoreLinks.applyRemoteLinks(Data(#"{"website":"http://ventus.com.ar"}"#.utf8))
        XCTAssertEqual(VentusStoreLinks.website, VentusStoreLinks.defaultWebsite)
        XCTAssertNil(VentusStoreLinks.validWebsite("https://user:pass@ventus.com.ar"))
        XCTAssertNil(VentusStoreLinks.validWebsite("javascript:alert(1)"))
    }
}
