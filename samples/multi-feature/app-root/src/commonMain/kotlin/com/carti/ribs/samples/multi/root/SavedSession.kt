package com.carti.ribs.samples.multi.root

import com.carti.ribs.samples.multi.securestorage.SecureReadResult
import com.carti.ribs.samples.multi.securestorage.SecureStorage
import com.carti.ribs.samples.multi.securestorage.SecureStorageException

/**
 * 로그인한 이름을 보안 저장소 셸 기능([SecureStorage], ADR-0017)에 두어 다음 실행에서 로그인을 건너뛴다.
 * 샘플은 토큰을 발급하지 않아 이름만 둔다. 실제 앱은 같은 자리에 토큰을 둔다(ADR-0015).
 */
class SavedSession(private val storage: SecureStorage) {
    /** 저장한 이름. 없거나, 접근이 거절됐거나, 셸이 읽지 못하면 null이고 사용자는 다시 로그인한다. */
    suspend fun restore(): String? = try {
        (storage.read(USER_NAME_KEY) as? SecureReadResult.Found)?.value?.takeIf { it.isNotBlank() }
    } catch (_: SecureStorageException) {
        null
    }

    // shortcut: 저장·삭제 실패를 화면에 알리지 않는다. 샘플에는 로그 수단이 없다. 실제 앱은 삭제 실패를 기록하고 다시 시도한다.
    suspend fun save(userName: String) {
        try {
            storage.write(USER_NAME_KEY, userName)
        } catch (_: SecureStorageException) {
        }
    }

    suspend fun clear() {
        try {
            storage.delete(USER_NAME_KEY)
        } catch (_: SecureStorageException) {
        }
    }

    companion object {
        const val USER_NAME_KEY: String = "session.userName"
    }
}
