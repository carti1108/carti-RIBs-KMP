import Foundation

/// set 원소·딕셔너리 키를 wire에 쓸 때의 순서(docs/wire-format.md 값 표).
public enum WireOrder: Sendable {
    /// 순서를 정하지 않는다.
    case none
    /// 숫자는 값으로, 문자열은 UTF-16 사전순으로, `false`는 `true` 앞.
    case natural
    /// 10진 문자열로 가는 64비트 정수. 문자열을 수로 비교한다.
    case numericStrings
}

/// 생성 코드가 부르는 wire 규칙(docs/wire-format.md "값"). 디코딩은 `WireDecodingError`를 던지고, 인코딩할 수 없는 값은 계약 위반으로 멈춘다.
public enum Wire {
    // MARK: 객체

    public static func decodeObject(_ value: WireValue, _ path: String) throws -> [String: WireValue] {
        guard case let .object(object) = value else { throw WireDecodingError(path: path, reason: "expected object") }
        return object
    }

    /// 없는 필드는 `null`로 본다.
    public static func field(_ object: [String: WireValue], _ name: String) -> WireValue {
        object[name] ?? .null
    }

    public static func decodeKind(_ object: [String: WireValue], _ path: String) throws -> String {
        guard case let .string(kind)? = object["kind"] else { throw WireDecodingError(path: path + ".kind", reason: "missing field 'kind'") }
        return kind
    }

    // MARK: 기본형

    public static func decodeBool(_ value: WireValue, _ path: String) throws -> Bool {
        guard case let .bool(result) = value else { throw WireDecodingError(path: path, reason: "expected bool") }
        return result
    }

    public static func decodeInt8(_ value: WireValue, _ path: String) throws -> Int8 { try exact(value, path, "int8") }
    public static func decodeInt16(_ value: WireValue, _ path: String) throws -> Int16 { try exact(value, path, "int16") }
    /// wire `int32`는 Swift `Int`다. 32비트 범위만 받는다.
    public static func decodeInt32(_ value: WireValue, _ path: String) throws -> Int { Int(try exact(value, path, "int32") as Int32) }
    public static func decodeUInt8(_ value: WireValue, _ path: String) throws -> UInt8 { try exact(value, path, "uint8") }
    public static func decodeUInt16(_ value: WireValue, _ path: String) throws -> UInt16 { try exact(value, path, "uint16") }
    public static func decodeUInt32(_ value: WireValue, _ path: String) throws -> UInt32 { try exact(value, path, "uint32") }

    public static func decodeInt64(_ value: WireValue, _ path: String) throws -> Int64 {
        guard case let .string(text) = value, isInteger(text, signed: true), let result = Int64(text) else {
            throw WireDecodingError(path: path, reason: "expected int64 as a decimal string")
        }
        return result
    }

    public static func decodeUInt64(_ value: WireValue, _ path: String) throws -> UInt64 {
        guard case let .string(text) = value, isInteger(text, signed: false), let result = UInt64(text) else {
            throw WireDecodingError(path: path, reason: "expected uint64 as a decimal string")
        }
        return result
    }

    public static func decodeFloat32(_ value: WireValue, _ path: String) throws -> Float {
        let result = Float(try number(value, path, "float32"))
        guard result.isFinite else { throw WireDecodingError(path: path, reason: "float32 out of range") }
        return result
    }

    public static func decodeFloat64(_ value: WireValue, _ path: String) throws -> Double {
        try number(value, path, "float64")
    }

    public static func decodeDecimal(_ value: WireValue, _ path: String) throws -> Decimal {
        guard case let .string(text) = value, isDecimal(text), let result = Decimal(string: text, locale: posix) else {
            throw WireDecodingError(path: path, reason: "expected decimal string")
        }
        return result
    }

    public static func decodeString(_ value: WireValue, _ path: String) throws -> String {
        guard case let .string(result) = value else { throw WireDecodingError(path: path, reason: "expected string") }
        return result
    }

    public static func decodeURL(_ value: WireValue, _ path: String) throws -> URL {
        guard let result = URL(string: try decodeString(value, path)) else { throw WireDecodingError(path: path, reason: "not a URL") }
        return result
    }

    public static func decodeUUID(_ value: WireValue, _ path: String) throws -> UUID {
        guard let result = UUID(uuidString: try decodeString(value, path)) else { throw WireDecodingError(path: path, reason: "not a UUID") }
        return result
    }

    /// epoch 밀리초 정수.
    public static func decodeTimestamp(_ value: WireValue, _ path: String) throws -> Date {
        guard case let .int(millis) = value else { throw WireDecodingError(path: path, reason: "expected epoch milliseconds") }
        return Date(timeIntervalSince1970: Double(millis) / 1000)
    }

    public static func decodeBytes(_ value: WireValue, _ path: String) throws -> Data {
        guard let result = Data(base64Encoded: try decodeString(value, path)) else { throw WireDecodingError(path: path, reason: "not Base64") }
        return result
    }

    public static func encodeBool(_ value: Bool) -> WireValue { .bool(value) }
    public static func encodeInt8(_ value: Int8) -> WireValue { .int(Int64(value)) }
    public static func encodeInt16(_ value: Int16) -> WireValue { .int(Int64(value)) }

    public static func encodeInt32(_ value: Int) -> WireValue {
        precondition(Int32(exactly: value) != nil, "wire int32 cannot carry \(value); use Int64")
        return .int(Int64(value))
    }

    public static func encodeUInt8(_ value: UInt8) -> WireValue { .int(Int64(value)) }
    public static func encodeUInt16(_ value: UInt16) -> WireValue { .int(Int64(value)) }
    public static func encodeUInt32(_ value: UInt32) -> WireValue { .int(Int64(value)) }
    public static func encodeInt64(_ value: Int64) -> WireValue { .string(String(value)) }
    public static func encodeUInt64(_ value: UInt64) -> WireValue { .string(String(value)) }

    /// 짧은 10진 표기로 보낸다(`Float(0.1)`은 `0.1`).
    public static func encodeFloat32(_ value: Float) -> WireValue {
        precondition(value.isFinite, "wire cannot carry non-finite Float \(value)")
        return .double(Double(value.description) ?? Double(value))
    }

    public static func encodeFloat64(_ value: Double) -> WireValue {
        precondition(value.isFinite, "wire cannot carry non-finite Double \(value)")
        return .double(value)
    }

    public static func encodeDecimal(_ value: Decimal) -> WireValue { .string(value.description) }
    public static func encodeString(_ value: String) -> WireValue { .string(value) }
    public static func encodeURL(_ value: URL) -> WireValue { .string(value.absoluteString) }
    public static func encodeUUID(_ value: UUID) -> WireValue { .string(value.uuidString) }
    public static func encodeTimestamp(_ value: Date) -> WireValue { .int(Int64((value.timeIntervalSince1970 * 1000).rounded())) }
    public static func encodeBytes(_ value: Data) -> WireValue { .string(value.base64EncodedString()) }

    // MARK: 모음

    public static func decodeOptional<T>(_ value: WireValue, _ path: String, _ element: (WireValue, String) throws -> T) throws -> T? {
        if case .null = value { return nil }
        return try element(value, path)
    }

    public static func decodeArray<T>(_ value: WireValue, _ path: String, _ element: (WireValue, String) throws -> T) throws -> [T] {
        guard case let .array(values) = value else { throw WireDecodingError(path: path, reason: "expected array") }
        return try values.enumerated().map { index, item in try element(item, "\(path)[\(index)]") }
    }

    public static func decodeSet<T: Hashable>(_ value: WireValue, _ path: String, _ element: (WireValue, String) throws -> T) throws -> Set<T> {
        Set(try decodeArray(value, path, element))
    }

    /// 문자열 키 객체.
    public static func decodeDictionary<V>(_ value: WireValue, _ path: String, _ element: (WireValue, String) throws -> V) throws -> [String: V] {
        try decodeDictionary(value, path, key: { key, _ in key }, element)
    }

    /// 키를 바꿔 읽는 객체(문자열 raw 값 enum 키).
    public static func decodeDictionary<K: Hashable, V>(
        _ value: WireValue,
        _ path: String,
        key: (String, String) throws -> K,
        _ element: (WireValue, String) throws -> V
    ) throws -> [K: V] {
        var result: [K: V] = [:]
        for (name, item) in try decodeObject(value, path) {
            result[try key(name, "\(path).\(name)")] = try element(item, "\(path).\(name)")
        }
        return result
    }

    /// `[{"key": k, "value": v}]`. 같은 키가 두 번 오면 오류다.
    public static func decodePairs<K: Hashable, V>(
        _ value: WireValue,
        _ path: String,
        key: (WireValue, String) throws -> K,
        _ element: (WireValue, String) throws -> V
    ) throws -> [K: V] {
        guard case let .array(items) = value else { throw WireDecodingError(path: path, reason: "expected [{key, value}]") }
        var result: [K: V] = [:]
        for (index, item) in items.enumerated() {
            let itemPath = "\(path)[\(index)]"
            let pair = try decodeObject(item, itemPath)
            guard let rawKey = pair["key"] else { throw WireDecodingError(path: itemPath, reason: "missing field 'key'") }
            guard let rawValue = pair["value"] else { throw WireDecodingError(path: itemPath, reason: "missing field 'value'") }
            let decodedKey = try key(rawKey, itemPath + ".key")
            guard result[decodedKey] == nil else { throw WireDecodingError(path: itemPath + ".key", reason: "duplicate key") }
            result[decodedKey] = try element(rawValue, itemPath + ".value")
        }
        return result
    }

    public static func encodeOptional<T>(_ value: T?, _ element: (T) -> WireValue) -> WireValue {
        value.map(element) ?? .null
    }

    public static func encodeSet<T>(_ value: Set<T>, order: WireOrder, _ element: (T) -> WireValue) -> WireValue {
        .array(sorted(value.map(element), order: order))
    }

    public static func encodePairs(_ pairs: [(WireValue, WireValue)], order: WireOrder) -> WireValue {
        let keys = sorted(pairs.map(\.0), order: order)
        let byKey = pairs.map { (key: $0.0, value: $0.1) }
        return .array(keys.map { key in
            let value = byKey.first { $0.key == key }?.value ?? .null
            return .object(["key": key, "value": value])
        })
    }

    // MARK: 내부

    private static let posix = Locale(identifier: "en_US_POSIX")

    private static func exact<T: FixedWidthInteger>(_ value: WireValue, _ path: String, _ name: String) throws -> T {
        guard case let .int(number) = value else { throw WireDecodingError(path: path, reason: "expected \(name)") }
        guard let result = T(exactly: number) else { throw WireDecodingError(path: path, reason: "\(name) out of range: \(number)") }
        return result
    }

    private static func number(_ value: WireValue, _ path: String, _ name: String) throws -> Double {
        switch value {
        case let .int(number): Double(number)
        case let .double(number): number
        default: throw WireDecodingError(path: path, reason: "expected \(name)")
        }
    }

    private static func isInteger(_ text: String, signed: Bool) -> Bool {
        var digits = Substring(text)
        if signed, digits.first == "-" { digits = digits.dropFirst() }
        return !digits.isEmpty && digits.allSatisfy { $0.isASCII && $0.isNumber }
    }

    private static func isDecimal(_ text: String) -> Bool {
        let parts = text.split(separator: ".", omittingEmptySubsequences: false)
        guard parts.count <= 2, isInteger(String(parts[0]), signed: true) else { return false }
        return parts.count == 1 || isInteger(String(parts[1]), signed: false)
    }

    private static func sorted(_ values: [WireValue], order: WireOrder) -> [WireValue] {
        switch order {
        case .none: values
        case .natural: values.sorted { precedes($0, $1, numericStrings: false) }
        case .numericStrings: values.sorted { precedes($0, $1, numericStrings: true) }
        }
    }

    private static func precedes(_ lhs: WireValue, _ rhs: WireValue, numericStrings: Bool) -> Bool {
        switch (lhs, rhs) {
        case let (.int(a), .int(b)): return a < b
        case let (.int(a), .double(b)): return Double(a) < b
        case let (.double(a), .int(b)): return a < Double(b)
        case let (.double(a), .double(b)): return a < b
        case let (.bool(a), .bool(b)): return !a && b
        case let (.string(a), .string(b)):
            if numericStrings, isInteger(a, signed: true), isInteger(b, signed: true) { return integerPrecedes(a, b) }
            return a.utf16.lexicographicallyPrecedes(b.utf16)
        default: return false
        }
    }

    /// 크기 제한 없는 10진 정수 문자열 비교.
    private static func integerPrecedes(_ lhs: String, _ rhs: String) -> Bool {
        let leftNegative = lhs.hasPrefix("-")
        let rightNegative = rhs.hasPrefix("-")
        if leftNegative != rightNegative { return leftNegative }
        let a = magnitude(lhs)
        let b = magnitude(rhs)
        let smaller = a.count != b.count ? a.count < b.count : a < b
        let equal = a == b
        return leftNegative ? (!smaller && !equal) : smaller
    }

    private static func magnitude(_ text: String) -> String {
        let digits = text.drop { $0 == "-" }.drop { $0 == "0" }
        return digits.isEmpty ? "0" : String(digits)
    }
}
