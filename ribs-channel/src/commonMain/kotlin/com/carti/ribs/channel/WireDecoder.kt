package com.carti.ribs.channel

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.CompositeDecoder.Companion.DECODE_DONE
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.modules.SerializersModule

/** wire JSON 값 하나를 읽는다. 맞지 않으면 [path]를 담은 [WireDecodingException]을 던진다. */
internal class WireValueDecoder(
    override val serializersModule: SerializersModule,
    private val element: JsonElement,
    private val path: String,
) : Decoder {
    override fun decodeNotNullMark(): Boolean = element !is JsonNull
    override fun decodeNull(): Nothing? = null

    override fun decodeBoolean(): Boolean {
        val primitive = literal("Bool")
        return when (primitive.content) {
            "true" -> true
            "false" -> false
            else -> fail("expected Bool")
        }
    }

    override fun decodeByte(): Byte = integer("Int8", Byte.MIN_VALUE.toLong(), Byte.MAX_VALUE.toLong()).toByte()
    override fun decodeShort(): Short = integer("Int16", Short.MIN_VALUE.toLong(), Short.MAX_VALUE.toLong()).toShort()
    override fun decodeInt(): Int = integer("Int32", Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()

    override fun decodeLong(): Long {
        val text = string("Int64 decimal string")
        if (!INTEGER.matches(text)) fail("expected Int64 decimal string")
        return text.toLongOrNull() ?: fail("Int64 out of range")
    }

    override fun decodeFloat(): Float = number("Float").toFloat()
    override fun decodeDouble(): Double = number("Double")

    override fun decodeChar(): Char = string("Char").singleOrNull() ?: fail("expected one character")
    override fun decodeString(): String = string("String")

    override fun decodeEnum(enumDescriptor: SerialDescriptor): Int {
        val primitive = element as? JsonPrimitive ?: fail("expected enum value")
        val index = (0 until enumDescriptor.elementsCount).firstOrNull { enumWireValue(enumDescriptor, it) == primitive }
        return index ?: fail("unknown ${enumDescriptor.serialName} value")
    }

    override fun decodeInline(descriptor: SerialDescriptor): Decoder =
        if (descriptor.serialName in UNSIGNED_NAMES) UnsignedDecoder(this) else this

    override fun <T> decodeSerializableValue(deserializer: DeserializationStrategy<T>): T {
        if (deserializer.descriptor.serialName == WireEpochMillis.SERIAL_NAME) {
            @Suppress("UNCHECKED_CAST")
            return integer("Date epoch milliseconds", Long.MIN_VALUE, Long.MAX_VALUE) as T
        }
        return try {
            deserializer.deserialize(this)
        } catch (e: WireDecodingException) {
            throw e
        } catch (e: IllegalArgumentException) {
            // 하위 serializer(sealed의 모르는 kind, 값 클래스 검사 등)가 던진 오류에 경로를 붙인다.
            fail(e.message ?: "invalid value")
        }
    }

    override fun beginStructure(descriptor: SerialDescriptor): CompositeDecoder = when (descriptor.kind) {
        StructureKind.CLASS, StructureKind.OBJECT ->
            ObjectDecoder(serializersModule, element as? JsonObject ?: fail("expected object"), path)
        StructureKind.LIST ->
            ListDecoder(serializersModule, element as? JsonArray ?: fail("expected array"), path)
        StructureKind.MAP -> MapDecoder(serializersModule, descriptor, element, path)
        is PolymorphicKind -> SealedDecoder(serializersModule, element as? JsonObject ?: fail("expected object with kind"), path)
        else -> fail("wire cannot decode ${descriptor.kind}")
    }

    /** 소수점·지수 없는 정수 숫자. 문자열로 온 값, 소수, 범위 밖은 실패한다. */
    internal fun integer(type: String, min: Long, max: Long): Long {
        val primitive = literal(type)
        if (!INTEGER.matches(primitive.content)) fail("expected $type integer")
        val value = primitive.content.toLongOrNull() ?: fail("$type out of range")
        if (value !in min..max) fail("$type out of range")
        return value
    }

    internal fun string(type: String): String {
        val primitive = element as? JsonPrimitive
        if (primitive == null || !primitive.isString) fail("expected $type")
        return primitive.content
    }

    private fun number(type: String): Double {
        val primitive = literal(type)
        return primitive.content.toDoubleOrNull()?.takeIf { it.isFinite() } ?: fail("expected $type number")
    }

    private fun literal(type: String): JsonPrimitive {
        val primitive = element as? JsonPrimitive
        if (primitive == null || primitive.isString || primitive is JsonNull) fail("expected $type")
        return primitive
    }

    internal fun fail(reason: String): Nothing = throw WireDecodingException("$path: $reason")

    private companion object {
        val INTEGER = Regex("-?[0-9]+")
    }
}

/** `UByte`·`UShort`·`UInt`은 0 이상 정수 숫자, `ULong`은 10진 문자열. 음수·범위 밖은 실패한다. */
private class UnsignedDecoder(private val value: WireValueDecoder) : Decoder by value {
    override fun decodeByte(): Byte = value.integer("UInt8", 0, UByte.MAX_VALUE.toLong()).toUByte().toByte()
    override fun decodeShort(): Short = value.integer("UInt16", 0, UShort.MAX_VALUE.toLong()).toUShort().toShort()
    override fun decodeInt(): Int = value.integer("UInt32", 0, UInt.MAX_VALUE.toLong()).toUInt().toInt()

    override fun decodeLong(): Long {
        val text = value.string("UInt64 decimal string")
        return text.toULongOrNull()?.takeIf { DIGITS.matches(text) }?.toLong() ?: value.fail("expected UInt64 decimal string")
    }

    private companion object {
        val DIGITS = Regex("[0-9]+")
    }
}

/** 원소를 인덱스로 찾아 새 [WireValueDecoder]로 읽는 구조. */
private abstract class ElementDecoder(
    final override val serializersModule: SerializersModule,
) : CompositeDecoder {
    abstract fun child(descriptor: SerialDescriptor, index: Int): WireValueDecoder

    override fun decodeBooleanElement(descriptor: SerialDescriptor, index: Int) = child(descriptor, index).decodeBoolean()
    override fun decodeByteElement(descriptor: SerialDescriptor, index: Int) = child(descriptor, index).decodeByte()
    override fun decodeShortElement(descriptor: SerialDescriptor, index: Int) = child(descriptor, index).decodeShort()
    override fun decodeIntElement(descriptor: SerialDescriptor, index: Int) = child(descriptor, index).decodeInt()
    override fun decodeLongElement(descriptor: SerialDescriptor, index: Int) = child(descriptor, index).decodeLong()
    override fun decodeFloatElement(descriptor: SerialDescriptor, index: Int) = child(descriptor, index).decodeFloat()
    override fun decodeDoubleElement(descriptor: SerialDescriptor, index: Int) = child(descriptor, index).decodeDouble()
    override fun decodeCharElement(descriptor: SerialDescriptor, index: Int) = child(descriptor, index).decodeChar()
    override fun decodeStringElement(descriptor: SerialDescriptor, index: Int) = child(descriptor, index).decodeString()

    override fun decodeInlineElement(descriptor: SerialDescriptor, index: Int): Decoder =
        child(descriptor, index).decodeInline(descriptor.getElementDescriptor(index))

    override fun <T> decodeSerializableElement(
        descriptor: SerialDescriptor,
        index: Int,
        deserializer: DeserializationStrategy<T>,
        previousValue: T?,
    ): T = child(descriptor, index).decodeSerializableValue(deserializer)

    override fun <T : Any> decodeNullableSerializableElement(
        descriptor: SerialDescriptor,
        index: Int,
        deserializer: DeserializationStrategy<T?>,
        previousValue: T?,
    ): T? {
        val child = child(descriptor, index)
        return if (child.decodeNotNullMark()) child.decodeSerializableValue(deserializer) else null
    }

    override fun endStructure(descriptor: SerialDescriptor) = Unit
}

/** 필드 이름으로 읽는다. 모르는 필드는 무시하고, 빠진 필드는 nullable이면 null, 아니면 실패한다. */
private class ObjectDecoder(
    module: SerializersModule,
    private val json: JsonObject,
    private val path: String,
) : ElementDecoder(module) {
    private var next = 0

    override fun decodeElementIndex(descriptor: SerialDescriptor): Int {
        while (next < descriptor.elementsCount) {
            val index = next++
            val name = descriptor.getElementName(index)
            if (name in json) return index
            if (descriptor.isElementOptional(index)) continue
            if (descriptor.getElementDescriptor(index).isNullable) return index
            throw WireDecodingException("$path: missing field '$name'")
        }
        return DECODE_DONE
    }

    override fun child(descriptor: SerialDescriptor, index: Int): WireValueDecoder {
        val name = descriptor.getElementName(index)
        return WireValueDecoder(serializersModule, json[name] ?: JsonNull, "$path.$name")
    }
}

private class ListDecoder(
    module: SerializersModule,
    private val json: JsonArray,
    private val path: String,
) : ElementDecoder(module) {
    private var next = 0

    override fun decodeElementIndex(descriptor: SerialDescriptor): Int = if (next < json.size) next++ else DECODE_DONE

    override fun child(descriptor: SerialDescriptor, index: Int) =
        WireValueDecoder(serializersModule, json[index], "$path[$index]")
}

/**
 * 문자열 키 Map은 객체, 그 밖의 키는 `[{"key", "value"}]`. 형태가 키 타입과 맞지 않거나 같은 키가 두 번이면 실패한다.
 * kotlinx Map serializer는 짝수 인덱스에서 키, 홀수에서 값을 읽는다.
 */
private class MapDecoder(
    module: SerializersModule,
    descriptor: SerialDescriptor,
    json: JsonElement,
    private val path: String,
) : ElementDecoder(module) {
    private val entries: List<Pair<JsonElement, JsonElement>>
    private var next = 0

    init {
        entries = if (isObjectKey(descriptor.getElementDescriptor(0))) {
            val obj = json as? JsonObject ?: throw WireDecodingException("$path: expected object")
            obj.map { (key, value) -> JsonPrimitive(key) to value }
        } else {
            val array = json as? JsonArray ?: throw WireDecodingException("$path: expected [{key, value}] array")
            array.mapIndexed { index, item ->
                val pair = item as? JsonObject ?: throw WireDecodingException("$path[$index]: expected {key, value}")
                val key = pair["key"] ?: throw WireDecodingException("$path[$index]: missing field 'key'")
                val value = pair["value"] ?: throw WireDecodingException("$path[$index]: missing field 'value'")
                key to value
            }.also { pairs ->
                val duplicate = pairs.groupBy { it.first }.entries.firstOrNull { it.value.size > 1 }
                if (duplicate != null) throw WireDecodingException("$path: duplicate key ${duplicate.key}")
            }
        }
    }

    override fun decodeElementIndex(descriptor: SerialDescriptor): Int =
        if (next < entries.size * 2) next++ else DECODE_DONE

    override fun child(descriptor: SerialDescriptor, index: Int): WireValueDecoder {
        val (key, value) = entries[index / 2]
        return if (index % 2 == 0) {
            WireValueDecoder(serializersModule, key, "$path{key ${index / 2}}")
        } else {
            WireValueDecoder(serializersModule, value, "$path[$key]")
        }
    }
}

/** `{"kind": …, 필드…}`를 다형성 serializer가 기대하는 0번(타입 이름)·1번(값)으로 나눈다. */
private class SealedDecoder(
    module: SerializersModule,
    private val json: JsonObject,
    private val path: String,
) : ElementDecoder(module) {
    private var next = 0

    override fun decodeElementIndex(descriptor: SerialDescriptor): Int = if (next < 2) next++ else DECODE_DONE

    override fun child(descriptor: SerialDescriptor, index: Int): WireValueDecoder = when (index) {
        0 -> WireValueDecoder(serializersModule, json["kind"] ?: throw WireDecodingException("$path: missing field 'kind'"), "$path.kind")
        else -> WireValueDecoder(serializersModule, json, path)
    }
}
