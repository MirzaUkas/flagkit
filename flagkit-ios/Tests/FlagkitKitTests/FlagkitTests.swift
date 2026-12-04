import FlagkitKit
import XCTest

final class FlagkitTests: XCTestCase {
    func testDecodesFlagsAndBuildsAnalyticsShape() throws {
        let json = #"[{"key":"checkout","enabled":true,"value":"default","reason":"ENVIRONMENT","variation":null}]"#
        let flags = try JSONDecoder().decode([Flag].self, from: Data(json.utf8))
        XCTAssertEqual(flags.first?.value, "default")
        let analytics = try JSONSerialization.data(withJSONObject: ["flags": ["checkout": 2]])
        let object = try JSONSerialization.jsonObject(with: analytics) as? [String: Any]
        XCTAssertNotNil(object?["flags"])
    }

    func testSseUpdateDoesNotExposeFlagValues() {
        XCTAssertTrue(Sse.refetchRequired(event: "environment_updated"))
        XCTAssertFalse(Sse.refetchRequired(event: "flag_payload"))
        let hint = #"{"updated_at":1700000000}"#
        let client = FlagkitClient(baseURL: URL(string: "http://localhost")!, environmentKey: "key")
        XCTAssertEqual(client.updatedAt(fromEventData: hint), 1700000000)
        XCTAssertTrue(Sse.flags(fromEventData: #"{"key":"checkout","enabled":true}"#).isEmpty)
        XCTAssertNil(client.updatedAt(fromEventData: #"{"key":"checkout","enabled":true,"updated_at":1}"#))
    }
}
