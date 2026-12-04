import Foundation
import Observation

/// 계약(피처) 하나의 이름과 자식 슬롯. 생성 코드의 `ChannelContract.features`가 만든다.
public struct ChannelFeature: Hashable, Sendable {
    public let name: String
    public let slots: [String]

    public init(name: String, slots: [String]) {
        self.name = name
        self.slots = slots
    }
}

/// 셸에 올라간 화면 하나.
public struct ChannelScreen: Equatable, Sendable {
    public let id: String
    public let feature: String
    public let parentId: String?
    public let slot: String?
    /// 마지막 `render`의 상태. 첫 `render` 전에는 `nil`이고, 셸은 그때 화면을 그리지 않는다.
    public internal(set) var state: WireValue?
    /// 슬롯 이름 → 그 자리의 자식 화면 id.
    public internal(set) var children: [String: String]
}

/// 셸 기능을 처리하는 쪽. `reply`는 요청 하나에 한 번만 부른다(두 번째부터는 버린다).
@MainActor
public protocol ChannelShell: AnyObject {
    func handle(capability: String, method: String, args: [String: WireValue], reply: @escaping @MainActor (ShellResult) -> Void)
}

public enum ChannelStoreError: Error, Equatable {
    /// 메시지가 wire 규칙에 맞지 않는다.
    case malformed(WireDecodingError)
    /// 셸 → 코어 방향의 `op`(`action`, `response`)를 받았다.
    case unexpectedOp(String)
    case unknownFeature(String)
    case unknownScreen(String)
    case duplicateScreen(String)
    /// 자식 `mount`에 `slot`이 없다.
    case missingSlot(screenId: String)
    /// 부모 계약이 선언하지 않은 슬롯이다.
    case undeclaredSlot(feature: String, slot: String)
    /// 그 슬롯에 이미 다른 화면이 있다.
    case slotOccupied(parentId: String, slot: String)
}

/// 셸 쪽 채널 스토어(docs/wire-format.md "화면 수명"·"화면 트리"). 코어가 보낸 메시지로 화면 id 트리와 화면별 상태를 든다.
///
/// - `mount`: 맨 위 화면이면 `roots` 끝에, 자식이면 부모의 슬롯에 놓는다. 모르는 계약, 선언하지 않은 슬롯, 차 있는 슬롯은 오류다.
/// - `render`: 그 화면의 상태를 바꾼다.
/// - `unmount`: 그 화면과 아래 화면을 모두 지운다. 이미 지운 화면의 `unmount`는 무시한다.
/// - `request`: `shell`에 넘기고 `response`를 한 번 보낸다. `shell`이 없으면 `transport`로 답한다.
///
/// 메인 스레드에서만 쓴다. 셸은 코어가 보낸 문자열을 `receive(_:)`로 넘긴다.
@MainActor
@Observable
public final class ChannelStore {
    public private(set) var roots: [String] = []
    public private(set) var screens: [String: ChannelScreen] = [:]

    @ObservationIgnored public weak var shell: (any ChannelShell)?
    @ObservationIgnored private let features: [String: ChannelFeature]
    @ObservationIgnored private let deliver: @MainActor (String) -> Void

    /// `send`는 셸 → 코어 메시지를 코어의 `receive`로 넘긴다.
    public init(features: [ChannelFeature], send: @escaping @MainActor (String) -> Void) {
        self.features = Dictionary(features.map { ($0.name, $0) }, uniquingKeysWith: { first, _ in first })
        self.deliver = send
    }

    public func receive(_ text: String) throws(ChannelStoreError) {
        let message: ChannelMessage
        do {
            message = try ChannelMessage.decode(text)
        } catch let error as WireDecodingError {
            throw .malformed(error)
        } catch {
            throw .malformed(WireDecodingError(path: "$", reason: "\(error)"))
        }
        switch message {
        case let .mount(screenId, feature, parentId, slot):
            try mount(screenId, feature: feature, parentId: parentId, slot: slot)
        case let .render(screenId, state):
            guard screens[screenId] != nil else { throw .unknownScreen(screenId) }
            screens[screenId]?.state = state
        case let .unmount(screenId):
            unmount(screenId)
        case let .request(requestId, capability, method, args):
            handle(requestId: requestId, capability: capability, method: method, args: args)
        case .action:
            throw .unexpectedOp("action")
        case .response:
            throw .unexpectedOp("response")
        }
    }

    /// 화면의 액션을 코어로 보낸다. 올라가 있지 않은 화면이면 보내지 않는다(코어도 버린다).
    public func send<Action: WireCodable>(_ action: Action, to screenId: String) {
        guard screens[screenId] != nil else { return }
        deliver(ChannelMessage.action(screenId: screenId, action: action.wire).encoded())
    }

    /// 화면 상태를 계약 타입으로 읽는다. 첫 `render` 전이거나 화면이 없으면 `nil`.
    public func state<State: WireCodable>(of screenId: String, as type: State.Type = State.self) throws -> State? {
        guard let state = screens[screenId]?.state else { return nil }
        return try State(wire: state, path: "$.state")
    }

    /// 부모 화면의 그 슬롯에 놓인 자식 화면 id.
    public func child(of parentId: String, slot: String) -> String? {
        screens[parentId]?.children[slot]
    }

    private func mount(_ screenId: String, feature: String, parentId: String?, slot: String?) throws(ChannelStoreError) {
        guard features[feature] != nil else { throw .unknownFeature(feature) }
        guard screens[screenId] == nil else { throw .duplicateScreen(screenId) }
        if let parentId {
            guard let parent = screens[parentId] else { throw .unknownScreen(parentId) }
            guard let slot else { throw .missingSlot(screenId: screenId) }
            guard features[parent.feature]?.slots.contains(slot) == true else { throw .undeclaredSlot(feature: parent.feature, slot: slot) }
            guard parent.children[slot] == nil else { throw .slotOccupied(parentId: parentId, slot: slot) }
            screens[parentId]?.children[slot] = screenId
        } else {
            roots.append(screenId)
        }
        screens[screenId] = ChannelScreen(id: screenId, feature: feature, parentId: parentId, slot: slot, state: nil, children: [:])
    }

    private func unmount(_ screenId: String) {
        guard let screen = screens[screenId] else { return }
        for child in screen.children.values {
            unmount(child)
        }
        screens[screenId] = nil
        if let parentId = screen.parentId, let slot = screen.slot {
            screens[parentId]?.children[slot] = nil
        } else {
            roots.removeAll { $0 == screenId }
        }
    }

    private func handle(requestId: String, capability: String, method: String, args: [String: WireValue]) {
        let once = ReplyOnce()
        let reply: @MainActor (ShellResult) -> Void = { [weak self] result in
            guard once.claim() else { return }
            self?.deliver(ChannelMessage.response(requestId: requestId, result: result).encoded())
        }
        guard let shell else {
            reply(.transport("no shell capabilities"))
            return
        }
        shell.handle(capability: capability, method: method, args: args, reply: reply)
    }
}

/// 응답을 한 번만 보내게 한다.
@MainActor
private final class ReplyOnce {
    private var replied = false

    func claim() -> Bool {
        guard !replied else { return false }
        replied = true
        return true
    }
}
