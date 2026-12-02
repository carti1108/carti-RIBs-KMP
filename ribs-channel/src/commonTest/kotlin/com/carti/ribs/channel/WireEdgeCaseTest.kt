package com.carti.ribs.channel

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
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

    @Serializable
    private data class FloatHolder(val value: Float)

    @Serializable
    private data class IntHolder(val value: Int)

    @Serializable
    private data class DefaultHolder(val value: Int? = 5)
}
