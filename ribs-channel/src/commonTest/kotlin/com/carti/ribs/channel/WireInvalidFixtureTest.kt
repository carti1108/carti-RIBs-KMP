package com.carti.ribs.channel

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.test.fail

/** fixtures/wire/invalid: 정보를 잃는 값과 모르는 case는 모두 디코딩에 실패해야 한다. */
class WireInvalidFixtureTest {
    @Test
    fun everyInvalidActionFailsToDecode() {
        val items = Json.parseToJsonElement(WireFixtures.text("invalid/SampleViewAction.json")) as JsonArray

        val accepted = items.filter { item ->
            try {
                Wire.decodeFromJsonElement(SampleViewAction.serializer(), item)
                true
            } catch (_: WireDecodingException) {
                false
            }
        }

        assertTrue(items.size == 16, "fixture size changed: ${items.size}")
        if (accepted.isNotEmpty()) fail("decoded although invalid: $accepted")
    }

    @Test
    fun adr0040InvalidActionsFailForTheExpectedReason() {
        val items = Json.parseToJsonElement(WireFixtures.text("invalid/SampleViewAction.json")) as JsonArray

        val messages = items.takeLast(5).map { item ->
            assertFailsWith<WireDecodingException> { Wire.decodeFromJsonElement(SampleViewAction.serializer(), item) }.message
        }

        assertEquals(
            listOf(
                "$.offset: Int32 out of range",
                "$.offset: Int32 out of range",
                "$.value.error: expected object with kind",
                "$.value: missing field 'value'",
                "$.value.value.value: Int32 out of range",
            ),
            messages,
        )
    }

    @Test
    fun errorNamesThePathNotTheValue() {
        val error = assertFailsWith<WireDecodingException> {
            Wire.decodeFromString(SampleViewAction.serializer(), """{"kind":"resize","width":70000,"height":1,"scale":1}""")
        }

        assertEquals("$.width: UInt16 out of range", error.message)
    }

    @Test
    fun unknownKindAndMissingFieldAreDecodingErrors() {
        assertFailsWith<WireDecodingException> { Wire.decodeFromString(SampleViewAction.serializer(), """{"kind":"explode"}""") }
        assertFailsWith<WireDecodingException> { Wire.decodeFromString(SampleViewAction.serializer(), """{"value":5}""") }
        assertFailsWith<WireDecodingException> { Wire.decodeFromString(SampleViewAction.serializer(), "not json") }
    }

    @Test
    fun unsignedLongRejectsNegativeAndOverflow() {
        val serializer = Holder.serializer()

        assertEquals(ULong.MAX_VALUE, Wire.decodeFromString(serializer, """{"value":"18446744073709551615"}""").value)
        assertFailsWith<WireDecodingException> { Wire.decodeFromString(serializer, """{"value":"-1"}""") }
        assertFailsWith<WireDecodingException> { Wire.decodeFromString(serializer, """{"value":"18446744073709551616"}""") }
        assertFailsWith<WireDecodingException> { Wire.decodeFromString(serializer, """{"value":1}""") }
    }

    @Test
    fun duplicateKeyInKeyValueArrayFails() {
        val serializer = MapSerializer(Long.serializer(), String.serializer())

        assertFailsWith<WireDecodingException> {
            Wire.decodeFromString(serializer, """[{"key":"1","value":"a"},{"key":"1","value":"b"}]""")
        }
    }

    @Test
    fun nonFiniteFloatIsAContractViolationWhenEncoding() {
        assertFailsWith<IllegalArgumentException> {
            Wire.encodeToJsonElement(SampleViewAction.serializer(), SampleViewAction.Resize(1u, 1, Float.NaN))
        }
    }

    @Serializable
    private data class Holder(val value: ULong)
}
