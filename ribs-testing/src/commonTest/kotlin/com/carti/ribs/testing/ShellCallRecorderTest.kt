package com.carti.ribs.testing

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
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShellCallRecorderTest {
    private val recorder = ShellCallRecorder()
    private val storage = RecordingStorage(recorder)

    @Test
    fun respondResumesCallerWithResult() = runTest {
        val read = async(start = CoroutineStart.UNDISPATCHED) { storage.read("token") }

        val call = recorder.next<Read>()
        assertEquals(Read("token"), call.request)
        call.respond("abc")

        assertEquals("abc", read.await())
        recorder.assertNoPending()
    }

    @Test
    fun failThrowsInCaller() = runTest {
        val read = async(start = CoroutineStart.UNDISPATCHED) { runCatching { storage.read("token") } }

        recorder.next<Read>().fail(IllegalStateException("keychain"))

        // JVM 코루틴은 스택 복구를 위해 예외를 복사해 다시 던지므로 같은 객체가 아니라 타입과 메시지로 비교한다.
        val error = read.await().exceptionOrNull()
        assertIs<IllegalStateException>(error)
        assertEquals("keychain", error.message)
    }

    @Test
    fun requestsComeOutInCallOrderAndRequestsKeepsAll() = runTest {
        async(start = CoroutineStart.UNDISPATCHED) { storage.write("a", "1") }
        async(start = CoroutineStart.UNDISPATCHED) { storage.read("a") }

        recorder.next<Write>().respond(Unit)
        recorder.next<Read>().respond(null)

        assertEquals(listOf(Write("a", "1"), Read("a")), recorder.requests)
    }

    @Test
    fun nextWithWrongTypeNamesTheActualRequest() = runTest {
        backgroundScope.async(start = CoroutineStart.UNDISPATCHED) { storage.read("token") }

        val error = assertFailsWith<AssertionError> { recorder.next<Write>() }

        assertTrue("Read(key=token)" in error.message.orEmpty(), error.message)
    }

    @Test
    fun nextWithoutRequestFails() {
        assertFailsWith<AssertionError> { recorder.next<Read>() }
    }

    @Test
    fun assertNoPendingListsUnansweredRequests() = runTest {
        // 답하지 않을 요청이라 테스트가 끝날 때 취소되는 backgroundScope에서 띄운다.
        backgroundScope.async(start = CoroutineStart.UNDISPATCHED) { storage.read("token") }
        backgroundScope.async(start = CoroutineStart.UNDISPATCHED) { storage.write("k", "v") }
        recorder.next<Read>() // 꺼냈지만 응답하지 않은 요청도 남은 요청이다

        val error = assertFailsWith<AssertionError> { recorder.assertNoPending() }

        assertTrue("Read(key=token)" in error.message.orEmpty(), error.message)
        assertTrue("Write(key=k, value=v)" in error.message.orEmpty(), error.message)
    }

    @Test
    fun callerCancellationIsRecordedAndRespondingAfterwardsFails() = runTest {
        val read = async(start = CoroutineStart.UNDISPATCHED) { storage.read("token") }
        val call = recorder.next<Read>()
        assertFalse(call.isCancelled)

        read.cancel()
        runCurrent()

        assertTrue(call.isCancelled)
        recorder.assertNoPending() // 취소된 요청은 남은 요청이 아니다
        assertFailsWith<IllegalStateException> { call.respond("late") }
    }

    @Test
    fun respondingTwiceFails() = runTest {
        async(start = CoroutineStart.UNDISPATCHED) { storage.read("token") }
        val call = recorder.next<Read>()
        call.respond("a")

        assertFailsWith<IllegalStateException> { call.respond("b") }
    }

    @Test
    fun timeoutInCoreUsesVirtualTimeAndCancelsRequest() = runTest {
        val result = async { withTimeoutOrNull(TIMEOUT_MS) { storage.read("token") } }
        runCurrent()
        val call = recorder.next<Read>()

        advanceTimeBy(TIMEOUT_MS - 1)
        runCurrent()
        assertFalse(call.isCancelled)

        advanceTimeBy(2)
        assertNull(result.await())
        assertTrue(call.isCancelled)
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}

private data class Read(val key: String) : ShellRequest<String?>
private data class Write(val key: String, val value: String) : ShellRequest<Unit>

/** 테스트용 셸 기능의 기록용 가짜. 메서드마다 요청 객체를 기록기에 넘긴다. */
private class RecordingStorage(private val recorder: ShellCallRecorder) {
    suspend fun read(key: String): String? = recorder.await(Read(key))
    suspend fun write(key: String, value: String): Unit = recorder.await(Write(key, value))
}
