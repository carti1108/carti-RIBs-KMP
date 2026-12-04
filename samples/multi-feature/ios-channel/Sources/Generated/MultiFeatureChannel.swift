// 자동 생성: ribs-swift-gen, 스키마 version 3. 고치지 말고 스키마에서 다시 만든다.
import Foundation
import RIBsKMPChannel

/// 이 스키마의 계약과 자식 슬롯. `ChannelStore(features: ChannelContract.features, send:)`에 넘긴다.
public enum ChannelContract {
    public static let features: [ChannelFeature] = [
        ChannelFeature(name: "Root", slots: ["main", "overlay"]),
        ChannelFeature(name: "Login", slots: []),
        ChannelFeature(name: "Signup", slots: []),
        ChannelFeature(name: "Todo", slots: []),
        ChannelFeature(name: "Settings", slots: []),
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

// MARK: - Login
public struct LoginViewState: Hashable, Sendable {
    public var errorMessage: String?

    public init(errorMessage: String?) {
        self.errorMessage = errorMessage
    }
}

extension LoginViewState: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.errorMessage = try Wire.decodeOptional(Wire.field(object, "errorMessage"), path + ".errorMessage") { v, p in try Wire.decodeString(v, p) }
    }

    public var wire: WireValue {
        .object([
            "errorMessage": Wire.encodeOptional(errorMessage) { Wire.encodeString($0) },
        ])
    }
}

public indirect enum LoginViewAction: Hashable, Sendable {
    case loginTapped(rawName: String)
    case signupTapped
}

extension LoginViewAction: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "loginTapped":
            self = .loginTapped(
                rawName: try Wire.decodeString(Wire.field(object, "rawName"), path + ".rawName")
            )
        case "signupTapped":
            self = .signupTapped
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
        case .signupTapped:
            return .object(["kind": .string("signupTapped")])
        }
    }
}

// MARK: - Signup
public struct SignupViewState: Hashable, Sendable {
    public var errorMessage: String?

    public init(errorMessage: String?) {
        self.errorMessage = errorMessage
    }
}

extension SignupViewState: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.errorMessage = try Wire.decodeOptional(Wire.field(object, "errorMessage"), path + ".errorMessage") { v, p in try Wire.decodeString(v, p) }
    }

    public var wire: WireValue {
        .object([
            "errorMessage": Wire.encodeOptional(errorMessage) { Wire.encodeString($0) },
        ])
    }
}

public indirect enum SignupViewAction: Hashable, Sendable {
    case cancelTapped
    case signupTapped(rawName: String)
}

extension SignupViewAction: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "cancelTapped":
            self = .cancelTapped
        case "signupTapped":
            self = .signupTapped(
                rawName: try Wire.decodeString(Wire.field(object, "rawName"), path + ".rawName")
            )
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case .cancelTapped:
            return .object(["kind": .string("cancelTapped")])
        case let .signupTapped(p0):
            return .object([
                "kind": .string("signupTapped"),
                "rawName": Wire.encodeString(p0),
            ])
        }
    }
}

// MARK: - Todo
public struct TodoViewState: Hashable, Sendable {
    public var userName: String
    public var items: [TodoItem]
    public var isLoading: Bool
    public var errorMessage: String?
    public var notice: String?

    public init(userName: String, items: [TodoItem], isLoading: Bool, errorMessage: String?, notice: String?) {
        self.userName = userName
        self.items = items
        self.isLoading = isLoading
        self.errorMessage = errorMessage
        self.notice = notice
    }
}

extension TodoViewState: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.userName = try Wire.decodeString(Wire.field(object, "userName"), path + ".userName")
        self.items = try Wire.decodeArray(Wire.field(object, "items"), path + ".items") { v, p in try TodoItem(wire: v, path: p) }
        self.isLoading = try Wire.decodeBool(Wire.field(object, "isLoading"), path + ".isLoading")
        self.errorMessage = try Wire.decodeOptional(Wire.field(object, "errorMessage"), path + ".errorMessage") { v, p in try Wire.decodeString(v, p) }
        self.notice = try Wire.decodeOptional(Wire.field(object, "notice"), path + ".notice") { v, p in try Wire.decodeString(v, p) }
    }

    public var wire: WireValue {
        .object([
            "userName": Wire.encodeString(userName),
            "items": .array(items.map { $0.wire }),
            "isLoading": Wire.encodeBool(isLoading),
            "errorMessage": Wire.encodeOptional(errorMessage) { Wire.encodeString($0) },
            "notice": Wire.encodeOptional(notice) { Wire.encodeString($0) },
        ])
    }
}

public indirect enum TodoViewAction: Hashable, Sendable {
    case fileReceived(name: String, text: String)
    case listCopied(succeeded: Bool)
    case retryTapped
    case settingsTapped
    case toggleTapped(id: Int)
}

extension TodoViewAction: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "fileReceived":
            self = .fileReceived(
                name: try Wire.decodeString(Wire.field(object, "name"), path + ".name"),
                text: try Wire.decodeString(Wire.field(object, "text"), path + ".text")
            )
        case "listCopied":
            self = .listCopied(
                succeeded: try Wire.decodeBool(Wire.field(object, "succeeded"), path + ".succeeded")
            )
        case "retryTapped":
            self = .retryTapped
        case "settingsTapped":
            self = .settingsTapped
        case "toggleTapped":
            self = .toggleTapped(
                id: try Wire.decodeInt32(Wire.field(object, "id"), path + ".id")
            )
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case let .fileReceived(p0, p1):
            return .object([
                "kind": .string("fileReceived"),
                "name": Wire.encodeString(p0),
                "text": Wire.encodeString(p1),
            ])
        case let .listCopied(p0):
            return .object([
                "kind": .string("listCopied"),
                "succeeded": Wire.encodeBool(p0),
            ])
        case .retryTapped:
            return .object(["kind": .string("retryTapped")])
        case .settingsTapped:
            return .object(["kind": .string("settingsTapped")])
        case let .toggleTapped(p0):
            return .object([
                "kind": .string("toggleTapped"),
                "id": Wire.encodeInt32(p0),
            ])
        }
    }
}

// MARK: - Settings
public struct SettingsViewState: Hashable, Sendable {
    public var userName: String

    public init(userName: String) {
        self.userName = userName
    }
}

extension SettingsViewState: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.userName = try Wire.decodeString(Wire.field(object, "userName"), path + ".userName")
    }

    public var wire: WireValue {
        .object([
            "userName": Wire.encodeString(userName),
        ])
    }
}

public indirect enum SettingsViewAction: Hashable, Sendable {
    case closeTapped
    case logoutTapped
}

extension SettingsViewAction: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "closeTapped":
            self = .closeTapped
        case "logoutTapped":
            self = .logoutTapped
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case .closeTapped:
            return .object(["kind": .string("closeTapped")])
        case .logoutTapped:
            return .object(["kind": .string("logoutTapped")])
        }
    }
}

public struct TodoItem: Hashable, Sendable {
    public var id: Int
    public var title: String
    public var isDone: Bool

    public init(id: Int, title: String, isDone: Bool) {
        self.id = id
        self.title = title
        self.isDone = isDone
    }
}

extension TodoItem: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        self.id = try Wire.decodeInt32(Wire.field(object, "id"), path + ".id")
        self.title = try Wire.decodeString(Wire.field(object, "title"), path + ".title")
        self.isDone = try Wire.decodeBool(Wire.field(object, "isDone"), path + ".isDone")
    }

    public var wire: WireValue {
        .object([
            "id": Wire.encodeInt32(id),
            "title": Wire.encodeString(title),
            "isDone": Wire.encodeBool(isDone),
        ])
    }
}

public indirect enum SecureStorageError: Hashable, Sendable, Error {
    case denied
}

extension SecureStorageError: WireCodable {
    public init(wire: WireValue, path: String) throws {
        let object = try Wire.decodeObject(wire, path)
        switch try Wire.decodeKind(object, path) {
        case "denied":
            self = .denied
        case let kind:
            throw WireDecodingError(path: path + ".kind", reason: "unknown kind '\(kind)'")
        }
    }

    public var wire: WireValue {
        switch self {
        case .denied:
            return .object(["kind": .string("denied")])
        }
    }
}

// MARK: - 셸 기능

/// 셸 기능 `SecureStorage`. `SecureStorageError` 등 선언한 오류는 `failure`, 그 밖의 오류는 `transport`로 보낸다.
@MainActor
public protocol SecureStorageShell: AnyObject {
    func read(key: String) async throws -> String?
    func write(key: String, value: String) async throws
    func delete(key: String) async throws
}

/// `ChannelStore.shell`에 넣는다. 구현이 없는 셸 기능·함수, 읽을 수 없는 인자는 `transport`로 답한다.
@MainActor
public final class ChannelContractShell: ChannelShell {
    public var secureStorage: (any SecureStorageShell)?

    public init() {}

    public func handle(capability: String, method: String, args: [String: WireValue], reply: @escaping @MainActor (ShellResult) -> Void) {
        switch capability {
        case "SecureStorage":
            guard let shell = secureStorage else {
                reply(.transport("no handler for shell capability 'SecureStorage'"))
                return
            }
            handleSecureStorage(shell, method: method, args: args, reply: reply)
        default:
            reply(.transport("unknown shell capability '\(capability)'"))
        }
    }

    private func handleSecureStorage(_ shell: any SecureStorageShell, method: String, args: [String: WireValue], reply: @escaping @MainActor (ShellResult) -> Void) {
        switch method {
        case "read":
            let arg0: String
            do {
                arg0 = try Wire.decodeString(Wire.field(args, "key"), "$.args.key")
            } catch {
                reply(.transport("unreadable arguments: \(error)"))
                return
            }
            Task { @MainActor in
                do {
                    let value = try await shell.read(key: arg0)
                    reply(.success(Wire.encodeOptional(value) { Wire.encodeString($0) }))
                } catch let error as SecureStorageError {
                    reply(.failure(error.wire))
                } catch {
                    reply(.transport(String(describing: error)))
                }
            }
        case "write":
            let arg0: String
            let arg1: String
            do {
                arg0 = try Wire.decodeString(Wire.field(args, "key"), "$.args.key")
                arg1 = try Wire.decodeString(Wire.field(args, "value"), "$.args.value")
            } catch {
                reply(.transport("unreadable arguments: \(error)"))
                return
            }
            Task { @MainActor in
                do {
                    try await shell.write(key: arg0, value: arg1)
                    reply(.success(nil))
                } catch let error as SecureStorageError {
                    reply(.failure(error.wire))
                } catch {
                    reply(.transport(String(describing: error)))
                }
            }
        case "delete":
            let arg0: String
            do {
                arg0 = try Wire.decodeString(Wire.field(args, "key"), "$.args.key")
            } catch {
                reply(.transport("unreadable arguments: \(error)"))
                return
            }
            Task { @MainActor in
                do {
                    try await shell.delete(key: arg0)
                    reply(.success(nil))
                } catch let error as SecureStorageError {
                    reply(.failure(error.wire))
                } catch {
                    reply(.transport(String(describing: error)))
                }
            }
        default:
            reply(.transport("unknown method '\(method)' of shell capability 'SecureStorage'"))
        }
    }
}
