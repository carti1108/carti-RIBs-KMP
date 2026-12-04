package com.carti.ribs.samples.multi.securestorage.channel

import com.carti.ribs.channel.ShellCallResult
import com.carti.ribs.channel.ShellCapability
import com.carti.ribs.channel.ShellMethod
import com.carti.ribs.channel.ShellTransportException
import com.carti.ribs.channel.WireChannel
import com.carti.ribs.samples.multi.securestorage.SecureReadResult
import com.carti.ribs.samples.multi.securestorage.SecureStorage
import com.carti.ribs.samples.multi.securestorage.SecureStorageException
import com.carti.ribs.samples.multi.securestorage.SecureWriteResult
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer

/** [SecureStorage]가 셸에서 받는 선언한 오류. 연관값이 없어도 wire는 `{"kind": "denied"}`다. */
@Serializable
sealed interface SecureStorageError {
    /** 사용자나 OS가 접근을 거절했다. */
    @Serializable
    data object Denied : SecureStorageError
}

@Serializable
internal data class KeyArgs(val key: String)

@Serializable
internal data class WriteArgs(val key: String, val value: String)

/**
 * 채널로 부르는 [SecureStorage]의 wire 모양(ADR-0023). 셸 쪽 처리 인터페이스는 [capability]를 넣은 스키마에서 생성한다.
 * - `read(key) -> String?`: 없으면 `null`.
 * - `write(key, value)`, `delete(key)`: 반환값 없음.
 * - 오류는 셋 다 [SecureStorageError].
 */
object SecureStorageWire {
    internal val read = ShellMethod("read", KeyArgs.serializer(), String.serializer().nullable, SecureStorageError.serializer())
    internal val write = ShellMethod("write", WriteArgs.serializer(), Unit.serializer(), SecureStorageError.serializer())
    internal val delete = ShellMethod("delete", KeyArgs.serializer(), Unit.serializer(), SecureStorageError.serializer())

    val capability: ShellCapability = ShellCapability("SecureStorage", listOf(read, write, delete))
}

/**
 * 채널을 쓰는 셸(iOS·macOS Swift, ADR-0021)이 구현하는 [SecureStorage]. 공유 코드는 이것을 [SecureStorage]로만 본다.
 * 셸이 결과를 만들지 못하면 [SecureStorageException], 취소는 `CancellationException`이다(늦은 응답은 채널이 버린다).
 */
class ChannelSecureStorage(private val channel: WireChannel) : SecureStorage {
    override suspend fun read(key: String): SecureReadResult {
        requireKey(key)
        return when (val result = call { channel.call(SecureStorageWire.capability, SecureStorageWire.read, KeyArgs(key)) }) {
            is ShellCallResult.Success -> result.value?.let(SecureReadResult::Found) ?: SecureReadResult.NotFound
            is ShellCallResult.Failure -> when (result.error) {
                SecureStorageError.Denied -> SecureReadResult.Denied
            }
        }
    }

    override suspend fun write(key: String, value: String): SecureWriteResult {
        requireKey(key)
        return writeResult(call { channel.call(SecureStorageWire.capability, SecureStorageWire.write, WriteArgs(key, value)) })
    }

    override suspend fun delete(key: String): SecureWriteResult {
        requireKey(key)
        return writeResult(call { channel.call(SecureStorageWire.capability, SecureStorageWire.delete, KeyArgs(key)) })
    }

    private fun writeResult(result: ShellCallResult<Unit, SecureStorageError>): SecureWriteResult = when (result) {
        is ShellCallResult.Success -> SecureWriteResult.Done
        is ShellCallResult.Failure -> when (result.error) {
            SecureStorageError.Denied -> SecureWriteResult.Denied
        }
    }

    private suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (error: ShellTransportException) {
        throw SecureStorageException(error.message.orEmpty())
    }
}

private fun requireKey(key: String) = require(key.isNotBlank()) { "Secure storage key must not be blank" }
