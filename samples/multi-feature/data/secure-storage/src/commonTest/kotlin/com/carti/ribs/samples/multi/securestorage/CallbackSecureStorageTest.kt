package com.carti.ribs.samples.multi.securestorage

import com.carti.ribs.ShellCall
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CallbackSecureStorageTest {

    @Test
    fun readReturnsEachResultCase() = runTest {
        val shell = FakeCallbackSecureStorage()
        val storage = shell.asSecureStorage()

        val found = async(start = CoroutineStart.UNDISPATCHED) { storage.read("token") }
        shell.reads.single().reply.found("abc")
        assertEquals(SecureReadResult.Found("abc"), found.await())

        val missing = async(start = CoroutineStart.UNDISPATCHED) { storage.read("token") }
        shell.reads[1].reply.notFound()
        assertEquals(SecureReadResult.NotFound, missing.await())

        val denied = async(start = CoroutineStart.UNDISPATCHED) { storage.read("token") }
        shell.reads[2].reply.denied()
        assertEquals(SecureReadResult.Denied, denied.await())

        assertEquals(listOf("token", "token", "token"), shell.reads.map { it.key })
    }

    @Test
    fun writeAndDeletePassArgumentsAndReturnResults() = runTest {
        val shell = FakeCallbackSecureStorage()
        val storage = shell.asSecureStorage()

        val written = async(start = CoroutineStart.UNDISPATCHED) { storage.write("token", "abc") }
        val write = shell.writes.single()
        assertEquals("token" to "abc", write.key to write.value)
        write.reply.done()
        assertEquals(SecureWriteResult.Done, written.await())

        val deleted = async(start = CoroutineStart.UNDISPATCHED) { storage.delete("token") }
        assertEquals("token", shell.deletes.single().key)
        shell.deletes.single().reply.denied()
        assertEquals(SecureWriteResult.Denied, deleted.await())
    }

    @Test
    fun transportFailureThrowsWithShellMessage() = runTest {
        val shell = FakeCallbackSecureStorage()
        val storage = shell.asSecureStorage()

        val read = async(start = CoroutineStart.UNDISPATCHED) {
            assertFailsWith<SecureStorageException> { storage.read("token") }
        }
        shell.reads.single().reply.transportFailed("errSecMissingEntitlement (-34018)")

        assertEquals("errSecMissingEntitlement (-34018)", read.await().message)
    }

    @Test
    fun cancellingTheCallerCancelsTheShellCallAndDropsLateReply() = runTest {
        val shell = FakeCallbackSecureStorage()
        val storage = shell.asSecureStorage()

        val read = async(start = CoroutineStart.UNDISPATCHED) { storage.read("token") }
        val call = shell.reads.single()
        assertFalse(call.handle.cancelled)

        read.cancel()
        runCurrent()

        assertTrue(call.handle.cancelled)
        call.reply.found("late") // 취소 뒤에 온 응답은 버린다
        assertTrue(read.isCancelled)
    }

    @Test
    fun timeoutInCoreCancelsTheShellCall() = runTest {
        val shell = FakeCallbackSecureStorage()
        val storage = shell.asSecureStorage()

        val result = async { withTimeoutOrNull(5_000) { storage.read("token") } }
        runCurrent()
        advanceTimeBy(5_001)

        assertNull(result.await())
        assertTrue(shell.reads.single().handle.cancelled)
    }

    @Test
    fun secondReplyIsIgnored() = runTest {
        val shell = FakeCallbackSecureStorage()
        val storage = shell.asSecureStorage()

        val read = async(start = CoroutineStart.UNDISPATCHED) { storage.read("token") }
        val reply = shell.reads.single().reply
        reply.found("first")
        reply.transportFailed("second")
        reply.notFound()

        assertEquals(SecureReadResult.Found("first"), read.await())
    }

    @Test
    fun blankKeyFailsBeforeReachingShell() = runTest {
        val shell = FakeCallbackSecureStorage()
        val storage = shell.asSecureStorage()

        assertFailsWith<IllegalArgumentException> { storage.read(" ") }
        assertFailsWith<IllegalArgumentException> { storage.write("", "v") }
        assertFailsWith<IllegalArgumentException> { storage.delete("") }
        assertTrue(shell.reads.isEmpty() && shell.writes.isEmpty() && shell.deletes.isEmpty())
    }
}

/** 받은 호출을 모아 두고, 테스트가 응답 객체로 결과를 넣는 Swift 셸 대역. */
private class FakeCallbackSecureStorage : CallbackSecureStorage {
    class Handle : ShellCall {
        var cancelled = false
        override fun cancel() {
            cancelled = true
        }
    }

    class Read(val key: String, val reply: SecureReadReply, val handle: Handle)
    class Write(val key: String, val value: String, val reply: SecureWriteReply, val handle: Handle)
    class Delete(val key: String, val reply: SecureWriteReply, val handle: Handle)

    val reads = mutableListOf<Read>()
    val writes = mutableListOf<Write>()
    val deletes = mutableListOf<Delete>()

    override fun read(key: String, reply: SecureReadReply): ShellCall =
        Handle().also { reads += Read(key, reply, it) }

    override fun write(key: String, value: String, reply: SecureWriteReply): ShellCall =
        Handle().also { writes += Write(key, value, reply, it) }

    override fun delete(key: String, reply: SecureWriteReply): ShellCall =
        Handle().also { deletes += Delete(key, reply, it) }
}
