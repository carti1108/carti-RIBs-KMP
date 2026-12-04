import Foundation
import RIBsKMPChannel
import Testing

/// 화면 트리 스토어(docs/wire-format.md "화면 수명"·"화면 트리")와 envelope.
@MainActor
struct ChannelStoreTests {
    private let features = [
        ChannelFeature(name: "Root", slots: ["list", "detail"]),
        ChannelFeature(name: "Sample", slots: ["main", "aside"]),
    ]

    @Test
    func everyEnvelopeFixtureRoundTrips() throws {
        for name in ["mount", "render", "unmount", "request", "action", "response"] {
            let original = try fixture("envelopes/\(name).json")

            let message = try ChannelMessage.decode(original)

            #expect(message.wire == original, "\(name)")
        }
    }

    @Test
    func unknownVersionOrOpIsAnError() {
        #expect(throws: WireDecodingError.self) { try ChannelMessage.decode(#"{"v":2,"op":"unmount","screenId":"1"}"#) }
        #expect(throws: WireDecodingError.self) { try ChannelMessage.decode(#"{"v":1,"op":"cancel","requestId":"r1"}"#) }
    }

    @Test
    func mountPlacesRootsAndChildrenInDeclaredSlots() throws {
        let store = makeStore()

        try store.receive(mount("1", "Root"))
        try store.receive(mount("2", "Sample", parent: "1", slot: "list"))

        #expect(store.roots == ["1"])
        #expect(store.child(of: "1", slot: "list") == "2")
        #expect(store.screens["2"]?.state == nil, "not drawn before the first render")
    }

    @Test
    func renderStoresTheStateAndItDecodesToTheContractType() throws {
        let store = makeStore()
        try store.receive(mount("1", "Sample"))

        try store.receive(#"{"v":1,"op":"render","screenId":"1","state":"#.appending(fixtureText("values/SampleViewState.json")).appending("}"))

        let state = try store.state(of: "1", as: SampleViewState.self)
        #expect(state?.huge == UInt64.max)
    }

    @Test
    func unmountingAParentRemovesItsWholeSubtree() throws {
        let store = makeStore()
        try store.receive(mount("1", "Root"))
        try store.receive(mount("2", "Sample", parent: "1", slot: "detail"))
        try store.receive(mount("3", "Sample", parent: "2", slot: "main"))

        try store.receive(#"{"v":1,"op":"unmount","screenId":"1"}"#)
        try store.receive(#"{"v":1,"op":"unmount","screenId":"3"}"#)

        #expect(store.roots.isEmpty)
        #expect(store.screens.isEmpty)
    }

    @Test
    func remountedIdIsANewScreen() throws {
        let store = makeStore()
        try store.receive(mount("1", "Sample"))
        try store.receive(#"{"v":1,"op":"render","screenId":"1","state":{}}"#)
        try store.receive(#"{"v":1,"op":"unmount","screenId":"1"}"#)

        try store.receive(mount("1", "Sample"))

        #expect(store.screens["1"]?.state == nil)
    }

    @Test
    func treeViolationsAreErrors() throws {
        let store = makeStore()
        try store.receive(mount("1", "Root"))
        try store.receive(mount("2", "Sample", parent: "1", slot: "list"))

        #expect(throws: ChannelStoreError.unknownFeature("Nope")) { try store.receive(mount("9", "Nope")) }
        #expect(throws: ChannelStoreError.undeclaredSlot(feature: "Root", slot: "side")) { try store.receive(mount("9", "Sample", parent: "1", slot: "side")) }
        #expect(throws: ChannelStoreError.slotOccupied(parentId: "1", slot: "list")) { try store.receive(mount("9", "Sample", parent: "1", slot: "list")) }
        #expect(throws: ChannelStoreError.unknownScreen("7")) { try store.receive(mount("9", "Sample", parent: "7", slot: "main")) }
        #expect(throws: ChannelStoreError.duplicateScreen("2")) { try store.receive(mount("2", "Sample")) }
        #expect(throws: ChannelStoreError.unknownScreen("8")) { try store.receive(#"{"v":1,"op":"render","screenId":"8","state":{}}"#) }
        #expect(throws: ChannelStoreError.unexpectedOp("action")) { try store.receive(#"{"v":1,"op":"action","screenId":"1","action":{"kind":"refresh"}}"#) }
    }

    @Test
    func actionsAreSentOnlyForMountedScreens() throws {
        let sent = Outbox()
        let store = ChannelStore(features: features) { sent.messages.append($0) }
        try store.receive(mount("1", "Sample"))

        store.send(SampleViewAction.seek(offset: 3), to: "1")
        store.send(SampleViewAction.refresh, to: "2")

        #expect(sent.messages.count == 1)
        #expect(try ChannelMessage.decode(sent.messages[0]) == .action(screenId: "1", action: .object(["kind": .string("seek"), "offset": .int(3)])))
    }

    @Test
    func requestWithoutShellIsAnsweredWithTransportOnce() throws {
        let sent = Outbox()
        let store = ChannelStore(features: features) { sent.messages.append($0) }

        try store.receive(#"{"v":1,"op":"request","requestId":"r1","port":"Store","method":"load","args":{}}"#)

        #expect(sent.messages.count == 1)
        #expect(try ChannelMessage.decode(sent.messages[0]) == .response(requestId: "r1", result: .transport("no shell capabilities")))
    }

    @Test
    func shellRepliesOnlyOnce() throws {
        let sent = Outbox()
        let store = ChannelStore(features: features) { sent.messages.append($0) }
        let shell = TwiceReplyingShell()
        store.shell = shell

        try store.receive(#"{"v":1,"op":"request","requestId":"r1","port":"Store","method":"load","args":{"key":"k"}}"#)

        #expect(shell.received == ["Store.load(key)"])
        #expect(sent.messages.count == 1)
        #expect(try ChannelMessage.decode(sent.messages[0]) == .response(requestId: "r1", result: .success(.string("v"))))
    }

    @Test
    func generatedContractListsSampleSlots() {
        #expect(ChannelContract.features == [ChannelFeature(name: "Sample", slots: ["main", "aside"])])
    }

    private func makeStore() -> ChannelStore {
        ChannelStore(features: features) { _ in }
    }

    private func mount(_ id: String, _ feature: String, parent: String? = nil, slot: String? = nil) -> String {
        ChannelMessage.mount(screenId: id, feature: feature, parentId: parent, slot: slot).encoded()
    }
}

@MainActor
private final class Outbox {
    var messages: [String] = []
}

@MainActor
private final class TwiceReplyingShell: ChannelShell {
    var received: [String] = []

    func handle(capability: String, method: String, args: [String: WireValue], reply: @escaping @MainActor (ShellResult) -> Void) {
        received.append("\(capability).\(method)(\(args.keys.sorted().joined(separator: ",")))")
        reply(.success(.string("v")))
        reply(.success(.string("again")))
    }
}

func fixtureText(_ name: String) -> String {
    // swift/RIBsKMPChannel/Tests/RIBsKMPChannelTests/이 파일 → 레포 루트
    let root = URL(fileURLWithPath: #filePath)
        .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
        .deletingLastPathComponent().deletingLastPathComponent()
    return (try? String(contentsOf: root.appendingPathComponent("fixtures/wire/\(name)"), encoding: .utf8)) ?? ""
}

func fixture(_ name: String) throws -> WireValue {
    try WireValue.parse(fixtureText(name))
}
