import XCTest
@testable import Ventus

final class VentusStoreLinksTests: XCTestCase {
    override func tearDown() {
        VentusStoreLinks.applyRemoteLinks(Data("{}".utf8))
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

    func testInvalidRemoteValueKeepsTheCurrentLink() {
        let json = #"{"playStore":"https://play.google.com/store/apps/details?id=org.forescoop.ventus"}"#
        VentusStoreLinks.applyRemoteLinks(Data(json.utf8))
        VentusStoreLinks.applyRemoteLinks(nil)
        XCTAssertNotNil(VentusStoreLinks.googlePlay)
        VentusStoreLinks.applyRemoteLinks(Data(#"{"playStore":"https://evil.example"}"#.utf8))
        XCTAssertNil(VentusStoreLinks.googlePlay)
    }
}
