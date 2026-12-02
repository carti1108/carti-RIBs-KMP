package com.carti.ribs.samples.multi.securestorage

import com.carti.ribs.ShellProvided

/** [SecureStorage.read] 결과. */
sealed interface SecureReadResult {
    data class Found(val value: String) : SecureReadResult

    data object NotFound : SecureReadResult

    /** 사용자나 OS가 접근을 거절했다(생체 인증 취소, 기기 잠김 등). */
    data object Denied : SecureReadResult
}

/** [SecureStorage.write]·[SecureStorage.delete] 결과. 없는 키를 지워도 [Done]이다. */
sealed interface SecureWriteResult {
    data object Done : SecureWriteResult

    /** 사용자나 OS가 접근을 거절했다. */
    data object Denied : SecureWriteResult
}

/** 셸이 결과를 만들지 못했다(OS 오류 코드 등). 메시지는 셸이 준 설명이다. 취소는 이것이 아니라 `CancellationException`이다. */
class SecureStorageException(message: String) : Exception(message)

/**
 * 키 하나에 UTF-8 문자열 하나를 안전하게 보관하는 셸 기능(ADR-0017).
 * iOS는 Keychain, Android는 Keystore로 암호화한 저장소, 웹은 메모리에 둔다. 키는 비어 있지 않아야 한다.
 *
 * 셸이 결과를 만들지 못하면 [SecureStorageException]을 던진다. 호출한 코루틴이 취소되면 셸 작업도 취소한다.
 * 셸은 받은 순서대로 처리한다(저장 직후 삭제하면 삭제가 나중에 적용된다). 부른 스레드는 막지 않는다.
 */
interface SecureStorage : ShellProvided {
    suspend fun read(key: String): SecureReadResult

    suspend fun write(key: String, value: String): SecureWriteResult

    suspend fun delete(key: String): SecureWriteResult
}
