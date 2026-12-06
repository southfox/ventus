import XCTest
@testable import Ventus

final class VentusGuideTests: XCTestCase {
    func testIndexStartsWithTheEightMainChapters() {
        XCTAssertEqual(
            Array(VentusGuideChapter.indexChapters.prefix(8)),
            [.dashboard, .grid, .graph, .locations, .models, .overview, .widgets, .settings]
        )
        XCTAssertEqual(VentusGuideChapter.available.first, .welcome)
        XCTAssertFalse(VentusGuideChapter.indexChapters.contains(.welcome))
    }

    func testViewModesOpenTheirChapter() {
        XCTAssertEqual(VentusGuideChapter(viewMode: .dashboard), .dashboard)
        XCTAssertEqual(VentusGuideChapter(viewMode: .grid), .grid)
        XCTAssertEqual(VentusGuideChapter(viewMode: .graph), .graph)
        XCTAssertEqual(VentusGuideChapter(viewMode: .overview), .overview)
    }

    func testEveryGuideStringIsTranslated() throws {
        let catalogURL = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("Sources/Ventus/Resources/Localizable.xcstrings")
        let catalog = try XCTUnwrap(JSONSerialization.jsonObject(with: Data(contentsOf: catalogURL)) as? [String: Any])
        let strings = try XCTUnwrap(catalog["strings"] as? [String: Any])
        var keys: [String] = []
        for chapter in VentusGuideChapter.allCases {
            keys += [chapter.title, chapter.summary]
            keys += chapter.pages.flatMap { [$0.title, $0.detail] }
        }
        for key in keys {
            let entry = strings[key] as? [String: Any]
            let localizations = entry?["localizations"] as? [String: Any] ?? [:]
            for language in ["de", "es", "fr", "pt-BR"] {
                XCTAssertNotNil(localizations[language], "\(language) missing for “\(key)”")
            }
        }
    }
}
