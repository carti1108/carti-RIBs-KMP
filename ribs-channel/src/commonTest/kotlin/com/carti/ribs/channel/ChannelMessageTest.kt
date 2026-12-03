package com.carti.ribs.channel

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** fixtures/wire/envelopes와 envelope 규칙(버전, 모르는 op·필드, 선택 필드). */
class ChannelMessageTest {
    @Test
    fun everyEnvelopeFixtureRoundTrips() {
        listOf("mount", "render", "unmount", "request", "action", "response").forEach { op ->
            val text = WireFixtures.text("envelopes/$op.json")

            val message = ChannelMessage.decode(text)

            assertJsonValueEquals(Json.parseToJsonElement(text), Json.parseToJsonElement(ChannelMessage.encode(message)), op)
        }
    }

    @Test
    fun fixturesDecodeToTypedMessages() {
        assertEquals(
            ChannelMessage.Mount(screenId = "1", feature = "Sample", parentId = "0", slot = "content"),
            ChannelMessage.decode(WireFixtures.text("envelopes/mount.json")),
        )
        assertEquals(
            ChannelMessage.Response("r1", ShellResult.Transport("offline")),
            ChannelMessage.decode(WireFixtures.text("envelopes/response.json")),
        )
        val request = ChannelMessage.decode(WireFixtures.text("envelopes/request.json")) as ChannelMessage.Request
        assertEquals("HTTPTransport", request.capability)
        assertEquals("send", request.method)
        assertEquals(JsonPrimitive("/todos"), request.args["path"])
    }

    @Test
    fun shellResultCasesRoundTrip() {
        listOf(
            ShellResult.Success(JsonPrimitive(3)),
            ShellResult.Failure(buildJsonObject { put("kind", "denied") }),
            ShellResult.Transport("offline"),
        ).forEach { result ->
            val message = ChannelMessage.Response("r9", result)
            assertEquals(message, ChannelMessage.decode(ChannelMessage.encode(message)))
        }
    }

    @Test
    fun voidSuccessOmitsValue() {
        val message = ChannelMessage.Response("r2", ShellResult.Success(JsonNull))

        assertEquals("""{"v":1,"op":"response","requestId":"r2","result":{"kind":"success"}}""", ChannelMessage.encode(message))
        assertEquals(message, ChannelMessage.decode(ChannelMessage.encode(message)))
    }

    @Test
    fun absentOptionalFieldsAreOmittedAndNullMeansAbsent() {
        val mount = ChannelMessage.Mount(screenId = "2", feature = "LoggedOut")

        assertEquals("""{"v":1,"op":"mount","screenId":"2","feature":"LoggedOut"}""", ChannelMessage.encode(mount))
        assertEquals(mount, ChannelMessage.decode("""{"v":1,"op":"mount","screenId":"2","feature":"LoggedOut","parentId":null}"""))
    }

    @Test
    fun unknownFieldsAreIgnored() {
        assertEquals(
            ChannelMessage.Unmount("1"),
            ChannelMessage.decode("""{"v":1,"op":"unmount","screenId":"1","future":{"x":1}}"""),
        )
    }

    @Test
    fun wrongVersionUnknownOpAndMissingFieldsAreErrors() {
        listOf(
            """{"v":2,"op":"unmount","screenId":"1"}""",
            """{"op":"unmount","screenId":"1"}""",
            """{"v":1,"op":"explode"}""",
            """{"v":1,"op":"render","screenId":"1"}""",
            """{"v":1,"op":"action","action":{"kind":"refresh"}}""",
            """{"v":1,"op":"response","requestId":"r1","result":{"kind":"maybe"}}""",
            """{"v":1,"op":"mount","screenId":1,"feature":"A"}""",
            """[1,2]""",
        ).forEach { text ->
            assertFailsWith<WireDecodingException>(text) { ChannelMessage.decode(text) }
        }
    }
}
