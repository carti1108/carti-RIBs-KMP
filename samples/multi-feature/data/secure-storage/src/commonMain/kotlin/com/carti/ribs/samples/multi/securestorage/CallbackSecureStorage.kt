package com.carti.ribs.samples.multi.securestorage

import com.carti.ribs.ShellCall
import com.carti.ribs.ShellProvided
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** [CallbackSecureStorage.read]의 응답. 셸은 이 중 하나를 한 번 부른다. 어느 스레드에서 불러도 된다. */
interface SecureReadReply {
    fun found(value: String)

    fun notFound()

    fun denied()

    fun transportFailed(message: String)
}

/** [CallbackSecureStorage.write]·[CallbackSecureStorage.delete]의 응답. 셸은 이 중 하나를 한 번 부른다. */
interface SecureWriteReply {
    fun done()

    fun denied()

    fun transportFailed(message: String)
}

/**
 * Swift 셸이 구현하는 [SecureStorage]. Swift 경계에 suspend·sealed를 두지 않으려고 콜백으로 받는다(ADR-0006, ADR-0017).
 * 작업은 부른 스레드를 막지 않고 셸이 고른 스레드에서 돌린다. [asSecureStorage]로 감싸 공유 코드에 넘긴다.
 */
interface CallbackSecureStorage : ShellProvided {
    fun read(key: String, reply: SecureReadReply): ShellCall

    fun write(key: String, value: String, reply: SecureWriteReply): ShellCall

    fun delete(key: String, reply: SecureWriteReply): ShellCall
}

/** 콜백 셸을 코루틴 인터페이스로 바꾼다. 취소는 [ShellCall.cancel]로 넘기고, 취소 뒤나 두 번째로 온 응답은 버린다. */
fun CallbackSecureStorage.asSecureStorage(): SecureStorage = CallbackSecureStorageAdapter(this)

private class CallbackSecureStorageAdapter(private val shell: CallbackSecureStorage) : SecureStorage {
    override suspend fun read(key: String): SecureReadResult {
        requireKey(key)
        return awaitShell { continuation ->
            val once = OnceReply(continuation)
            shell.read(key, object : SecureReadReply {
                override fun found(value: String) = once.answer(SecureReadResult.Found(value))
                override fun notFound() = once.answer(SecureReadResult.NotFound)
                override fun denied() = once.answer(SecureReadResult.Denied)
                override fun transportFailed(message: String) = once.fail(message)
            })
        }
    }

    override suspend fun write(key: String, value: String): SecureWriteResult {
        requireKey(key)
        return awaitShell { continuation -> shell.write(key, value, writeReply(continuation)) }
    }

    override suspend fun delete(key: String): SecureWriteResult {
        requireKey(key)
        return awaitShell { continuation -> shell.delete(key, writeReply(continuation)) }
    }

    private fun writeReply(continuation: CancellableContinuation<SecureWriteResult>): SecureWriteReply {
        val once = OnceReply(continuation)
        return object : SecureWriteReply {
            override fun done() = once.answer(SecureWriteResult.Done)
            override fun denied() = once.answer(SecureWriteResult.Denied)
            override fun transportFailed(message: String) = once.fail(message)
        }
    }
}

private fun requireKey(key: String) = require(key.isNotBlank()) { "Secure storage key must not be blank" }

private suspend fun <T> awaitShell(start: (CancellableContinuation<T>) -> ShellCall): T =
    suspendCancellableCoroutine { continuation ->
        val call = start(continuation)
        continuation.invokeOnCancellation { call.cancel() }
    }

/**
 * 응답을 한 번만 넘긴다. 셸은 응답을 아무 스레드에서나 부를 수 있어 원자적으로 막는다.
 * 취소된 뒤에 온 응답은 `suspendCancellableCoroutine`이 버린다.
 */
@OptIn(ExperimentalAtomicApi::class)
private class OnceReply<T>(private val continuation: CancellableContinuation<T>) {
    private val replied = AtomicBoolean(false)

    fun answer(value: T) {
        if (replied.compareAndSet(expectedValue = false, newValue = true)) continuation.resume(value)
    }

    fun fail(message: String) {
        if (replied.compareAndSet(expectedValue = false, newValue = true)) {
            continuation.resumeWithException(SecureStorageException(message))
        }
    }
}
