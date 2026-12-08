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

    func testGooglePlayLinkComesFromRemoteConfig() {
        XCTAssertNil(VentusStoreLinks.applyRemoteLinks(Data("{}".utf8)))
        XCTAssertNil(VentusStoreLinks.googlePlay)
        let json = #"{"playStore":"https://play.google.com/store/apps/details?id=org.forescoop.ventus"}"#
        XCTAssertEqual(VentusStoreLinks.applyRemoteLinks(Data(json.utf8))?.host, "play.google.com")
        XCTAssertEqual(VentusStoreLinks.googlePlay?.absoluteString, "https://play.google.com/store/apps/details?id=org.forescoop.ventus")
    }

    func testOnlyGooglePlayStoreLinksAreAccepted() {
        XCTAssertNil(VentusStoreLinks.validGooglePlay("http://play.google.com/store/apps/details?id=x"))
        XCTAssertNil(VentusStoreLinks.validGooglePlay("https://evil.example/store/apps/details?id=x"))
        XCTAssertNil(VentusStoreLinks.validGooglePlay("https://play.google.com.evil.example/store/apps/x"))
        XCTAssertNil(VentusStoreLinks.validGooglePlay("https://play.google.com/redirect?url=x"))
        XCTAssertNotNil(VentusStoreLinks.validGooglePlay("https://play.google.com/store/apps/details?id=org.forescoop.ventus"))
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

    func testInvalidRemoteValueKeepsTheCurrentLink() {
        let json = #"{"playStore":"https://play.google.com/store/apps/details?id=org.forescoop.ventus"}"#
        VentusStoreLinks.applyRemoteLinks(Data(json.utf8))
        VentusStoreLinks.applyRemoteLinks(nil)
        XCTAssertNotNil(VentusStoreLinks.googlePlay)
        VentusStoreLinks.applyRemoteLinks(Data(#"{"playStore":"https://evil.example"}"#.utf8))
        XCTAssertNil(VentusStoreLinks.googlePlay)
    }
}
