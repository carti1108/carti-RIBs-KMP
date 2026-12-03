package com.carti.ribs.channel

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** 리뷰에서 나온 경계 사례(이슈 #9 verify). */
class WireEdgeCaseTest {
    @Test
    fun floatOverflowIsADecodingError() {
        assertFailsWith<WireDecodingException> { Wire.decodeFromString(FloatHolder.serializer(), """{"value":1e39}""") }
    }

    @Test
    fun duplicateKeysAreDetectedAfterDecodingTheKey() {
        val serializer = MapSerializer(Long.serializer(), String.serializer())

        assertFailsWith<WireDecodingException> {
            Wire.decodeFromString(serializer, """[{"key":"1","value":"a"},{"key":"01","value":"b"}]""")
        }
    }

    @Test
    fun errorMessagesDoNotEchoReceivedValues() {
        val secret = "secret-value-xyz"
        val messages = listOf(
            assertFailsWith<WireDecodingException> { Wire.decodeFromString(SampleViewAction.serializer(), """{"kind":"$secret"}""") },
            assertFailsWith<WireDecodingException> { Wire.decodeFromString(SampleViewAction.serializer(), """{"kind":"refresh" $secret""") },
            assertFailsWith<WireDecodingException> { ChannelMessage.decode("""{"v":1, $secret""") },
            assertFailsWith<WireDecodingException> { Wire.decodeFromString(Badge.serializer(), """{"kind":"label","text":"a","until":"$secret"}""") },
            assertFailsWith<WireDecodingException> {
                Wire.decodeFromString(MapSerializer(String.serializer(), Int.serializer()), """{"$secret":"x"}""")
            },
        ).map { it.message.orEmpty() }

        messages.forEach { assertFalse(secret in it, it) }
    }

    @Test
    fun integersAndNumbersFollowJsonGrammar() {
        assertFailsWith<WireDecodingException> { Wire.decodeFromString(IntHolder.serializer(), """{"value":007}""") }
        assertFailsWith<WireDecodingException> { Wire.decodeFromString(IntHolder.serializer(), """{"value":1e2}""") }
        assertEquals(-3, Wire.decodeFromString(IntHolder.serializer(), """{"value":-3}""").value)
    }

    @Test
    fun nullMapKeyCannotBeEncodedAsObjectKey() {
        val serializer = MapSerializer(String.serializer().nullable, Int.serializer())

        assertFailsWith<IllegalArgumentException> { Wire.encodeToJsonElement(serializer, mapOf(null to 1)) }
    }

    @Test
    fun missingNullableFieldIsNullEvenWithDefault() {
        assertNull(Wire.decodeFromString(DefaultHolder.serializer(), "{}").value)
    }

    @Test
    fun setsAndLongKeysAreSortedWhenEncoding() {
        val set = Wire.encodeToJsonElement(SetSerializer(Int.serializer()), hashSetOf(30, 4, 100, -2))
        val map = Wire.encodeToJsonElement(MapSerializer(Long.serializer(), Int.serializer()), linkedMapOf(10L to 1, 9L to 2, -1L to 3))

        assertEquals(Json.parseToJsonElement("[-2,4,30,100]"), set)
        assertJsonValueEquals(Json.parseToJsonElement("""[{"key":"-1","value":3},{"key":"9","value":2},{"key":"10","value":1}]"""), map)
    }

    @Test
    fun nonBinaryExactFloatRoundTripsToTheSameText() {
        val holder = Wire.decodeFromString(FloatHolder.serializer(), """{"value":0.1}""")

        assertJsonValueEquals(Json.parseToJsonElement("""{"value":0.1}"""), Wire.encodeToJsonElement(FloatHolder.serializer(), holder))
    }

    @Test
    fun kindIsTypeNameWithLowercaseFirstLetter() {
        val json = Wire.encodeToJsonElement(SampleViewAction.serializer(), SampleViewAction.LoadPage(Page(emptyList(), null)))

        assertJsonValueEquals(Json.parseToJsonElement("""{"kind":"loadPage","value":{"items":[],"nextCursor":null}}"""), json)
        assertEquals(SampleViewAction.Refresh, Wire.decodeFromString(SampleViewAction.serializer(), """{"kind":"refresh"}"""))
    }

    @Test
    fun fullSerialNameIsNotAKind() {
        assertFailsWith<WireDecodingException> {
            Wire.decodeFromString(SampleViewAction.serializer(), """{"kind":"com.carti.ribs.channel.SampleViewAction.Refresh"}""")
        }
    }

    @Test
    fun twoCasesWithTheSameKindAreAContractViolation() {
        assertFailsWith<IllegalArgumentException> { Wire.encodeToJsonElement(Clash.serializer(), Clash.Same) }
    }

    @Test
    fun duplicateOrMixedEnumRawValuesAreAContractViolation() {
        assertFailsWith<IllegalArgumentException> { Wire.encodeToJsonElement(DuplicateRaw.serializer(), DuplicateRaw.mail) }
        assertFailsWith<IllegalArgumentException> { Wire.encodeToJsonElement(RawEqualsOtherName.serializer(), RawEqualsOtherName.mail) }
        assertFailsWith<IllegalArgumentException> { Wire.encodeToJsonElement(PartialRawInt.serializer(), PartialRawInt.b) }
        assertFailsWith<WireDecodingException> { Wire.decodeFromString(DuplicateRaw.serializer(), "\"email\"") }
    }

    @Test
    fun emptyKindIsAContractViolation() {
        assertFailsWith<IllegalArgumentException> { Wire.encodeToJsonElement(EmptyKind.serializer(), EmptyKind.Dotted) }
    }

    @Test
    fun rawStringEnumUsesRawValueOnWire() {
        assertEquals(JsonPrimitive("push_notification"), Wire.encodeToJsonElement(Channel.serializer(), Channel.push))
        assertEquals(Channel.push, Wire.decodeFromString(Channel.serializer(), "\"push_notification\""))
        assertFailsWith<WireDecodingException> { Wire.decodeFromString(Channel.serializer(), "\"push\"") }
    }

    @Serializable
    private data class FloatHolder(val value: Float)

    @Serializable
    private data class IntHolder(val value: Int)

    @Serializable
    private data class DefaultHolder(val value: Int? = 5)
}

@Serializable
private sealed interface Clash {
    @Serializable
    data object Same : Clash
}

private object ClashHolder {
    @Serializable
    data object Same : Clash
}

@Serializable
private enum class DuplicateRaw {
    @WireRawString("email")
    email,

    @WireRawString("email")
    mail,
}

@Serializable
private enum class RawEqualsOtherName {
    @WireRawString("mail")
    email,
    mail,
}

@Serializable
private enum class PartialRawInt {
    @WireRawInt(1)
    a,
    b,
}

@Serializable
private sealed interface EmptyKind {
    @Serializable
    @kotlinx.serialization.SerialName("dotted.")
    data object Dotted : EmptyKind
}
