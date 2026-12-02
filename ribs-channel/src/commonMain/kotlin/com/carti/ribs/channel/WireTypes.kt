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
 * 붙이지 않은 enum은 `@SerialName`(없으면 항목 이름) 문자열로 간다.
 */
@SerialInfo
@Target(AnnotationTarget.PROPERTY)
public annotation class WireRawInt(val value: Int)

/**
 * Swift `Decimal`. wire에서는 `-?[0-9]+(\.[0-9]+)?` 문자열이다. 형식만 지키고 산술은 하지 않는다.
 * 최종 Kotlin 타입은 이슈 #14에서 정한다(ADR-0019).
 */
@Serializable(with = WireDecimal.Serializer::class)
@JvmInline
public value class WireDecimal(public val text: String) {
    init {
        require(PATTERN.matches(text)) { "Not a wire decimal: '$text'" }
    }

    internal object Serializer : KSerializer<WireDecimal> {
        override val descriptor: SerialDescriptor =
            PrimitiveSerialDescriptor("com.carti.ribs.channel.WireDecimal", PrimitiveKind.STRING)

        override fun serialize(encoder: Encoder, value: WireDecimal): Unit = encoder.encodeString(value.text)

        override fun deserialize(decoder: Decoder): WireDecimal {
            val text = decoder.decodeString()
            if (!PATTERN.matches(text)) throw WireDecodingException("not a decimal string")
            return WireDecimal(text)
        }
    }

    private companion object {
        val PATTERN = Regex("""-?[0-9]+(\.[0-9]+)?""")
    }
}

/**
 * Swift `Date`. Kotlin 값은 `Long` epoch 밀리초이고, wire에는 문자열이 아니라 정수 숫자로 간다.
 * `@Serializable(with = WireEpochMillis::class) val createdAt: Long`처럼 붙인다. 최종 타입은 이슈 #14에서 정한다.
 */
public object WireEpochMillis : KSerializer<Long> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(SERIAL_NAME, PrimitiveKind.LONG)

    // wire 코덱은 이름으로 알아보고 숫자로 쓴다. 다른 형식에서는 평범한 Long이다.
    override fun serialize(encoder: Encoder, value: Long): Unit = encoder.encodeLong(value)

    override fun deserialize(decoder: Decoder): Long = decoder.decodeLong()

    internal const val SERIAL_NAME: String = "com.carti.ribs.channel.WireEpochMillis"
}
