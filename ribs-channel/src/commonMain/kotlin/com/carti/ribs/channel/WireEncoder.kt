package com.carti.ribs.channel

import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.encoding.CompositeEncoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.modules.SerializersModule

/** 값 하나를 wire JSON으로 만든다. 다 만들면 [consume]에 넘긴다. */
internal class WireValueEncoder(
    override val serializersModule: SerializersModule,
    private val consume: (JsonElement) -> Unit,
) : Encoder {
    override fun encodeNull() = consume(JsonNull)
    override fun encodeBoolean(value: Boolean) = consume(JsonPrimitive(value))
    override fun encodeByte(value: Byte) = consume(JsonPrimitive(value))
    override fun encodeShort(value: Short) = consume(JsonPrimitive(value))
    override fun encodeInt(value: Int) = consume(JsonPrimitive(value))
    override fun encodeLong(value: Long) = consume(JsonPrimitive(value.toString()))
    override fun encodeChar(value: Char) = consume(JsonPrimitive(value.toString()))
    override fun encodeString(value: String) = consume(JsonPrimitive(value))

    override fun encodeFloat(value: Float) {
        require(value.isFinite()) { "wire cannot carry non-finite Float: $value" }
        consume(JsonPrimitive(value))
    }

    override fun encodeDouble(value: Double) {
        require(value.isFinite()) { "wire cannot carry non-finite Double: $value" }
        consume(JsonPrimitive(value))
    }

    override fun encodeEnum(enumDescriptor: SerialDescriptor, index: Int) = consume(enumWireValues(enumDescriptor)[index])

    override fun encodeInline(descriptor: SerialDescriptor): Encoder =
        if (descriptor.serialName in UNSIGNED_NAMES) UnsignedEncoder(serializersModule, consume) else this

    override fun <T> encodeSerializableValue(serializer: SerializationStrategy<T>, value: T) {
        if (serializer.descriptor.serialName == WireEpochMillis.SERIAL_NAME) {
            consume(JsonPrimitive(value as Long))
        } else {
            serializer.serialize(this, value)
        }
    }

    override fun beginStructure(descriptor: SerialDescriptor): CompositeEncoder = when (descriptor.kind) {
        StructureKind.CLASS, StructureKind.OBJECT -> ObjectComposite(serializersModule, consume)
        StructureKind.LIST -> ListComposite(serializersModule, descriptor, consume)
        StructureKind.MAP -> MapComposite(serializersModule, descriptor, consume)
        is PolymorphicKind -> SealedComposite(serializersModule, consume)
        else -> throw IllegalArgumentException("wire cannot encode ${descriptor.kind} (${descriptor.serialName})")
    }
}

/** `UInt`·`UShort`·`UByte`는 부호 없는 수로, `ULong`은 10진 문자열로 쓴다. */
private class UnsignedEncoder(
    override val serializersModule: SerializersModule,
    private val consume: (JsonElement) -> Unit,
) : Encoder {
    override fun encodeByte(value: Byte) = consume(JsonPrimitive(value.toUByte().toLong()))
    override fun encodeShort(value: Short) = consume(JsonPrimitive(value.toUShort().toLong()))
    override fun encodeInt(value: Int) = consume(JsonPrimitive(value.toUInt().toLong()))
    override fun encodeLong(value: Long) = consume(JsonPrimitive(value.toULong().toString()))

    override fun encodeNull() = unsupported()
    override fun encodeBoolean(value: Boolean) = unsupported()
    override fun encodeChar(value: Char) = unsupported()
    override fun encodeString(value: String) = unsupported()
    override fun encodeFloat(value: Float) = unsupported()
    override fun encodeDouble(value: Double) = unsupported()
    override fun encodeEnum(enumDescriptor: SerialDescriptor, index: Int) = unsupported()
    override fun encodeInline(descriptor: SerialDescriptor): Encoder = unsupported()
    override fun beginStructure(descriptor: SerialDescriptor): CompositeEncoder = unsupported()

    private fun unsupported(): Nothing = throw IllegalStateException("unsigned value must be an integer")
}

/** 원소를 하나씩 받아 모으는 구조. 원소마다 새 [WireValueEncoder]를 만들어 [put]으로 받는다. */
private abstract class CollectingComposite(
    final override val serializersModule: SerializersModule,
) : CompositeEncoder {
    abstract fun put(descriptor: SerialDescriptor, index: Int, element: JsonElement)
    abstract fun finish()

    private fun child(descriptor: SerialDescriptor, index: Int) =
        WireValueEncoder(serializersModule) { put(descriptor, index, it) }

    override fun encodeBooleanElement(descriptor: SerialDescriptor, index: Int, value: Boolean) =
        child(descriptor, index).encodeBoolean(value)
    override fun encodeByteElement(descriptor: SerialDescriptor, index: Int, value: Byte) =
        child(descriptor, index).encodeByte(value)
    override fun encodeShortElement(descriptor: SerialDescriptor, index: Int, value: Short) =
        child(descriptor, index).encodeShort(value)
    override fun encodeIntElement(descriptor: SerialDescriptor, index: Int, value: Int) =
        child(descriptor, index).encodeInt(value)
    override fun encodeLongElement(descriptor: SerialDescriptor, index: Int, value: Long) =
        child(descriptor, index).encodeLong(value)
    override fun encodeFloatElement(descriptor: SerialDescriptor, index: Int, value: Float) =
        child(descriptor, index).encodeFloat(value)
    override fun encodeDoubleElement(descriptor: SerialDescriptor, index: Int, value: Double) =
        child(descriptor, index).encodeDouble(value)
    override fun encodeCharElement(descriptor: SerialDescriptor, index: Int, value: Char) =
        child(descriptor, index).encodeChar(value)
    override fun encodeStringElement(descriptor: SerialDescriptor, index: Int, value: String) =
        child(descriptor, index).encodeString(value)

    override fun encodeInlineElement(descriptor: SerialDescriptor, index: Int): Encoder =
        child(descriptor, index).encodeInline(descriptor.getElementDescriptor(index))

    override fun <T> encodeSerializableElement(
        descriptor: SerialDescriptor,
        index: Int,
        serializer: SerializationStrategy<T>,
        value: T,
    ) = child(descriptor, index).encodeSerializableValue(serializer, value)

    override fun <T : Any> encodeNullableSerializableElement(
        descriptor: SerialDescriptor,
        index: Int,
        serializer: SerializationStrategy<T>,
        value: T?,
    ) {
        if (value == null) put(descriptor, index, JsonNull) else encodeSerializableElement(descriptor, index, serializer, value)
    }

    // 기본값도 늘 보낸다. 받는 쪽이 같은 기본값을 안다고 가정하지 않는다.
    override fun shouldEncodeElementDefault(descriptor: SerialDescriptor, index: Int): Boolean = true

    override fun endStructure(descriptor: SerialDescriptor) = finish()
}

private class ObjectComposite(
    module: SerializersModule,
    private val consume: (JsonElement) -> Unit,
) : CollectingComposite(module) {
    private val fields = linkedMapOf<String, JsonElement>()

    override fun put(descriptor: SerialDescriptor, index: Int, element: JsonElement) {
        fields[descriptor.getElementName(index)] = element
    }

    override fun finish() = consume(JsonObject(fields))
}

private class ListComposite(
    module: SerializersModule,
    private val descriptor: SerialDescriptor,
    private val consume: (JsonElement) -> Unit,
) : CollectingComposite(module) {
    private val items = mutableListOf<JsonElement>()

    override fun put(descriptor: SerialDescriptor, index: Int, element: JsonElement) {
        items += element
    }

    override fun finish() {
        val isSet = isSetDescriptor(descriptor)
        val elementKind = descriptor.getElementDescriptor(0)
        consume(JsonArray(if (isSet && isOrdered(elementKind)) items.sortedWith(WireOrder(elementKind)) else items))
    }
}

private class MapComposite(
    module: SerializersModule,
    private val descriptor: SerialDescriptor,
    private val consume: (JsonElement) -> Unit,
) : CollectingComposite(module) {
    private val keys = mutableListOf<JsonElement>()
    private val values = mutableListOf<JsonElement>()

    override fun put(descriptor: SerialDescriptor, index: Int, element: JsonElement) {
        if (index % 2 == 0) keys += element else values += element
    }

    override fun finish() {
        val keyDescriptor = descriptor.getElementDescriptor(0)
        val entries = keys.zip(values)
        if (isObjectKey(keyDescriptor)) {
            require(entries.none { it.first is JsonNull }) { "wire object keys cannot be null" }
            consume(JsonObject(entries.associate { (key, value) -> (key as JsonPrimitive).content to value }))
            return
        }
        val order = WireOrder(keyDescriptor)
        val ordered = if (isOrdered(keyDescriptor)) entries.sortedWith { a, b -> order.compare(a.first, b.first) } else entries
        consume(JsonArray(ordered.map { (key, value) -> JsonObject(mapOf("key" to key, "value" to value)) }))
    }
}

/** `{"kind": "<타입 이름, 첫 글자 소문자>", 필드…}`. 다형성 serializer는 0번에 serialName, 1번에 값을 넣는다. */
private class SealedComposite(
    module: SerializersModule,
    private val consume: (JsonElement) -> Unit,
) : CollectingComposite(module) {
    private var kind: String? = null
    private var body: JsonObject? = null

    override fun put(descriptor: SerialDescriptor, index: Int, element: JsonElement) {
        when (index) {
            0 -> {
                val serialName = (element as JsonPrimitive).content
                kind = sealedKinds(descriptor).entries.first { it.value == serialName }.key
            }
            else -> body = element as? JsonObject
                ?: throw IllegalArgumentException("sealed case must encode as an object, was $element")
        }
    }

    override fun finish() {
        val kind = checkNotNull(kind) { "sealed value has no kind" }
        val body = checkNotNull(body) { "sealed value '$kind' has no body" }
        require("kind" !in body) { "sealed case '$kind' must not have a property named 'kind'" }
        consume(JsonObject(mapOf("kind" to JsonPrimitive(kind)) + body))
    }
}

/**
 * enum 항목마다의 wire 값. `@WireRawInt`는 모든 항목에 붙이거나 하나도 붙이지 않고 `@WireRawString`과 섞지 않는다.
 * 두 항목의 wire 값이 같으면 디코딩이 다른 항목을 돌려주므로 계약 위반이다.
 */
internal fun enumWireValues(descriptor: SerialDescriptor): List<JsonPrimitive> {
    val indices = 0 until descriptor.elementsCount
    val ints = indices.map { rawInt(descriptor, it) }
    require(ints.all { it == null } || (ints.all { it != null } && indices.none { rawString(descriptor, it) != null })) {
        "enum ${descriptor.serialName}: put @WireRawInt on every entry and do not mix it with @WireRawString"
    }
    val values = indices.map { index ->
        ints[index]?.let(::JsonPrimitive) ?: JsonPrimitive(rawString(descriptor, index) ?: descriptor.getElementName(index))
    }
    require(values.toSet().size == values.size) { "enum ${descriptor.serialName} has two entries with the same wire value" }
    return values
}

internal fun rawString(descriptor: SerialDescriptor, index: Int): String? =
    descriptor.getElementAnnotations(index).filterIsInstance<WireRawString>().firstOrNull()?.value

/** sealed 하위 타입의 `kind`: serialName의 마지막 마디, 첫 글자 소문자(Swift case 이름과 같은 모양, ADR-0020). */
internal fun kindOf(serialName: String): String = serialName.substringAfterLast('.').replaceFirstChar { it.lowercaseChar() }

/** sealed 디스크립터의 `kind` → 하위 타입 serialName. 두 하위 타입이 같은 `kind`가 되면 계약 위반이다. */
internal fun sealedKinds(sealed: SerialDescriptor): Map<String, String> {
    val byKind = sealed.getElementDescriptor(1).elementDescriptors.map { it.serialName }.groupBy(::kindOf)
    require("" !in byKind) { "sealed ${sealed.serialName} has a case with an empty kind" }
    val clash = byKind.entries.firstOrNull { it.value.size > 1 }
    require(clash == null) { "sealed ${sealed.serialName} has two cases with kind '${clash?.key}'" }
    return byKind.mapValues { it.value.single() }
}

internal fun rawInt(descriptor: SerialDescriptor, index: Int): Int? =
    descriptor.getElementAnnotations(index).filterIsInstance<WireRawInt>().firstOrNull()?.value

/** 문자열이거나 raw 값이 문자열인 enum이면 객체 키로 쓴다. */
internal fun isObjectKey(descriptor: SerialDescriptor): Boolean = when (descriptor.kind) {
    PrimitiveKind.STRING -> descriptor.serialName != WireEpochMillis.SERIAL_NAME
    SerialKind.ENUM -> (0 until descriptor.elementsCount).none { rawInt(descriptor, it) != null }
    else -> false
}

/** Swift에서 `Comparable`인 원소(수, 문자열, 정수 raw 값 enum)는 인코딩할 때 정렬한다. */
private fun isOrdered(descriptor: SerialDescriptor): Boolean =
    descriptor.kind is PrimitiveKind || descriptor.serialName in UNSIGNED_NAMES ||
        (descriptor.kind == SerialKind.ENUM && (0 until descriptor.elementsCount).all { rawInt(descriptor, it) != null })

/** 숫자(문자열로 쓴 `Long`·`ULong` 포함)는 값으로, 문자열은 사전순으로 비교한다. */
private class WireOrder(descriptor: SerialDescriptor) : Comparator<JsonElement> {
    // Long·ULong은 문자열로 가지만 수로 정렬한다. 그 밖의 문자열은 숫자처럼 보여도 문자열이다.
    private val numericStrings = descriptor.kind == PrimitiveKind.LONG || descriptor.serialName == "kotlin.ULong"

    override fun compare(a: JsonElement, b: JsonElement): Int {
        val x = a as? JsonPrimitive ?: return 0
        val y = b as? JsonPrimitive ?: return 0
        val integers = (!x.isString && !y.isString) || numericStrings
        val left = integerOf(x.content)
        val right = integerOf(y.content)
        if (integers && left != null && right != null) return compareIntegers(left, right)
        val leftNumber = if (x.isString) null else x.content.toDoubleOrNull()
        val rightNumber = if (y.isString) null else y.content.toDoubleOrNull()
        if (leftNumber != null && rightNumber != null) return leftNumber.compareTo(rightNumber)
        return x.content.compareTo(y.content)
    }

    private fun integerOf(text: String): String? = text.takeIf { INTEGER.matches(it) }

    // 64비트를 넘는 ULong도 있으므로 부호, 자릿수, 사전순으로 비교한다.
    private fun compareIntegers(a: String, b: String): Int {
        val negA = a.startsWith("-")
        val negB = b.startsWith("-")
        if (negA != negB) return if (negA) -1 else 1
        val magA = a.removePrefix("-").trimStart('0')
        val magB = b.removePrefix("-").trimStart('0')
        val byMagnitude = if (magA.length != magB.length) magA.length.compareTo(magB.length) else magA.compareTo(magB)
        return if (negA) -byMagnitude else byMagnitude
    }

    private companion object {
        val INTEGER = Regex("-?[0-9]+")
    }
}

internal fun isSetDescriptor(descriptor: SerialDescriptor): Boolean =
    descriptor.serialName.endsWith("HashSet") || descriptor.serialName.endsWith(".Set")

internal val UNSIGNED_NAMES: Set<String> = setOf("kotlin.UByte", "kotlin.UShort", "kotlin.UInt", "kotlin.ULong")
