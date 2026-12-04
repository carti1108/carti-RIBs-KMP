import Foundation

/// JSON 값 하나. 정수와 소수를 나눠 들어 `int32` 자리에 `1.5`가 오면 디코딩에서 걸러낸다(docs/wire-format.md "디코딩 오류").
public enum WireValue: Sendable {
    case null
    case bool(Bool)
    case int(Int64)
    case double(Double)
    case string(String)
    case array([WireValue])
    case object([String: WireValue])
}

/// 같은 JSON 값인지 본다. 숫자는 값으로 비교한다(`1`과 `1.0`은 같다).
extension WireValue: Equatable {
    public static func == (lhs: WireValue, rhs: WireValue) -> Bool {
        switch (lhs, rhs) {
        case (.null, .null): true
        case let (.bool(a), .bool(b)): a == b
        case let (.int(a), .int(b)): a == b
        case let (.double(a), .double(b)): a == b
        case let (.int(a), .double(b)), let (.double(b), .int(a)): Double(a) == b
        case let (.string(a), .string(b)): a == b
        case let (.array(a), .array(b)): a == b
        case let (.object(a), .object(b)): a == b
        default: false
        }
    }
}

extension WireValue {
    /// UTF-8 JSON 텍스트 하나를 읽는다. JSON이 아니면 `WireDecodingError`.
    public static func parse(_ data: Data) throws -> WireValue {
        let object: Any
        do {
            object = try JSONSerialization.jsonObject(with: data, options: [.fragmentsAllowed])
        } catch {
            throw WireDecodingError(path: "$", reason: "not JSON")
        }
        return try from(object, path: "$")
    }

    public static func parse(_ text: String) throws -> WireValue {
        try parse(Data(text.utf8))
    }

    /// 키를 정렬한 UTF-8 JSON 텍스트.
    public func jsonData() -> Data {
        do {
            return try JSONSerialization.data(withJSONObject: foundationObject, options: [.fragmentsAllowed, .sortedKeys, .withoutEscapingSlashes])
        } catch {
            // 인코딩 쪽에서 NaN·무한대를 막으므로 여기 오지 않는다.
            preconditionFailure("WireValue cannot be written as JSON: \(error)")
        }
    }

    public func jsonString() -> String {
        String(decoding: jsonData(), as: UTF8.self)
    }

    private static func from(_ value: Any, path: String) throws -> WireValue {
        switch value {
        case is NSNull:
            return .null
        case let number as NSNumber:
            if CFGetTypeID(number) == CFBooleanGetTypeID() { return .bool(number.boolValue) }
            if CFNumberIsFloatType(number) { return .double(number.doubleValue) }
            return .int(number.int64Value)
        case let string as String:
            return .string(string)
        case let array as [Any]:
            return .array(try array.enumerated().map { index, element in try from(element, path: "\(path)[\(index)]") })
        case let object as [String: Any]:
            var result: [String: WireValue] = [:]
            for (key, element) in object {
                result[key] = try from(element, path: "\(path).\(key)")
            }
            return .object(result)
        default:
            throw WireDecodingError(path: path, reason: "unsupported JSON value")
        }
    }

    private var foundationObject: Any {
        switch self {
        case .null: return NSNull()
        case let .bool(value): return NSNumber(value: value)
        case let .int(value): return NSNumber(value: value)
        case let .double(value): return NSNumber(value: value)
        case let .string(value): return value
        case let .array(values): return values.map(\.foundationObject)
        case let .object(values): return values.mapValues(\.foundationObject)
        }
    }
}

/// 받은 값이 계약 타입에 정보를 잃지 않고 들어가지 않는다. [path]는 `$.tags[0].name` 꼴이다.
public struct WireDecodingError: Error, Equatable, CustomStringConvertible {
    public let path: String
    public let reason: String

    public init(path: String, reason: String) {
        self.path = path
        self.reason = reason
    }

    public var description: String { "\(path): \(reason)" }
}

/// 생성 타입이 따르는 wire 코덱.
public protocol WireCodable {
    init(wire: WireValue, path: String) throws
    var wire: WireValue { get }
}
