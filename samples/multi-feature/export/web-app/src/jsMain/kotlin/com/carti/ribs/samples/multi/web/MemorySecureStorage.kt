package com.carti.ribs.samples.multi.web

import com.carti.ribs.samples.multi.securestorage.SecureReadResult
import com.carti.ribs.samples.multi.securestorage.SecureStorage
import com.carti.ribs.samples.multi.securestorage.SecureWriteResult

/**
 * 웹 셸의 보안 저장소 셸 기능(ADR-0017). 브라우저에는 앱 코드가 읽을 수 없는 비밀 저장소가 없어 메모리에만 둔다.
 * 페이지를 새로 고치면 사라지므로 다시 로그인한다.
 */
// shortcut: 새로 고침 뒤 유지가 필요하면 IndexedDB에 Web Crypto 비추출 키로 암호화해 둔다.
internal class MemorySecureStorage : SecureStorage {
    private val values = mutableMapOf<String, String>()

    override suspend fun read(key: String): SecureReadResult =
        values[key]?.let { SecureReadResult.Found(it) } ?: SecureReadResult.NotFound

    override suspend fun write(key: String, value: String): SecureWriteResult {
        values[key] = value
        return SecureWriteResult.Done
    }

    override suspend fun delete(key: String): SecureWriteResult {
        values.remove(key)
        return SecureWriteResult.Done
    }
}
