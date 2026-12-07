package com.carti.ribs.samples.multi.auth.infrastructure

import com.carti.ribs.samples.multi.auth.data.AuthLocalDataSource
import com.carti.ribs.samples.multi.securestorage.SecureReadResult
import com.carti.ribs.samples.multi.securestorage.SecureStorage
import com.carti.ribs.samples.multi.securestorage.SecureStorageException

/** 로그인한 이름을 보안 저장소 셸 기능([SecureStorage], ADR-0017)에 둔다. */
class SecureStorageAuthLocalDataSource(private val storage: SecureStorage) : AuthLocalDataSource {
    override suspend fun readUserName(): String? = try {
        (storage.read(USER_NAME_KEY) as? SecureReadResult.Found)?.value
    } catch (_: SecureStorageException) {
        null
    }

    // shortcut: 저장·삭제 실패를 화면에 알리지 않는다. 샘플에는 로그 수단이 없다. 실제 앱은 삭제 실패를 기록하고 다시 시도한다.
    override suspend fun writeUserName(name: String) {
        try {
            storage.write(USER_NAME_KEY, name)
        } catch (_: SecureStorageException) {
        }
    }

    override suspend fun clear() {
        try {
            storage.delete(USER_NAME_KEY)
        } catch (_: SecureStorageException) {
        }
    }

    companion object {
        const val USER_NAME_KEY: String = "session.userName"
    }
}

/** 보안 저장소를 받지 못한 플랫폼용. 저장하지 않으므로 다음 실행에서 다시 로그인한다. */
class InMemoryAuthLocalDataSource : AuthLocalDataSource {
    override suspend fun readUserName(): String? = null

    override suspend fun writeUserName(name: String) {}

    override suspend fun clear() {}
}
