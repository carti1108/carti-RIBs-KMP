import Foundation

/// 채널 메시지 하나(docs/wire-format.md "envelope"). 모든 메시지는 `"v": 1`과 `op`를 가진다.
///
/// - 받을 때: `v`가 1이 아니거나, 모르는 `op`이거나, 필수 필드가 빠지면 `WireDecodingError`. 모르는 필드는 무시한다.
/// - 선택 필드(`parentId`, `slot`)는 없으면 빼서 보내고, 받을 때 `null`도 없는 것으로 본다.
public enum ChannelMessage: Equatable, Sendable {
    /// 코어 → 셸: 화면이 올라갔다.
    case mount(screenId: String, feature: String, parentId: String?, slot: String?)
    /// 코어 → 셸: 그 화면의 상태 전체 스냅숏.
    case render(screenId: String, state: WireValue)
    /// 코어 → 셸: 화면이 내려갔다.
    case unmount(screenId: String)
    /// 코어 → 셸: 셸 기능 호출. `capability`는 wire 필드 `port`다.
    case request(requestId: String, capability: String, method: String, args: [String: WireValue])
    /// 셸 → 코어: 사용자 액션.
    case action(screenId: String, action: WireValue)
    /// 셸 → 코어: `request`의 결과.
    case response(requestId: String, result: ShellResult)

    public static let version: Int64 = 1

    public static func decode(_ text: String) throws -> ChannelMessage {
        try decode(WireValue.parse(text))
    }

    public static func decode(_ value: WireValue) throws -> ChannelMessage {
        let object = try Wire.decodeObject(value, "$")
        guard case let .int(version)? = object["v"], version == Self.version else {
            throw WireDecodingError(path: "$.v", reason: "unsupported version")
        }
        let op = try required(object, "op")
        switch op {
        case "mount":
            return .mount(
                screenId: try required(object, "screenId"),
                feature: try required(object, "feature"),
                parentId: try optional(object, "parentId"),
                slot: try optional(object, "slot")
            )
        case "render":
            return .render(screenId: try required(object, "screenId"), state: try present(object, "state"))
        case "unmount":
            return .unmount(screenId: try required(object, "screenId"))
        case "request":
            return .request(
                requestId: try required(object, "requestId"),
                capability: try required(object, "port"),
                method: try required(object, "method"),
                args: try Wire.decodeObject(present(object, "args"), "$.args")
            )
        case "action":
            return .action(screenId: try required(object, "screenId"), action: try present(object, "action"))
        case "response":
            return .response(requestId: try required(object, "requestId"), result: try ShellResult(wire: present(object, "result")))
        default:
            throw WireDecodingError(path: "$.op", reason: "unknown op '\(op)'")
        }
    }

    public var wire: WireValue {
        var object: [String: WireValue] = ["v": .int(Self.version)]
        switch self {
        case let .mount(screenId, feature, parentId, slot):
            object["op"] = .string("mount")
            object["screenId"] = .string(screenId)
            object["feature"] = .string(feature)
            if let parentId { object["parentId"] = .string(parentId) }
            if let slot { object["slot"] = .string(slot) }
        case let .render(screenId, state):
            object["op"] = .string("render")
            object["screenId"] = .string(screenId)
            object["state"] = state
        case let .unmount(screenId):
            object["op"] = .string("unmount")
            object["screenId"] = .string(screenId)
        case let .request(requestId, capability, method, args):
            object["op"] = .string("request")
            object["requestId"] = .string(requestId)
            object["port"] = .string(capability)
            object["method"] = .string(method)
            object["args"] = .object(args)
        case let .action(screenId, action):
            object["op"] = .string("action")
            object["screenId"] = .string(screenId)
            object["action"] = action
        case let .response(requestId, result):
            object["op"] = .string("response")
            object["requestId"] = .string(requestId)
            object["result"] = result.wire
        }
        return .object(object)
    }

    public func encoded() -> String {
        wire.jsonString()
    }

    /// 있어야 하는 필드. `null`도 없는 것으로 본다.
    private static func present(_ object: [String: WireValue], _ name: String) throws -> WireValue {
        guard let value = object[name], value != .null else { throw WireDecodingError(path: "$", reason: "missing field '\(name)'") }
        return value
    }

    private static func required(_ object: [String: WireValue], _ name: String) throws -> String {
        try Wire.decodeString(present(object, name), "$.\(name)")
    }

    private static func optional(_ object: [String: WireValue], _ name: String) throws -> String? {
        try Wire.decodeOptional(Wire.field(object, name), "$.\(name)", Wire.decodeString)
    }
}

/// 셸 기능 결과(docs/wire-format.md). 선언한 오류는 `failure`, 셸이 결과를 만들지 못한 경우는 `transport`다.
public enum ShellResult: Equatable, Sendable {
    /// 반환값이 없으면 `nil`이고 wire에서 `value`가 빠진다.
    case success(WireValue?)
    case failure(WireValue)
    case transport(String)

    public init(wire: WireValue) throws {
        let object = try Wire.decodeObject(wire, "$.result")
        switch try Wire.decodeKind(object, "$.result") {
        case "success":
            if let value = object["value"], value != .null {
                self = .success(value)
            } else {
                self = .success(nil)
            }
        case "failure":
            guard let error = object["error"], error != .null else { throw WireDecodingError(path: "$.result", reason: "missing field 'error'") }
            self = .failure(error)
        case "transport":
            self = .transport(try Wire.decodeString(Wire.field(object, "message"), "$.result.message"))
        case let kind:
            throw WireDecodingError(path: "$.result.kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case let .success(value):
            var object: [String: WireValue] = ["kind": .string("success")]
            if let value { object["value"] = value }
            return .object(object)
        case let .failure(error):
            return .object(["kind": .string("failure"), "error": error])
        case let .transport(message):
            return .object(["kind": .string("transport"), "message": .string(message)])
        }
    }
}
