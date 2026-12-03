package com.carti.ribs.channel

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.modules.EmptySerializersModule
import kotlinx.serialization.modules.SerializersModule

/**
 * wire v1 값 코덱(carti-RIBs-Swift `docs/wire-format.md`, ADR-0019). 계약은 평범한 `@Serializable` 타입이고,
 * 이 코덱이 descriptor 종류에 따라 wire 규칙을 적용한다.
 *
 * - `Int`·`Short`·`Byte`·`UInt`·`UShort`·`UByte`: 정수 숫자. `Long`·`ULong`: 10진 문자열.
 * - `enum`: [WireRawString] 값(없으면 항목 이름) 문자열, 또는 [WireRawInt] 숫자. `sealed`: `{"kind": <하위 타입 이름, 첫 글자 소문자>, 필드…}`.
 * - 문자열·문자열 enum 키 `Map`: 객체. 그 밖의 키: `[{"key", "value"}]`. `Set`·키는 순서를 가지면 정렬한다.
 * - 정보를 잃는 값은 [WireDecodingException]. NaN·무한대 인코딩은 계약 위반(`IllegalArgumentException`).
 */
public object Wire {
    internal val module: SerializersModule = EmptySerializersModule()

    public fun <T> encodeToJsonElement(serializer: SerializationStrategy<T>, value: T): JsonElement {
        var result: JsonElement? = null
        WireValueEncoder(module) { result = it }.encodeSerializableValue(serializer, value)
        return checkNotNull(result) { "Encoder produced no value for ${serializer.descriptor.serialName}" }
    }

    public fun <T> encodeToString(serializer: SerializationStrategy<T>, value: T): String =
        encodeToJsonElement(serializer, value).toString()

    /** @throws WireDecodingException 값이 wire 규칙에 맞지 않을 때. */
    public fun <T> decodeFromJsonElement(deserializer: DeserializationStrategy<T>, element: JsonElement): T =
        wrapDecoding { WireValueDecoder(module, element, ROOT_PATH).decodeSerializableValue(deserializer) }

    /** @throws WireDecodingException JSON이 아니거나 값이 wire 규칙에 맞지 않을 때. */
    public fun <T> decodeFromString(deserializer: DeserializationStrategy<T>, string: String): T {
        val element = wrapDecoding { Json.parseToJsonElement(string) }
        return decodeFromJsonElement(deserializer, element)
    }

    internal const val ROOT_PATH: String = "$"
}

private inline fun <T> wrapDecoding(block: () -> T): T = try {
    block()
} catch (e: WireDecodingException) {
    throw e
} catch (_: IllegalArgumentException) {
    // kotlinx 메시지(파서 오류 등)는 받은 텍스트를 담을 수 있어 쓰지 않는다. SerializationException도 여기로 온다.
    throw WireDecodingException("$: not a valid wire value")
}
