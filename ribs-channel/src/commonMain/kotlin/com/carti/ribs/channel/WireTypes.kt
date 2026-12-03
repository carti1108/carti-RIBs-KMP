package com.carti.ribs.channel

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialInfo
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlin.jvm.JvmInline

/** wire 값이 계약 타입에 정보를 잃지 않고 들어가지 않는다. 메시지는 값이 아니라 경로와 이유만 담는다. */
public class WireDecodingException(message: String) : SerializationException(message)

/**
 * 정수 raw 값 enum의 항목에 붙인다. wire에는 항목 이름 대신 이 정수가 숫자로 간다(Swift `enum: Int`).
 * 붙이려면 모든 항목에 붙인다. 붙이지 않은 enum은 [WireRawString] 값, 없으면 항목 이름 문자열로 간다.
 */
@SerialInfo
@Target(AnnotationTarget.PROPERTY)
public annotation class WireRawInt(val value: Int)

/**
 * 문자열 raw 값 enum의 항목에 붙인다(Swift `enum: String`, `case push = "push_notification"`).
 * wire에는 이 문자열이 가고, 스키마에는 항목 이름이 case 이름, 이 값이 raw 값으로 나간다(ADR-0020).
 * 하나라도 붙이면 스키마의 `rawType`이 `string`이고, 붙이지 않은 항목의 raw 값은 항목 이름이다.
 */
@SerialInfo
@Target(AnnotationTarget.PROPERTY)
public annotation class WireRawString(val value: String)

/**
 * 중립 이름 `decimal`(Swift `Decimal`). wire에서는 `-?[0-9]+(\.[0-9]+)?` 문자열이다. 형식만 지키고 산술은 하지 않는다.
 * commonMain에 공통 10진수 타입이 없어서 문자열을 감싼다(ADR-0020). 산술이 필요하면 앱이 플랫폼 타입으로 바꾼다.
 */
@Serializable(with = WireDecimal.Serializer::class)
@JvmInline
public value class WireDecimal(public val text: String) {
    init {
        require(PATTERN.matches(text)) { "Not a wire decimal string" }
    }

    internal object Serializer : KSerializer<WireDecimal> {
        override val descriptor: SerialDescriptor =
            PrimitiveSerialDescriptor(SERIAL_NAME, PrimitiveKind.STRING)

        override fun serialize(encoder: Encoder, value: WireDecimal): Unit = encoder.encodeString(value.text)

        override fun deserialize(decoder: Decoder): WireDecimal {
            val text = decoder.decodeString()
            if (!PATTERN.matches(text)) throw WireDecodingException("not a decimal string")
            return WireDecimal(text)
        }
    }

    internal companion object {
        const val SERIAL_NAME: String = "com.carti.ribs.channel.WireDecimal"
        private val PATTERN = Regex("""-?[0-9]+(\.[0-9]+)?""")
    }
}

/**
 * 중립 이름 `timestamp-ms`(Swift `Date`). Kotlin 값은 `Long` epoch 밀리초이고, wire에는 문자열이 아니라 정수 숫자로 간다.
 * `@Serializable(with = WireEpochMillis::class) val createdAt: Long`처럼 붙인다(ADR-0020).
 */
public object WireEpochMillis : KSerializer<Long> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(SERIAL_NAME, PrimitiveKind.LONG)

    // wire 코덱은 이름으로 알아보고 숫자로 쓴다. 다른 형식에서는 평범한 Long이다.
    override fun serialize(encoder: Encoder, value: Long): Unit = encoder.encodeLong(value)

    override fun deserialize(decoder: Decoder): Long = decoder.decodeLong()

    internal const val SERIAL_NAME: String = "com.carti.ribs.channel.WireEpochMillis"
}

/**
 * 중립 이름 `url`(Swift `URL`). Kotlin 값과 wire 모두 문자열이다. 형식은 검사하지 않는다(ADR-0020).
 * `@Serializable(with = WireUrl::class) val link: String`처럼 붙인다. 붙이지 않으면 스키마에 `string`으로 나간다.
 */
public object WireUrl : KSerializer<String> by MarkedString("com.carti.ribs.channel.WireUrl")

/** 중립 이름 `uuid`(Swift `UUID`). Kotlin 값과 wire 모두 문자열이다. 형식은 검사하지 않는다(ADR-0020). */
public object WireUuid : KSerializer<String> by MarkedString("com.carti.ribs.channel.WireUuid")

/** 중립 이름 `bytes`(Swift `Data`). Kotlin 값은 wire 그대로의 Base64 문자열이다. 형식은 검사하지 않는다(ADR-0020). */
public object WireBytes : KSerializer<String> by MarkedString("com.carti.ribs.channel.WireBytes")

/** wire는 문자열 그대로이고, 스키마가 serialName으로 중립 타입을 알아본다. */
private class MarkedString(serialName: String) : KSerializer<String> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(serialName, PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: String): Unit = encoder.encodeString(value)

    override fun deserialize(decoder: Decoder): String = decoder.decodeString()
}
