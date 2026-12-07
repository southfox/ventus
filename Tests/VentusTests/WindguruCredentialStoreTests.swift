import XCTest
@testable import Ventus

final class WindguruCredentialStoreTests: XCTestCase {
    func testPasswordsNeverLandInUserDefaults() throws {
        let store = WindguruCredentialStore()
        let username = "ventus-test-\(UUID().uuidString)"
        let password = "secret-\(UUID().uuidString)"
        defer { store.removePassword(for: username) }

        try store.save(password: password, for: username)

        XCTAssertEqual(store.password(for: username), password)
        let stored = UserDefaults.standard.dictionaryRepresentation().values.compactMap { $0 as? String }
        XCTAssertFalse(stored.contains(password))
        store.removePassword(for: username)
        XCTAssertNil(store.password(for: username))
    }
}
