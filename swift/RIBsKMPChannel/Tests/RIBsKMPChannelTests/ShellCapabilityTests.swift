import Foundation
import RIBsKMPChannel
import Testing

/// 생성 셸 기능 라우터(`ChannelContractShell`)가 `request`를 구현에 넘기고 `response`를 돌려주는지(docs/wire-format.md "셸 기능 호출").
@MainActor
struct ShellCapabilityTests {
    @Test
    func successReturnsTheEncodedValue() async throws {
        let response = try await respond(to: "load", args: #"{"key":"k"}"#)

        #expect(response == .success(.object(["name": .string("k"), "color": .int(7)])))
    }

    @Test
    func optionalNilAndVoidSucceed() async throws {
        // 선택 반환의 nil은 "value": null로 가고, 받는 쪽은 null과 빠진 value를 같게(값 없음) 읽는다.
        #expect(try await respond(to: "load", args: #"{"key":"missing"}"#) == .success(nil))
        #expect(try await respond(to: "save", args: #"{"tag":{"name":"a","color":1},"key":"k"}"#) == .success(nil))
    }

    @Test
    func int64ReturnIsADecimalString() async throws {
        #expect(try await respond(to: "count", args: "{}") == .success(.string("9000000000")))
    }

    @Test
    func declaredErrorIsAFailureKindObject() async throws {
        let response = try await respond(to: "load", args: #"{"key":"denied"}"#)

        #expect(response == .failure(.object(["kind": .string("denied")])))
    }

    @Test
    func otherErrorsAreTransport() async throws {
        let response = try await respond(to: "load", args: #"{"key":"crash"}"#)

        #expect(response == .transport("disk gone"))
    }

    @Test
    func unknownMethodUnreadableArgumentsAndMissingHandlerAreTransport() async throws {
        guard case .transport = try await respond(to: "nope", args: "{}") else {
            Issue.record("unknown method must be transport")
            return
        }
        guard case .transport = try await respond(to: "load", args: #"{"key":5}"#) else {
            Issue.record("unreadable argument must be transport")
            return
        }
        let missing = try await respond(to: "load", args: #"{"key":"k"}"#, implementation: nil)
        #expect(missing == .transport("no handler for shell capability 'SampleStorage'"))
    }

    private func respond(to method: String, args: String, implementation: FakeStorage? = FakeStorage()) async throws -> ShellResult {
        let outbox = Outbox()
        let store = ChannelStore(features: ChannelContract.features) { outbox.messages.append($0) }
        let shell = ChannelContractShell()
        shell.sampleStorage = implementation
        store.shell = shell

        try store.receive(#"{"v":1,"op":"request","requestId":"r1","port":"SampleStorage","method":"\#(method)","args":\#(args)}"#)
        for _ in 0..<100 where outbox.messages.isEmpty {
            await Task.yield()
        }

        #expect(outbox.messages.count == 1)
        guard case let .response(requestId, result) = try ChannelMessage.decode(outbox.messages[0]) else {
            Issue.record("expected a response")
            return .transport("no response")
        }
        #expect(requestId == "r1")
        return result
    }
}

private struct DiskGone: Error, CustomStringConvertible {
    var description: String { "disk gone" }
}

@MainActor
private final class FakeStorage: SampleStorageShell {
    func load(key: String) async throws -> Tag? {
        switch key {
        case "missing": return nil
        case "denied": throw SampleShellError.denied
        case "crash": throw DiskGone()
        default: return Tag(name: key, color: 7)
        }
    }

    func save(tag: Tag, key: String) async throws {}

    func count() async throws -> Int64 { 9_000_000_000 }
}

@MainActor
private final class Outbox {
    var messages: [String] = []
}
