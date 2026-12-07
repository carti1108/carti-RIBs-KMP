package com.carti.ribs.samples.multi.auth.infrastructure

import com.carti.ribs.samples.multi.securestorage.SecureReadResult
import com.carti.ribs.samples.multi.securestorage.SecureStorage
import com.carti.ribs.samples.multi.securestorage.SecureStorageException
import com.carti.ribs.samples.multi.securestorage.SecureWriteResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SecureStorageAuthLocalDataSourceTest {
    private val storage = MapSecureStorage()
    private val dataSource = SecureStorageAuthLocalDataSource(storage)

    @Test
    fun writeThenReadUsesSessionKey() = runTest {
        dataSource.writeUserName("kim")

        assertEquals(mapOf(SecureStorageAuthLocalDataSource.USER_NAME_KEY to "kim"), storage.values)
        assertEquals("kim", dataSource.readUserName())
    }

    @Test
    fun clearDeletesSavedName() = runTest {
        dataSource.writeUserName("kim")

        dataSource.clear()

        assertNull(dataSource.readUserName())
    }

    @Test
    fun deniedReadIsNull() = runTest {
        storage.readResult = SecureReadResult.Denied

        assertNull(dataSource.readUserName())
    }

    @Test
    fun storageFailureIsSwallowed() = runTest {
        storage.failure = SecureStorageException("셸 오류")

        assertNull(dataSource.readUserName())
        dataSource.writeUserName("kim")
        dataSource.clear()
    }

    private class MapSecureStorage : SecureStorage {
        val values = mutableMapOf<String, String>()
        var readResult: SecureReadResult? = null
        var failure: SecureStorageException? = null

        override suspend fun read(key: String): SecureReadResult {
            failure?.let { throw it }
            return readResult ?: values[key]?.let(SecureReadResult::Found) ?: SecureReadResult.NotFound
        }

        override suspend fun write(key: String, value: String): SecureWriteResult {
            failure?.let { throw it }
            values[key] = value
            return SecureWriteResult.Done
        }

        override suspend fun delete(key: String): SecureWriteResult {
            failure?.let { throw it }
            values.remove(key)
            return SecureWriteResult.Done
        }
    }
}
