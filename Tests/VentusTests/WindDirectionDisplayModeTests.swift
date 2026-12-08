import XCTest
@testable import Ventus

final class WindDirectionDisplayModeTests: XCTestCase {
    func testNextCyclesThroughEveryMode() {
        XCTAssertEqual(WindDirectionDisplayMode.arrow.next, .degrees)
        XCTAssertEqual(WindDirectionDisplayMode.degrees.next, .arrow)
    }

    func testIndicators() {
        XCTAssertEqual(WindDirectionDisplayMode.arrow.indicator, "→")
        XCTAssertEqual(WindDirectionDisplayMode.degrees.indicator, "°")
    }

    func testArrowPointsWhereTheWindBlows() {
        XCTAssertEqual(WindDirectionDisplayMode.arrow.text(forWindFrom: 0), "↓")
        XCTAssertEqual(WindDirectionDisplayMode.arrow.text(forWindFrom: 270), "→")
        XCTAssertEqual(WindDirectionDisplayMode.arrow.text(forWindFrom: 45), "↙")
    }

    func testDegreesAreRounded() {
        XCTAssertEqual(WindDirectionDisplayMode.degrees.text(forWindFrom: 247.6), "248°")
    }

    func testArrowNormalizesAnyAngle() {
        XCTAssertEqual(WindDirectionDisplayMode.arrow(forTravelToward: 0), "↑")
        XCTAssertEqual(WindDirectionDisplayMode.arrow(forTravelToward: 360), "↑")
        XCTAssertEqual(WindDirectionDisplayMode.arrow(forTravelToward: -90), "←")
        XCTAssertEqual(WindDirectionDisplayMode.arrow(forTravelToward: 22.4), "↑")
        XCTAssertEqual(WindDirectionDisplayMode.arrow(forTravelToward: 22.5), "↗")
        XCTAssertEqual(WindDirectionDisplayMode.arrow(forTravelToward: 337.6), "↑")
        XCTAssertEqual(WindDirectionDisplayMode.arrow(forTravelToward: 765), "↗")
    }
}
