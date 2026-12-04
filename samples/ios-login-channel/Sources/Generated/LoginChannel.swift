// 자동 생성: ribs-swift-gen, 스키마 version 3. 고치지 말고 스키마에서 다시 만든다.
import Foundation
import RIBsKMPChannel

/// 이 스키마의 계약과 자식 슬롯. `ChannelStore(features: ChannelContract.features, send:)`에 넘긴다.
public enum ChannelContract {
    public static let features: [ChannelFeature] = [
        ChannelFeature(name: "Root", slots: ["content"]),
        ChannelFeature(name: "LoggedOut", slots: []),
        ChannelFeature(name: "LoggedIn", slots: ["list", "detail"]),
        ChannelFeature(name: "TodoList", slots: []),
        ChannelFeature(name: "TodoDetail", slots: []),
    ]
}

// MARK: - Root
public struct RootViewState: Hashable, Sendable {
    public var userName: String?

    public init(userName: String?) {
        self.userName = userName
    }
}

extension RootViewState: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.userName = try Wire.decodeOptional(Wire.field(object, "userName"), path + ".userName") { v, p in try Wire.decodeString(v, p) }
    }

    public var wire: WireValue {
        .object([
            "userName": Wire.encodeOptional(userName) { Wire.encodeString($0) },
        ])
    }
}

public indirect enum RootViewAction: Hashable, Sendable {
    case backPressed
}

extension RootViewAction: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "backPressed":
            self = .backPressed
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case .backPressed:
            return .object(["kind": .string("backPressed")])
        }
    }
}

// MARK: - LoggedOut
public struct LoggedOutViewState: Hashable, Sendable {
    public var isLoading: Bool
    public var errorMessage: String?

    public init(isLoading: Bool, errorMessage: String?) {
        self.isLoading = isLoading
        self.errorMessage = errorMessage
    }
}

extension LoggedOutViewState: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.isLoading = try Wire.decodeBool(Wire.field(object, "isLoading"), path + ".isLoading")
        self.errorMessage = try Wire.decodeOptional(Wire.field(object, "errorMessage"), path + ".errorMessage") { v, p in try Wire.decodeString(v, p) }
    }

    public var wire: WireValue {
        .object([
            "isLoading": Wire.encodeBool(isLoading),
            "errorMessage": Wire.encodeOptional(errorMessage) { Wire.encodeString($0) },
        ])
    }
}

public indirect enum LoggedOutViewAction: Hashable, Sendable {
    case loginTapped(rawName: String)
}

extension LoggedOutViewAction: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "loginTapped":
            self = .loginTapped(
                rawName: try Wire.decodeString(Wire.field(object, "rawName"), path + ".rawName")
            )
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case let .loginTapped(p0):
            return .object([
                "kind": .string("loginTapped"),
                "rawName": Wire.encodeString(p0),
            ])
        }
    }
}

// MARK: - LoggedIn
public struct LoggedInViewState: Hashable, Sendable {
    public var userName: String
    public var sessionSeconds: Int

    public init(userName: String, sessionSeconds: Int) {
        self.userName = userName
        self.sessionSeconds = sessionSeconds
    }
}

extension LoggedInViewState: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.userName = try Wire.decodeString(Wire.field(object, "userName"), path + ".userName")
        self.sessionSeconds = try Wire.decodeInt32(Wire.field(object, "sessionSeconds"), path + ".sessionSeconds")
    }

    public var wire: WireValue {
        .object([
            "userName": Wire.encodeString(userName),
            "sessionSeconds": Wire.encodeInt32(sessionSeconds),
        ])
    }
}

public indirect enum LoggedInViewAction: Hashable, Sendable {
    case logoutTapped
}

extension LoggedInViewAction: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "logoutTapped":
            self = .logoutTapped
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case .logoutTapped:
            return .object(["kind": .string("logoutTapped")])
        }
    }
}

// MARK: - TodoList
public struct TodoListViewState: Hashable, Sendable {
    public var todos: [Todo]

    public init(todos: [Todo]) {
        self.todos = todos
    }
}

extension TodoListViewState: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.todos = try Wire.decodeArray(Wire.field(object, "todos"), path + ".todos") { v, p in try Todo(wire: v, path: p) }
    }

    public var wire: WireValue {
        .object([
            "todos": .array(todos.map { $0.wire }),
        ])
    }
}

public indirect enum TodoListViewAction: Hashable, Sendable {
    case todoTapped(id: Int64)
}

extension TodoListViewAction: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "todoTapped":
            self = .todoTapped(
                id: try Wire.decodeInt64(Wire.field(object, "id"), path + ".id")
            )
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case let .todoTapped(p0):
            return .object([
                "kind": .string("todoTapped"),
                "id": Wire.encodeInt64(p0),
            ])
        }
    }
}

// MARK: - TodoDetail
public struct TodoDetailViewState: Hashable, Sendable {
    public var title: String
    public var isDone: Bool

    public init(title: String, isDone: Bool) {
        self.title = title
        self.isDone = isDone
    }
}

extension TodoDetailViewState: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.title = try Wire.decodeString(Wire.field(object, "title"), path + ".title")
        self.isDone = try Wire.decodeBool(Wire.field(object, "isDone"), path + ".isDone")
    }

    public var wire: WireValue {
        .object([
            "title": Wire.encodeString(title),
            "isDone": Wire.encodeBool(isDone),
        ])
    }
}

public indirect enum TodoDetailViewAction: Hashable, Sendable {
    case backTapped
    case toggleDoneTapped
}

extension TodoDetailViewAction: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "backTapped":
            self = .backTapped
        case "toggleDoneTapped":
            self = .toggleDoneTapped
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case .backTapped:
            return .object(["kind": .string("backTapped")])
        case .toggleDoneTapped:
            return .object(["kind": .string("toggleDoneTapped")])
        }
    }
}

public struct Todo: Hashable, Sendable {
    public var id: Int64
    public var title: String
    public var isDone: Bool

    public init(id: Int64, title: String, isDone: Bool) {
        self.id = id
        self.title = title
        self.isDone = isDone
    }
}

extension Todo: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.id = try Wire.decodeInt64(Wire.field(object, "id"), path + ".id")
        self.title = try Wire.decodeString(Wire.field(object, "title"), path + ".title")
        self.isDone = try Wire.decodeBool(Wire.field(object, "isDone"), path + ".isDone")
    }

    public var wire: WireValue {
        .object([
            "id": Wire.encodeInt64(id),
            "title": Wire.encodeString(title),
            "isDone": Wire.encodeBool(isDone),
        ])
    }
}

// MARK: - 셸 기능

/// `ChannelStore.shell`에 넣는다. 구현이 없는 셸 기능·함수, 읽을 수 없는 인자는 `transport`로 답한다.
@MainActor
public final class ChannelContractShell: ChannelShell {

    public init() {}

    public func handle(capability: String, method: String, args: [String: WireValue], reply: @escaping @MainActor (ShellResult) -> Void) {
        switch capability {
        default:
            reply(.transport("unknown shell capability '\(capability)'"))
        }
    }
}
