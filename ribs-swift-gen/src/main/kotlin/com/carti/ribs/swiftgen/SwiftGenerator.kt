package com.carti.ribs.swiftgen

/**
 * 스키마 JSON version 3(`docs/schema-json.md`)에서 iOS·macOS 셸이 쓰는 Swift 값 타입과 wire 코덱을 만든다(ADR-0025).
 * 생성 코드는 런타임 패키지 `RIBsKMPChannel`(`swift/RIBsKMPChannel`)의 `WireValue`·`Wire`를 쓴다.
 *
 * - 피처마다 상태 `struct`와 액션 `enum`(늘 `{"kind": …}` 객체).
 * - `types`의 struct는 `struct`, enum은 raw 값 enum·이름 enum·연관값 enum(판별 유니언)으로 나눈다.
 *   셸 기능 오류 타입으로 쓰인 enum은 연관값이 없어도 판별 유니언이다(`docs/wire-format.md`).
 * - wire `int32`는 Swift `Int`다. 디코딩할 때 32비트 범위를 검사한다.
 *
 * 스키마가 형식에 맞지 않으면 [IllegalArgumentException].
 */
public object SwiftGenerator {
    public fun generate(schemaJson: String): String = SwiftWriter(Schema.parse(schemaJson)).write()
}

private class SwiftWriter(private val schema: Schema) {
    private val types = schema.types.associateBy { it.name }
    private val errorTypes = schema.capabilities.flatMap { capability -> capability.methods.map { it.errorType } }.toSet()
    private val out = StringBuilder()

    fun write(): String {
        line("// 자동 생성: ribs-swift-gen, 스키마 version ${Schema.VERSION}. 고치지 말고 스키마에서 다시 만든다.")
        line("import Foundation")
        line("import RIBsKMPChannel")
        line()
        line("/// 이 스키마의 계약과 자식 슬롯. `ChannelStore(features: ChannelContract.features, send:)`에 넘긴다.")
        line("public enum ChannelContract {")
        line("    public static let features: [ChannelFeature] = [")
        schema.features.forEach { feature ->
            line("        ChannelFeature(name: ${quote(feature.name)}, slots: [${feature.slots.joinToString(", ", transform = ::quote)}]),")
        }
        line("    ]")
        line("}")
        schema.features.forEach { feature ->
            line()
            line("// MARK: - ${feature.name}")
            struct(feature.stateType, feature.stateFields)
            line()
            union(feature.actionType, feature.actions)
        }
        schema.types.forEach { named ->
            line()
            when (named) {
                is Schema.Struct -> struct(named.name, named.fields)
                is Schema.Enum -> when (form(named)) {
                    EnumForm.RAW_INT -> rawEnum(named, "Int", "Int32") { it.rawValue ?: error("missing raw value") }
                    EnumForm.RAW_STRING -> rawEnum(named, "String", "String") { quote(it.rawValue ?: it.name) }
                    EnumForm.NAME -> rawEnum(named, "String", "String") { quote(it.name) }
                    EnumForm.UNION -> union(named.name, named.cases)
                }
            }
        }
        line()
        line("// MARK: - 셸 기능")
        schema.capabilities.forEach { capability ->
            line()
            capabilityProtocol(capability)
        }
        line()
        shellRouter()
        return out.toString()
    }

    /**
     * 셸이 구현하는 셸 기능. 선언한 오류 타입을 던지면 `failure`, 그 밖의 오류는 `transport`로 간다
     * (플랫폼 오류: 연결 실패, 입출력 실패, 시간 초과 등).
     */
    private fun capabilityProtocol(capability: Schema.Capability) {
        line("/// 셸 기능 `${capability.name}`. `${capability.methods.first().errorType}` 등 선언한 오류는 `failure`, 그 밖의 오류는 `transport`로 보낸다.")
        line("@MainActor")
        line("public protocol ${capability.name}Shell: AnyObject {")
        capability.methods.forEach { method ->
            val params = method.params.joinToString(", ") { "${ident(it.name)}: ${swiftType(it.type)}" }
            val returns = method.returnType?.let { " -> ${swiftType(it)}" }.orEmpty()
            line("    func ${ident(method.name)}($params) async throws$returns")
        }
        line("}")
    }

    /** `ChannelStore.shell`에 넣는 라우터. `request`를 셸 기능 구현에 넘기고 결과를 `response`로 돌려준다. */
    private fun shellRouter() {
        line("/// `ChannelStore.shell`에 넣는다. 구현이 없는 셸 기능·함수, 읽을 수 없는 인자는 `transport`로 답한다.")
        line("@MainActor")
        line("public final class ChannelContractShell: ChannelShell {")
        schema.capabilities.forEach { line("    public var ${property(it.name)}: (any ${it.name}Shell)?") }
        line()
        line("    public init() {}")
        line()
        line("    public func handle(capability: String, method: String, args: [String: WireValue], reply: @escaping @MainActor (ShellResult) -> Void) {")
        line("        switch capability {")
        schema.capabilities.forEach { capability ->
            line("        case ${quote(capability.name)}:")
            line("            guard let shell = ${property(capability.name)} else {")
            line("                reply(.transport(\"no handler for shell capability '${capability.name}'\"))")
            line("                return")
            line("            }")
            line("            handle${capability.name}(shell, method: method, args: args, reply: reply)")
        }
        line("        default:")
        line("            reply(.transport(\"unknown shell capability '\\(capability)'\"))")
        line("        }")
        line("    }")
        schema.capabilities.forEach { capability ->
            line()
            line("    private func handle${capability.name}(_ shell: any ${capability.name}Shell, method: String, args: [String: WireValue], reply: @escaping @MainActor (ShellResult) -> Void) {")
            line("        switch method {")
            capability.methods.forEach { method -> methodCase(method) }
            line("        default:")
            line("            reply(.transport(\"unknown method '\\(method)' of shell capability '${capability.name}'\"))")
            line("        }")
            line("    }")
        }
        line("}")
    }

    private fun methodCase(method: Schema.Method) {
        line("        case ${quote(method.name)}:")
        method.params.forEachIndexed { i, param -> line("            let arg$i: ${swiftType(param.type)}") }
        if (method.params.isNotEmpty()) {
            line("            do {")
            method.params.forEachIndexed { i, param ->
                line("                arg$i = ${decode(param.type, "Wire.field(args, ${quote(param.name)})", quote("$.args." + param.name))}")
            }
            line("            } catch {")
            line("                reply(.transport(\"unreadable arguments: \\(error)\"))")
            line("                return")
            line("            }")
        }
        val call = "try await shell.${ident(method.name)}(${method.params.mapIndexed { i, p -> "${ident(p.name)}: arg$i" }.joinToString(", ")})"
        line("            Task { @MainActor in")
        line("                do {")
        if (method.returnType == null) {
            line("                    $call")
            line("                    reply(.success(nil))")
        } else {
            line("                    let value = $call")
            line("                    reply(.success(${encode(method.returnType, "value")}))")
        }
        line("                } catch let error as ${method.errorType} {")
        line("                    reply(.failure(error.wire))")
        line("                } catch {")
        line("                    reply(.transport(String(describing: error)))")
        line("                }")
        line("            }")
    }

    /** `HTTPStore` → `httpStore`, `SampleStorage` → `sampleStorage`. */
    private fun property(name: String): String {
        val upper = name.takeWhile { it.isUpperCase() }.length
        val lowered = when {
            upper <= 1 -> name.replaceFirstChar { it.lowercaseChar() }
            upper == name.length -> name.lowercase()
            else -> name.substring(0, upper - 1).lowercase() + name.substring(upper - 1)
        }
        return ident(lowered)
    }

    private fun struct(name: String, fields: List<Schema.Field>) {
        line("public struct $name: Hashable, Sendable {")
        fields.forEach { line("    public var ${ident(it.name)}: ${swiftType(it.type)}") }
        line()
        val params = fields.joinToString(", ") { "${ident(it.name)}: ${swiftType(it.type)}" }
        line("    public init($params) {")
        fields.forEach { line("        self.${ident(it.name)} = ${ident(it.name)}") }
        line("    }")
        line("}")
        line()
        line("extension $name: WireCodable {")
        line("    public init(wire: WireValue, path: String) throws {")
        line("        let object = try Wire.decodeObject(wire, path)")
        fields.forEach { field ->
            val decode = decode(field.type, "Wire.field(object, ${quote(field.name)})", "path + ${quote("." + field.name)}")
            line("        self.${ident(field.name)} = $decode")
        }
        line("    }")
        line()
        line("    public var wire: WireValue {")
        if (fields.isEmpty()) {
            line("        .object([:])")
        } else {
            line("        .object([")
            fields.forEach { line("            ${quote(it.name)}: ${encode(it.type, ident(it.name))},") }
            line("        ])")
        }
        line("    }")
        line("}")
    }

    private fun rawEnum(named: Schema.Enum, rawSwift: String, wireName: String, rawValue: (Schema.Case) -> String) {
        line("public enum ${named.name}: $rawSwift, Hashable, Sendable, CaseIterable {")
        named.cases.forEach { line("    case ${ident(it.name)} = ${rawValue(it)}") }
        line("}")
        line()
        line("extension ${named.name}: WireCodable {")
        line("    public init(wire: WireValue, path: String) throws {")
        line("        let raw = try Wire.decode$wireName(wire, path)")
        line("        guard let value = Self(rawValue: raw) else { throw WireDecodingError(path: path, reason: \"unknown enum value \\(raw)\") }")
        line("        self = value")
        line("    }")
        line()
        line("    public var wire: WireValue { Wire.encode$wireName(rawValue) }")
        line("}")
    }

    /** 판별 유니언. 재귀 case가 있을 수 있어 늘 `indirect`다. */
    private fun union(name: String, cases: List<Schema.Case>) {
        // 셸 기능 오류 타입은 셸 구현이 던지고 라우터가 잡는다.
        val error = if (name in errorTypes) ", Error" else ""
        line("public indirect enum $name: Hashable, Sendable$error {")
        cases.forEach { case ->
            val params = if (case.params.isEmpty()) "" else case.params.joinToString(", ", "(", ")") { "${ident(it.name)}: ${swiftType(it.type)}" }
            line("    case ${ident(case.name)}$params")
        }
        line("}")
        line()
        line("extension $name: WireCodable {")
        line("    public init(wire: WireValue, path: String) throws {")
        line("        let object = try Wire.decodeObject(wire, path)")
        line("        switch try Wire.decodeKind(object, path) {")
        cases.forEach { case ->
            line("        case ${quote(case.name)}:")
            if (case.params.isEmpty()) {
                line("            self = .${ident(case.name)}")
            } else {
                line("            self = .${ident(case.name)}(")
                case.params.forEachIndexed { i, param ->
                    val decode = decode(param.type, "Wire.field(object, ${quote(param.name)})", "path + ${quote("." + param.name)}")
                    line("                ${ident(param.name)}: $decode${if (i < case.params.lastIndex) "," else ""}")
                }
                line("            )")
            }
        }
        line("        case let kind:")
        line("            throw WireDecodingError(path: path + \".kind\", reason: \"unknown kind '\\(kind)'\")")
        line("        }")
        line("    }")
        line()
        line("    public var wire: WireValue {")
        line("        switch self {")
        cases.forEach { case ->
            if (case.params.isEmpty()) {
                line("        case .${ident(case.name)}:")
                line("            return .object([\"kind\": .string(${quote(case.name)})])")
            } else {
                val bindings = case.params.indices.joinToString(", ") { "p$it" }
                line("        case let .${ident(case.name)}($bindings):")
                line("            return .object([")
                line("                \"kind\": .string(${quote(case.name)}),")
                case.params.forEachIndexed { i, param -> line("                ${quote(param.name)}: ${encode(param.type, "p$i")},") }
                line("            ])")
            }
        }
        line("        }")
        line("    }")
        line("}")
    }

    private fun form(named: Schema.Enum): EnumForm = when {
        named.rawType == "int32" -> EnumForm.RAW_INT
        named.rawType == "string" -> EnumForm.RAW_STRING
        named.name in errorTypes || named.cases.any { it.params.isNotEmpty() } -> EnumForm.UNION
        else -> EnumForm.NAME
    }

    private fun swiftType(type: TypeRef): String = when (type) {
        is TypeRef.Primitive -> PRIMITIVES.getValue(type.name).swift
        is TypeRef.Optional -> "${swiftType(type.element)}?"
        is TypeRef.Array -> "[${swiftType(type.element)}]"
        is TypeRef.Set -> "Set<${swiftType(type.element)}>"
        is TypeRef.Dictionary -> "[${swiftType(type.key)}: ${swiftType(type.value)}]"
        is TypeRef.Named -> type.name
    }

    /** [value]·[path]는 Swift 식이다. 결과는 던질 수 있는 Swift 식이다. 중첩 클로저는 `v`·`p`를 가린다. */
    private fun decode(type: TypeRef, value: String, path: String): String = when (type) {
        is TypeRef.Primitive -> "try Wire.decode${PRIMITIVES.getValue(type.name).wire}($value, $path)"
        is TypeRef.Optional -> "try Wire.decodeOptional($value, $path) { v, p in ${decode(type.element, "v", "p")} }"
        is TypeRef.Array -> "try Wire.decodeArray($value, $path) { v, p in ${decode(type.element, "v", "p")} }"
        is TypeRef.Set -> "try Wire.decodeSet($value, $path) { v, p in ${decode(type.element, "v", "p")} }"
        is TypeRef.Dictionary -> when {
            isStringKey(type.key) ->
                "try Wire.decodeDictionary($value, $path) { v, p in ${decode(type.value, "v", "p")} }"
            isRawStringEnum(type.key) ->
                "try Wire.decodeDictionary($value, $path, key: { k, p in try ${(type.key as TypeRef.Named).name}(wire: .string(k), path: p) }) " +
                    "{ v, p in ${decode(type.value, "v", "p")} }"
            else ->
                "try Wire.decodePairs($value, $path, key: { v, p in ${decode(type.key, "v", "p")} }) " +
                    "{ v, p in ${decode(type.value, "v", "p")} }"
        }
        is TypeRef.Named -> "try ${type.name}(wire: $value, path: $path)"
    }

    /** [value]는 Swift 식이다. 결과는 `WireValue` 식이다. 중첩 클로저는 `$0`을 가린다. */
    private fun encode(type: TypeRef, value: String): String = when (type) {
        is TypeRef.Primitive -> "Wire.encode${PRIMITIVES.getValue(type.name).wire}($value)"
        is TypeRef.Optional -> "Wire.encodeOptional($value) { ${encode(type.element, "$0")} }"
        is TypeRef.Array -> ".array($value.map { ${encode(type.element, "$0")} })"
        is TypeRef.Set -> "Wire.encodeSet($value, order: ${order(type.element)}) { ${encode(type.element, "$0")} }"
        is TypeRef.Dictionary -> when {
            isStringKey(type.key) -> ".object($value.mapValues { ${encode(type.value, "$0")} })"
            isRawStringEnum(type.key) ->
                ".object(Dictionary(uniqueKeysWithValues: $value.map { (\$0.key.rawValue, ${encode(type.value, "$0.value")}) }))"
            else ->
                "Wire.encodePairs($value.map { (${encode(type.key, "$0.key")}, ${encode(type.value, "$0.value")}) }, order: ${order(type.key)})"
        }
        is TypeRef.Named -> "$value.wire"
    }

    /** set 원소·딕셔너리 키의 정렬(`docs/wire-format.md` 값 표). 기본형과 정수 raw 값 enum은 정렬하고, 64비트 정수는 문자열을 수로 비교한다. */
    private fun order(type: TypeRef): String = when {
        type is TypeRef.Primitive && type.name in setOf("int64", "uint64") -> ".numericStrings"
        type is TypeRef.Primitive -> ".natural"
        type is TypeRef.Named && (types[type.name] as? Schema.Enum)?.rawType == "int32" -> ".natural"
        else -> ".none"
    }

    private fun isStringKey(type: TypeRef) = type is TypeRef.Primitive && type.name == "string"

    private fun isRawStringEnum(type: TypeRef) = type is TypeRef.Named && (types[type.name] as? Schema.Enum)?.rawType == "string"

    private fun line(text: String = "") {
        out.append(text).append('\n')
    }
}

private enum class EnumForm { RAW_INT, RAW_STRING, NAME, UNION }

private class SwiftPrimitive(val swift: String, val wire: String)

private val PRIMITIVES = mapOf(
    "bool" to SwiftPrimitive("Bool", "Bool"),
    "int8" to SwiftPrimitive("Int8", "Int8"),
    "int16" to SwiftPrimitive("Int16", "Int16"),
    "int32" to SwiftPrimitive("Int", "Int32"),
    "uint8" to SwiftPrimitive("UInt8", "UInt8"),
    "uint16" to SwiftPrimitive("UInt16", "UInt16"),
    "uint32" to SwiftPrimitive("UInt32", "UInt32"),
    "int64" to SwiftPrimitive("Int64", "Int64"),
    "uint64" to SwiftPrimitive("UInt64", "UInt64"),
    "float32" to SwiftPrimitive("Float", "Float32"),
    "float64" to SwiftPrimitive("Double", "Float64"),
    "decimal" to SwiftPrimitive("Foundation.Decimal", "Decimal"),
    "string" to SwiftPrimitive("String", "String"),
    "url" to SwiftPrimitive("Foundation.URL", "URL"),
    "uuid" to SwiftPrimitive("Foundation.UUID", "UUID"),
    "timestamp-ms" to SwiftPrimitive("Foundation.Date", "Timestamp"),
    "bytes" to SwiftPrimitive("Foundation.Data", "Bytes"),
)

/** Swift 예약어는 백틱으로 감싼다. */
internal fun ident(name: String): String = if (name in SWIFT_KEYWORDS) "`$name`" else name

internal fun quote(text: String): String = "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

private val SWIFT_KEYWORDS = setOf(
    "associatedtype", "class", "deinit", "enum", "extension", "fileprivate", "func", "import", "init", "inout", "internal",
    "let", "operator", "private", "precedencegroup", "protocol", "public", "rethrows", "static", "struct", "subscript",
    "typealias", "var", "break", "case", "catch", "continue", "default", "defer", "do", "else", "fallthrough", "for",
    "guard", "if", "in", "repeat", "return", "throw", "switch", "where", "while", "Any", "as", "await", "false", "is",
    "nil", "self", "Self", "super", "throws", "true", "try",
)
