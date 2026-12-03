package com.carti.ribs.channel

import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** 채널로 셸 기능 부르기(ADR-0023, carti-RIBs-Swift ADR-0043과 같은 규칙). */
@OptIn(ExperimentalCoroutinesApi::class)
class WireChannelShellCallTest {
    private val sent = mutableListOf<ChannelMessage>()
    private val channel = WireChannel { sent += ChannelMessage.decode(it) }

    @Test
    fun callSendsRequestAndReturnsDecodedSuccess() = runTest {
        val call = start { channel.call(SampleStorage, SampleLoad, LoadArgs("k")) }

        assertEquals(
            ChannelMessage.Request("r1", "SampleStorage", "load", Json.parseToJsonElement("""{"key":"k"}""") as JsonObject),
            sent.single(),
        )
        respond("r1", """{"kind":"success","value":{"name":"a","color":3}}""")

        assertEquals(ShellCallResult.Success(Tag("a", 3u)), call.await())
    }

    @Test
    fun voidReturnSucceedsWithoutValueAndArgumentsKeepTheirNames() = runTest {
        val call = start { channel.call(SampleStorage, SampleSave, SaveArgs(Tag("a", 1u), "k")) }

        assertEquals("""{"tag":{"name":"a","color":1},"key":"k"}""", (sent.single() as ChannelMessage.Request).args.toString())
        respond("r1", """{"kind":"success"}""")

        assertEquals(ShellCallResult.Success(Unit), call.await())
    }

    @Test
    fun optionalReturnWithoutValueIsNull() = runTest {
        val call = start { channel.call(SampleStorage, SampleLoad, LoadArgs("k")) }

        respond("r1", """{"kind":"success"}""")

        assertEquals(ShellCallResult.Success(null), call.await())
    }

    @Test
    fun failureIsDecodedAsTheDeclaredError() = runTest {
        val call = start { channel.call(SampleStorage, SampleLoad, LoadArgs("k")) }

        respond("r1", """{"kind":"failure","error":{"kind":"offline","reason":"airplane"}}""")

        assertEquals(ShellCallResult.Failure(SampleShellError.Offline("airplane")), call.await())
    }

    @Test
    fun transportResultThrowsShellTransportException() = runTest {
        val call = start { runCatching { channel.call(SampleStorage, SampleCount, CountArgs) } }

        respond("r1", """{"kind":"transport","message":"no handler"}""")

        val error = call.await().exceptionOrNull()
        assertTrue(error is ShellTransportException, "got $error")
        assertEquals("no handler", error.message)
    }

    @Test
    fun undecodableValueUnknownErrorKindAndUnknownResultKindAreTransport() = runTest {
        val calls = List(3) { start { runCatching { channel.call(SampleStorage, SampleCount, CountArgs) } } }

        respond("r1", """{"kind":"success","value":"not a number"}""")
        respond("r2", """{"kind":"failure","error":{"kind":"exploded"}}""")
        respond("r3", """{"kind":"maybe"}""")

        calls.forEach { assertTrue(it.await().exceptionOrNull() is ShellTransportException) }
    }

    @Test
    fun requestIdsAreNewForEveryCall() = runTest {
        val calls = List(2) { start { channel.call(SampleStorage, SampleCount, CountArgs) } }

        assertEquals(listOf("r1", "r2"), sent.map { (it as ChannelMessage.Request).requestId })
        respond("r1", """{"kind":"success","value":"1"}""")
        respond("r2", """{"kind":"success","value":"2"}""")
        assertEquals(listOf(ShellCallResult.Success(1L), ShellCallResult.Success(2L)), calls.map { it.await() })
    }

    @Test
    fun cancelledCallEndsAtOnceAndItsLateResponseIsDropped() = runTest {
        val call = start { channel.call(SampleStorage, SampleCount, CountArgs) }

        call.cancel()
        runCurrent()
        respond("r1", """{"kind":"success","value":"1"}""")

        assertTrue(call.isCancelled)
    }

    @Test
    fun responsesForUnknownIdsAndSecondResponsesAreDropped() = runTest {
        val call = start { channel.call(SampleStorage, SampleCount, CountArgs) }

        respond("r9", """{"kind":"success","value":"9"}""")
        respond("r1", """{"kind":"success","value":"1"}""")
        respond("r1", """{"kind":"success","value":"2"}""")

        assertEquals(ShellCallResult.Success(1L), call.await())
    }

    @Test
    fun methodMustBelongToTheCapability() = runTest {
        val other = ShellCapability("Other", listOf(ShellMethod("count", CountArgs.serializer(), Long.serializer(), SampleShellError.serializer())))

        assertFailsWith<IllegalArgumentException> { channel.call(other, SampleCount, CountArgs) }
    }

    /** 호출을 띄우고 요청을 보낼 때까지 돌린다. */
    private fun <T> TestScope.start(block: suspend () -> T): Deferred<T> = async { block() }.also { runCurrent() }

    private fun respond(requestId: String, result: String) {
        channel.receive("""{"v":1,"op":"response","requestId":"$requestId","result":$result}""")
    }
}
