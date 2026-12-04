package com.carti.ribs.channel

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.descriptors.nonNullOriginal
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 화면 계약(상태·액션 serializer)에서 스키마 JSON(`docs/schema-json.md`)을 만든다.
 * 타입은 중립 이름(`int32`, `timestamp-ms`…)으로 쓴다(ADR-0020).
 *
 * 다른 구현 전용 필드(`interfaceModule`, 인자 `label`)는 쓰지 않는다.
 * `types`는 처음 쓰인 순서다.
 */
public object WireSchema {
    /**
     * 스키마 JSON 형식 버전. wire `v`와 따로 간다. 두 레포는 이 번호가 같을 때만 서로의 스키마를 읽는다(ADR-0022).
     * 3: `features[].hasChildSlots` 대신 `features[].slots`.
     */
    public const val VERSION: Int = 3

    /**
     * 화면 하나의 계약. [state]는 `data class`, [action]은 sealed 타입의 디스크립터다.
     * [slots]는 자식 화면을 둘 슬롯 이름이고, wire `mount.slot` 값이 된다. 자식이 없으면 비운다.
     * 슬롯 이름이 비었거나 겹치면 [IllegalArgumentException].
     */
    public class Feature(
        public val name: String,
        public val state: SerialDescriptor,
        public val action: SerialDescriptor,
        public val slots: List<String> = emptyList(),
    ) {
        init {
            require(slots.none { it.isEmpty() }) { "feature '$name' has an empty slot name" }
            val duplicates = slots.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
            require(duplicates.isEmpty()) { "feature '$name' has duplicate slot names: $duplicates" }
        }
    }

    /**
     * [shellCapabilities]는 코어가 채널로 부르는 셸 기능이다(ADR-0023). 없으면 `shellCapabilities` 필드를 뺀다.
     * 계약이 wire 규칙으로 나타낼 수 없으면(지원하지 않는 타입, 이름 충돌, `kind` 필드) [IllegalArgumentException].
     * 모든 case에 필드가 없는 sealed는 셸 기능 오류 타입으로만 쓸 수 있다. 값 자리에서는 이름 enum과 구별되지 않아 `enum class`를 쓴다.
     */
    public fun build(features: List<Feature>, shellCapabilities: List<ShellCapability> = emptyList()): JsonObject {
        val duplicates = shellCapabilities.groupingBy { it.name }.eachCount().filterValues { it > 1 }.keys
        require(duplicates.isEmpty()) { "duplicate shell capabilities: $duplicates" }
        val types = SchemaTypes(errorTypes = shellCapabilities.flatMap { it.methods }.map { it.errors.descriptor }.toSet())
        val builtFeatures = features.map(types::feature)
        val builtCapabilities = shellCapabilities.map(types::shellCapability)
        return buildJsonObject {
            put("version", VERSION)
            put("features", JsonArray(builtFeatures))
            put("types", JsonArray(types.definitions()))
            if (builtCapabilities.isNotEmpty()) put("shellCapabilities", JsonArray(builtCapabilities))
        }
    }
}

@OptIn(ExperimentalSerializationApi::class)
private class SchemaTypes(private val errorTypes: Set<SerialDescriptor>) {
    private val seen = mutableMapOf<String, SerialDescriptor>()
    private val definitions = linkedMapOf<String, JsonObject>()

    fun definitions(): List<JsonObject> = definitions.values.toList()

    fun feature(feature: WireSchema.Feature): JsonObject {
        require(feature.state.kind == StructureKind.CLASS) { "state of feature '${feature.name}' must be a class" }
        require(feature.action.kind == PolymorphicKind.SEALED) { "action of feature '${feature.name}' must be a sealed type" }
        // 상태·액션 타입은 types에 넣지 않지만 이름은 차지한다. 같은 이름의 다른 타입이 오면 named()가 실패한다.
        listOf(feature.state, feature.action).forEach { reserve(it) }
        return buildJsonObject {
            put("name", feature.name)
            put("stateType", typeName(feature.state))
            put("actionType", typeName(feature.action))
            put("slots", JsonArray(feature.slots.map(::JsonPrimitive)))
            put("stateFields", fields(feature.state))
            put("actions", cases(feature.action))
        }
    }

    fun shellCapability(capability: ShellCapability): JsonObject = buildJsonObject {
        put("name", capability.name)
        put(
            "methods",
            JsonArray(
                capability.methods.map { method ->
                    buildJsonObject {
                        put("name", method.name)
                        put("params", fields(method.args.descriptor))
                        put("returnType", if (method.returnsNothing) JsonNull else type(method.returns.descriptor))
                        put("errorType", named(method.errors.descriptor))
                    }
                },
            ),
        )
    }

    private fun type(descriptor: SerialDescriptor): JsonObject {
        if (descriptor.isNullable) return single("optional", type(descriptor.nonNullOriginal))
        primitiveName(descriptor)?.let { return single("primitive", JsonPrimitive(it)) }
        if (descriptor.isInline) return type(descriptor.getElementDescriptor(0))
        return when (descriptor.kind) {
            StructureKind.LIST ->
                single(if (isSetDescriptor(descriptor)) "set" else "array", type(descriptor.getElementDescriptor(0)))
            StructureKind.MAP -> single(
                "dictionary",
                buildJsonObject {
                    put("key", type(descriptor.getElementDescriptor(0)))
                    put("value", type(descriptor.getElementDescriptor(1)))
                },
            )
            StructureKind.CLASS, StructureKind.OBJECT, SerialKind.ENUM, PolymorphicKind.SEALED ->
                single("named", JsonPrimitive(named(descriptor)))
            else -> throw IllegalArgumentException("wire schema cannot describe ${descriptor.serialName} (${descriptor.kind})")
        }
    }

    /**
     * 이름 하나에 타입 하나. 제네릭을 다른 인자로 또 쓰거나 이름이 같은 다른 타입이면 디스크립터가 달라 실패한다.
     * 정의를 만들기 전에 이름을 먼저 등록해 재귀 타입은 이름으로 끝난다.
     */
    private fun named(descriptor: SerialDescriptor): String {
        val name = typeName(descriptor)
        val known = seen[name]
        if (known != null) {
            require(known == descriptor) {
                "type '$name' has two different shapes (generic used with two type arguments, or two types with the same name)"
            }
            return name
        }
        seen[name] = descriptor
        definitions[name] = JsonObject(emptyMap())
        definitions[name] = definition(name, descriptor)
        return name
    }

    private fun reserve(descriptor: SerialDescriptor) {
        val name = typeName(descriptor)
        val known = seen.getOrPut(name) { descriptor }
        require(known == descriptor) { "type '$name' is used by two different types" }
    }

    private fun definition(name: String, descriptor: SerialDescriptor): JsonObject = when (descriptor.kind) {
        SerialKind.ENUM -> enumDefinition(name, descriptor)
        PolymorphicKind.SEALED -> buildJsonObject {
            require(descriptor in errorTypes || hasCaseWithFields(descriptor)) {
                "sealed type '$name' has no case with fields: its wire is a kind object, which the schema cannot tell from a name enum. Use enum class"
            }
            put("name", name)
            put("kind", "enum")
            put("rawType", JsonNull)
            put("cases", cases(descriptor))
        }
        else -> buildJsonObject {
            put("name", name)
            put("kind", "struct")
            put("fields", fields(descriptor))
        }
    }

    private fun hasCaseWithFields(sealed: SerialDescriptor): Boolean =
        sealed.getElementDescriptor(1).elementDescriptors.any { it.elementsCount > 0 }

    private fun enumDefinition(name: String, descriptor: SerialDescriptor): JsonObject {
        val indices = 0 until descriptor.elementsCount
        enumWireValues(descriptor) // 겹치거나 섞인 raw 값은 여기서 실패한다
        val ints = indices.map { rawInt(descriptor, it) }
        val strings = indices.map { rawString(descriptor, it) }
        val rawType = when {
            ints.any { it != null } -> "int32"
            strings.any { it != null } -> "string"
            else -> null
        }
        val cases = indices.map { index ->
            buildJsonObject {
                put("name", descriptor.getElementName(index))
                when (rawType) {
                    "int32" -> put("rawValue", ints[index].toString())
                    "string" -> put("rawValue", strings[index] ?: descriptor.getElementName(index))
                }
                put("params", JsonArray(emptyList()))
            }
        }
        return buildJsonObject {
            put("name", name)
            put("kind", "enum")
            put("rawType", rawType?.let(::JsonPrimitive) ?: JsonNull)
            put("cases", JsonArray(cases))
        }
    }

    /**
     * sealed 하위 타입마다 `{name: kind, params}`. 하위 타입은 `data class`나 `object`여야 한다.
     * Kotlin은 선언 순서를 알 수 없어(kotlinx는 하위 타입을 이름순으로 준다) `kind` 이름순으로 쓴다.
     */
    private fun cases(sealed: SerialDescriptor): JsonArray {
        val kinds = sealedKinds(sealed)
        val byName = sealed.getElementDescriptor(1).elementDescriptors.associateBy { it.serialName }
        return JsonArray(
            kinds.keys.sorted().map { kind ->
                val case = byName.getValue(kinds.getValue(kind))
                require(case.kind == StructureKind.CLASS || case.kind == StructureKind.OBJECT) {
                    "case ${case.serialName} of ${sealed.serialName} must be a data class or object"
                }
                require((0 until case.elementsCount).none { case.getElementName(it) == "kind" }) {
                    "case '$kind' of ${sealed.serialName} must not have a property named 'kind'"
                }
                buildJsonObject {
                    put("name", kind)
                    put("params", fields(case))
                }
            },
        )
    }

    private fun fields(descriptor: SerialDescriptor): JsonArray = JsonArray(
        (0 until descriptor.elementsCount).map { index ->
            buildJsonObject {
                put("name", descriptor.getElementName(index))
                put("type", type(descriptor.getElementDescriptor(index)))
            }
        },
    )

    private fun single(key: String, value: JsonElement) = JsonObject(mapOf(key to value))
}

private fun typeName(descriptor: SerialDescriptor): String = descriptor.serialName.removeSuffix("?").substringAfterLast('.')

/** 중립 기본형 이름. 표시 serializer(`WireUrl` 등)와 부호 없는 수는 이름으로, 나머지는 kind로 정한다. */
private fun primitiveName(descriptor: SerialDescriptor): String? {
    NEUTRAL_BY_SERIAL_NAME[descriptor.serialName]?.let { return it }
    return when (descriptor.kind) {
        PrimitiveKind.BOOLEAN -> "bool"
        PrimitiveKind.BYTE -> "int8"
        PrimitiveKind.SHORT -> "int16"
        PrimitiveKind.INT -> "int32"
        PrimitiveKind.LONG -> "int64"
        PrimitiveKind.FLOAT -> "float32"
        PrimitiveKind.DOUBLE -> "float64"
        PrimitiveKind.STRING -> "string"
        PrimitiveKind.CHAR -> throw IllegalArgumentException("wire has no Char; use String (${descriptor.serialName})")
        else -> null
    }
}

private val NEUTRAL_BY_SERIAL_NAME: Map<String, String> = mapOf(
    "kotlin.UByte" to "uint8",
    "kotlin.UShort" to "uint16",
    "kotlin.UInt" to "uint32",
    "kotlin.ULong" to "uint64",
    WireEpochMillis.SERIAL_NAME to "timestamp-ms",
    WireDecimal.SERIAL_NAME to "decimal",
    WireUrl.descriptor.serialName to "url",
    WireUuid.descriptor.serialName to "uuid",
    WireBytes.descriptor.serialName to "bytes",
)
