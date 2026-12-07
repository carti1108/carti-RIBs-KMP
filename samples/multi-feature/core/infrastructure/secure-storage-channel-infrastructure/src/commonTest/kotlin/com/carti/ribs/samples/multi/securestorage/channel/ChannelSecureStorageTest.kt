package com.carti.ribs.samples.multi.securestorage.channel

import com.carti.ribs.channel.ChannelMessage
import com.carti.ribs.channel.WireChannel
import com.carti.ribs.channel.WireSchema
import com.carti.ribs.samples.multi.securestorage.SecureReadResult
import com.carti.ribs.samples.multi.securestorage.SecureStorage
import com.carti.ribs.samples.multi.securestorage.SecureStorageException
import com.carti.ribs.samples.multi.securestorage.SecureWriteResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** 채널을 쓰는 셸(iOS·macOS Swift)의 보안 저장소 어댑터(ADR-0017, ADR-0023). */
@OptIn(ExperimentalCoroutinesApi::class)
class ChannelSecureStorageTest {
    private val sent = mutableListOf<ChannelMessage>()
    private val channel = WireChannel { sent += ChannelMessage.decode(it) }
    private val storage = ChannelSecureStorage(channel)

    @Test
    fun readSendsTheKeyAndMapsFoundAndNotFound() = runTest {
        val found = start { storage.read("session") }
        assertEquals("""{"key":"session"}""", (sent.single() as ChannelMessage.Request).args.toString())
        respond("r1", """{"kind":"success","value":"kim"}""")
        assertEquals(SecureReadResult.Found("kim"), found.await())

        val missing = start { storage.read("other") }
        respond("r2", """{"kind":"success","value":null}""")
        assertEquals(SecureReadResult.NotFound, missing.await())
    }

    @Test
    fun deniedFailureBecomesTheDeniedCase() = runTest {
        val read = start { storage.read("k") }
        respond("r1", """{"kind":"failure","error":{"kind":"denied"}}""")
        val write = start { storage.write("k", "v") }
        respond("r2", """{"kind":"failure","error":{"kind":"denied"}}""")

        assertEquals(SecureReadResult.Denied, read.await())
        assertEquals(SecureWriteResult.Denied, write.await())
    }

    @Test
    fun writeAndDeleteSucceedWithoutValue() = runTest {
        val write = start { storage.write("k", "v") }
        assertEquals("""{"key":"k","value":"v"}""", (sent.last() as ChannelMessage.Request).args.toString())
        respond("r1", """{"kind":"success"}""")
        val delete = start { storage.delete("k") }
        respond("r2", """{"kind":"success"}""")

        assertEquals(SecureWriteResult.Done, write.await())
        assertEquals(SecureWriteResult.Done, delete.await())
        assertEquals(listOf("write", "delete"), sent.map { (it as ChannelMessage.Request).method })
    }

    @Test
    fun transportFailureIsASecureStorageException() = runTest {
        val read = start { runCatching { storage.read("k") } }

        respond("r1", """{"kind":"transport","message":"keychain -25291"}""")

        val error = read.await().exceptionOrNull()
        assertTrue(error is SecureStorageException, "got $error")
        assertEquals("keychain -25291", error.message)
    }

    @Test
    fun blankKeyFailsBeforeAnyRequest() = runTest {
        assertFailsWith<IllegalArgumentException> { storage.read(" ") }
        assertTrue(sent.isEmpty())
    }

    @Test
    fun cancelledCallIsCancellationAndItsLateResponseIsDropped() = runTest {
        val read = start { runCatching { storage.read("k") } }

        read.cancel()
        runCurrent()
        respond("r1", """{"kind":"success","value":"late"}""")

        assertTrue(read.isCancelled)
        assertTrue(runCatching { read.await() }.exceptionOrNull() is CancellationException)
    }

    @Test
    fun schemaDescribesTheCapabilityForShellGenerators() {
        val schema = WireSchema.build(emptyList(), listOf(SecureStorageWire.capability))

        val capability = schema.getValue("shellCapabilities").jsonArray.single().jsonObject
        assertEquals("SecureStorage", capability.getValue("name").jsonPrimitive.content)
        assertEquals(
            listOf("read", "write", "delete"),
            capability.getValue("methods").jsonArray.map { it.jsonObject.getValue("name").jsonPrimitive.content },
        )
        assertEquals("SecureStorageError", schema.getValue("types").jsonArray.single().jsonObject.getValue("name").jsonPrimitive.content)
    }

    /** 호출을 띄우고 요청을 보낼 때까지 돌린다. */
    private fun <T> TestScope.start(block: suspend () -> T): Deferred<T> = async { block() }.also { runCurrent() }

    private fun respond(requestId: String, result: String) {
        channel.receive("""{"v":1,"op":"response","requestId":"$requestId","result":$result}""")
    }
}
