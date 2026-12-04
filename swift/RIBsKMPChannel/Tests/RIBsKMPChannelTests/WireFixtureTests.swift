import Foundation
import RIBsKMPChannel
import Testing

/// 이 레포 픽스처(fixtures/wire)를 생성 Swift 타입이 Kotlin 코덱과 같게 읽고 쓰는지 본다(ADR-0025).
struct WireFixtureTests {
    @Test
    func stateRoundTripsToTheSameJSON() throws {
        let original = try fixture("values/SampleViewState.json")

        let state = try SampleViewState(wire: original, path: "$")

        #expect(state.wire == original)
    }

    @Test
    func stateDecodesToSwiftValues() throws {
        let state = try SampleViewState(wire: fixture("values/SampleViewState.json"), path: "$")

        #expect(state.medium == 70000)
        #expect(state.big == 9_000_000_000)
        #expect(state.huge == UInt64.max)
        #expect(state.amount == Decimal(string: "12345678901234567890.123", locale: Locale(identifier: "en_US_POSIX")))
        #expect(state.createdAt == Date(timeIntervalSince1970: 1_700_000_000.123))
        #expect(state.link.absoluteString == "https://example.com/a?b=1")
        #expect(state.blob == Data([0, 1, 2, 250]))
        #expect(state.labels == ["a", "b", "c"])
        #expect(state.byId[9_000_000_000]?.name == "swift")
        #expect(state.byChannel == [.email: 1, .push: 2])
        #expect(state.badge == .label(text: "새 글", until: nil))
        #expect(state.title == "줄\n바꿈 \"따옴표\"")
    }

    @Test
    func everyActionRoundTripsToTheSameJSON() throws {
        guard case let .array(actions) = try fixture("values/SampleViewAction.json") else {
            Issue.record("expected an array")
            return
        }

        for (index, original) in actions.enumerated() {
            let action = try SampleViewAction(wire: original, path: "$[\(index)]")
            #expect(action.wire == original, "action \(index)")
        }
    }

    @Test
    func actionsDecodeToSwiftValues() throws {
        guard case let .array(actions) = try fixture("values/SampleViewAction.json") else {
            Issue.record("expected an array")
            return
        }
        let decoded = try actions.enumerated().map { index, value in try SampleViewAction(wire: value, path: "$[\(index)]") }

        #expect(decoded.contains(.refresh))
        #expect(decoded.contains(.setChannel(value: .push)))
        #expect(decoded.contains(.transfer(amount: Decimal(string: "-0.05", locale: Locale(identifier: "en_US_POSIX"))!, to: Int64.min)))
        #expect(decoded.contains(.seek(offset: Int(Int32.min))))
        #expect(decoded.contains(.evaluate(value: .sum(value: [.number(value: 1), .negate(value: .number(value: 2))]))))
        #expect(decoded.contains(.saved(value: .success)))
    }

    @Test
    func everyInvalidActionFails() throws {
        guard case let .array(actions) = try fixture("invalid/SampleViewAction.json") else {
            Issue.record("expected an array")
            return
        }

        for (index, value) in actions.enumerated() {
            #expect(throws: WireDecodingError.self, "invalid action \(index)") {
                try SampleViewAction(wire: value, path: "$[\(index)]")
            }
        }
    }

    @Test
    func int64KeysAreWrittenInNumericOrder() {
        let state = [Int64(10): "b", Int64(-1): "a", Int64(9): "c"]

        let wire = Wire.encodePairs(state.map { (Wire.encodeInt64($0.key), Wire.encodeString($0.value)) }, order: .numericStrings)

        #expect(wire.jsonString() == #"[{"key":"-1","value":"a"},{"key":"9","value":"c"},{"key":"10","value":"b"}]"#)
    }

    private func fixture(_ name: String) throws -> WireValue {
        // swift/RIBsKMPChannel/Tests/RIBsKMPChannelTests/이 파일 → 레포 루트
        let root = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .deletingLastPathComponent().deletingLastPathComponent()
        return try WireValue.parse(Data(contentsOf: root.appendingPathComponent("fixtures/wire/\(name)")))
    }
}
