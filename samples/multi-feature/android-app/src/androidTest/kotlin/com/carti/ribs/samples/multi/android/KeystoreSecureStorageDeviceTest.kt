package com.carti.ribs.samples.multi.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.carti.ribs.samples.multi.securestorage.SecureReadResult
import com.carti.ribs.samples.multi.securestorage.SecureStorageException
import com.carti.ribs.samples.multi.securestorage.SecureWriteResult
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** 실제 Android Keystore로 저장·읽기·삭제, 순서, 손상된 값을 확인한다. */
@RunWith(AndroidJUnit4::class)
class KeystoreSecureStorageDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val storage = KeystoreSecureStorage(context)
    private val prefs = context.getSharedPreferences(KeystoreSecureStorage.PREFS_NAME, android.content.Context.MODE_PRIVATE)

    @Before
    fun setUp() {
        prefs.edit().clear().commit()
    }

    @Test
    fun writeReadOverwriteDelete() = runBlocking {
        assertEquals(SecureReadResult.NotFound, storage.read("k"))
        assertEquals(SecureWriteResult.Done, storage.write("k", "첫 값 🔑"))
        assertEquals(SecureReadResult.Found("첫 값 🔑"), storage.read("k"))
        storage.write("k", "둘째")
        assertEquals(SecureReadResult.Found("둘째"), storage.read("k"))
        assertEquals(SecureWriteResult.Done, storage.delete("k"))
        assertEquals(SecureReadResult.NotFound, storage.read("k"))
        assertEquals(SecureWriteResult.Done, storage.delete("k"))
    }

    @Test
    fun valueOnDiskIsNotPlainText() = runBlocking {
        storage.write("k", "plain-secret")

        val onDisk = prefs.getString("k", null)
        assertNotEquals(null, onDisk)
        assertTrue(onDisk?.contains("plain-secret") == false)
    }

    @Test
    fun callsApplyInTheOrderTheyWereMade() = runBlocking {
        listOf(
            async(start = CoroutineStart.UNDISPATCHED) { storage.write("k", "a") },
            async(start = CoroutineStart.UNDISPATCHED) { storage.delete("k") },
            async(start = CoroutineStart.UNDISPATCHED) { storage.write("k", "c") },
        ).awaitAll()

        assertEquals(SecureReadResult.Found("c"), storage.read("k"))
    }

    @Test
    fun corruptedValueIsTransportError() = runBlocking {
        prefs.edit().putString("k", "not-encrypted").commit()

        val error = runCatching { storage.read("k") }.exceptionOrNull()

        assertTrue(error is SecureStorageException)
    }
}
