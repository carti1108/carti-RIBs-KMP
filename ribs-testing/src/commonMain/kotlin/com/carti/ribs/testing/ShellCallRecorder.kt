package com.carti.ribs.testing

import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.reflect.KClass

/**
 * 셸 기능 호출 하나를 나타내는 요청 객체. [R]은 그 호출의 결과 타입이다(ADR-0018).
 * 기록용 가짜는 메서드마다 `data class`로 요청을 정의한다. 예: `data class Read(val key: String) : ShellRequest<SecureReadResult>`.
 * 요청 클래스에 타입 매개변수를 두지 않는다. [ShellCallRecorder.next]는 실행 시점에 클래스만 비교하므로
 * `Get<Int>`로 나간 요청을 `next<Get<String>>()`으로 꺼내도 막지 못하고, 잘못된 응답은 호출한 쪽에서 `ClassCastException`이 된다.
 */
public interface ShellRequest<R>

/**
 * 셸 기능 요청을 기록하고, 테스트가 응답을 넣게 하는 도구(ADR-0018). 목 라이브러리 없이 공통 테스트에서 쓴다.
 *
 * 기록용 가짜는 셸 기능 메서드에서 [await]를 부른다. 테스트는 [next]로 가장 오래된 요청을 꺼내
 * [PendingShellCall.respond]나 [PendingShellCall.fail]로 답하고, 끝에 [assertNoPending]으로 남은 요청이 없는지 확인한다.
 * 호출한 코루틴이 취소되면 그 요청은 [PendingShellCall.isCancelled]가 되고 남은 요청에서 빠진다.
 *
 * 한 스레드(테스트 디스패처)에서만 쓴다. 내부에 락이 없다.
 */
public class ShellCallRecorder {
    private val history = mutableListOf<ShellRequest<*>>()
    private val active = mutableListOf<PendingShellCall<*>>()
    private var handedOut = 0

    /** 지금까지 받은 모든 요청. 받은 순서다. 응답·취소 여부와 관계없이 남는다. */
    public val requests: List<ShellRequest<*>> get() = history.toList()

    /** 기록용 가짜가 부른다. 테스트가 응답할 때까지 멈춘다. */
    public suspend fun <R> await(request: ShellRequest<R>): R = suspendCancellableCoroutine { continuation ->
        history += request
        val call = PendingShellCall(request, continuation, onFinished = ::finish)
        active += call
        continuation.invokeOnCancellation { call.markCancelled() }
    }

    /** 아직 꺼내지 않은 가장 오래된 요청을 꺼낸다. 타입이 다르거나 요청이 없으면 실패한다. */
    public fun <T : ShellRequest<*>> next(type: KClass<T>): PendingShellCall<T> {
        val call = active.getOrNull(handedOut) ?: throw AssertionError(
            if (active.isEmpty()) {
                "No shell request waiting for an answer. Run the test dispatcher (runCurrent) after the code under test calls the shell."
            } else {
                "Every waiting shell request was already taken with next() but not answered: ${active.joinToString { it.request.toString() }}"
            },
        )
        if (!type.isInstance(call.request)) {
            throw AssertionError("Expected next shell request of type ${type.simpleName}, but it was ${call.request}")
        }
        handedOut++
        @Suppress("UNCHECKED_CAST")
        return call as PendingShellCall<T>
    }

    /** 응답도 취소도 되지 않은 요청이 있으면 실패한다. 꺼냈지만 답하지 않은 요청도 포함한다. */
    public fun assertNoPending() {
        if (active.isNotEmpty()) {
            throw AssertionError("Shell requests left without an answer: ${active.joinToString { it.request.toString() }}")
        }
    }

    private fun finish(call: PendingShellCall<*>) {
        val index = active.indexOf(call)
        if (index < 0) return
        active.removeAt(index)
        if (index < handedOut) handedOut--
    }
}

/** [ShellCallRecorder.next]로 꺼낸 요청 하나. */
public inline fun <reified T : ShellRequest<*>> ShellCallRecorder.next(): PendingShellCall<T> = next(T::class)

/** 셸 기능 호출 하나. 응답은 한 번만 할 수 있고, 호출한 쪽이 취소한 뒤에는 할 수 없다. */
public class PendingShellCall<out T : ShellRequest<*>> internal constructor(
    public val request: T,
    private val continuation: CancellableContinuation<*>,
    private val onFinished: (PendingShellCall<*>) -> Unit,
) {
    /**
     * 호출한 코루틴이 응답 전에 취소됐다(시간 초과 포함).
     * 응답을 넣은 뒤 호출한 쪽이 재개되기 전에 취소되면 호출한 쪽은 `CancellationException`을 받지만 이 값은 false로 남는다.
     */
    public var isCancelled: Boolean = false
        private set

    private var answered = false

    /** 셸 기능이 이 결과를 돌려준 것처럼 호출한 쪽을 재개한다. */
    internal fun resume(result: Any?) {
        checkAnswerable()
        answered = true
        onFinished(this)
        @Suppress("UNCHECKED_CAST")
        (continuation as CancellableContinuation<Any?>).resume(result)
    }

    /** 셸 기능이 이 예외를 던진 것처럼 호출한 쪽을 재개한다. 전송 오류(예: `SecureStorageException`)를 넣을 때 쓴다. */
    public fun fail(error: Throwable) {
        checkAnswerable()
        answered = true
        onFinished(this)
        continuation.resumeWithException(error)
    }

    internal fun markCancelled() {
        isCancelled = true
        onFinished(this)
    }

    private fun checkAnswerable() {
        check(!isCancelled) { "Shell request $request was cancelled by the caller; it cannot be answered" }
        check(!answered) { "Shell request $request was already answered" }
    }
}

/** 셸 기능이 [result]를 돌려준 것처럼 호출한 쪽을 재개한다. 결과 타입은 요청 타입이 정한다. */
public fun <R> PendingShellCall<ShellRequest<R>>.respond(result: R) {
    resume(result)
}
