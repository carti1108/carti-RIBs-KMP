package com.carti.ribs.samples.multi.android

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.carti.ribs.samples.multi.securestorage.SecureReadResult
import com.carti.ribs.samples.multi.securestorage.SecureStorage
import com.carti.ribs.samples.multi.securestorage.SecureStorageException
import com.carti.ribs.samples.multi.securestorage.SecureWriteResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android 셸의 보안 저장소 셸 기능(ADR-0017). Android Keystore의 AES 키로 값을 암호화해 SharedPreferences에 둔다.
 * Keystore와 디스크 접근은 메인 스레드를 막지 않도록 IO 스레드에서 한 번에 하나씩, 받은 순서대로 돌린다.
 */
class KeystoreSecureStorage(context: Context) : SecureStorage {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override suspend fun read(key: String): SecureReadResult = onStorageThread {
        val stored = prefs.getString(key, null) ?: return@onStorageThread SecureReadResult.NotFound
        SecureReadResult.Found(decrypt(stored))
    }

    override suspend fun write(key: String, value: String): SecureWriteResult = onStorageThread {
        check(prefs.edit().putString(key, encrypt(value)).commit()) { "SharedPreferences commit failed" }
        SecureWriteResult.Done
    }

    override suspend fun delete(key: String): SecureWriteResult = onStorageThread {
        check(prefs.edit().remove(key).commit()) { "SharedPreferences commit failed" }
        SecureWriteResult.Done
    }

    // 플랫폼 예외는 설명 문자열만 남긴 전송 오류로 바꾼다. 취소는 withContext가 그대로 올린다.
    private suspend fun <T> onStorageThread(block: () -> T): T = withContext(storageDispatcher) {
        try {
            block()
        } catch (e: GeneralSecurityException) {
            throw SecureStorageException("${e::class.simpleName}: ${e.message}")
        } catch (e: IllegalStateException) {
            throw SecureStorageException(e.message ?: "IllegalStateException")
        } catch (e: IllegalArgumentException) {
            throw SecureStorageException("Stored value is corrupted: ${e.message}")
        }
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, secretKey()) }
        val encrypted = cipher.doFinal(value.encodeToByteArray())
        return encode(cipher.iv) + SEPARATOR + encode(encrypted)
    }

    private fun decrypt(stored: String): String {
        val parts = stored.split(SEPARATOR)
        require(parts.size == 2) { "expected iv and ciphertext" }
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, decode(parts[0])))
        }
        return cipher.doFinal(decode(parts[1])).decodeToString()
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_BITS)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE).run {
            init(spec)
            generateKey()
        }
    }

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(text: String): ByteArray = Base64.decode(text, Base64.NO_WRAP)

    companion object {
        const val PREFS_NAME: String = "secure-storage"
        private const val KEY_ALIAS = "carti.ribs.samples.secure-storage"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val KEY_BITS = 256
        private const val SEPARATOR = ":"

        /** 한 번에 하나씩 받은 순서대로 돌리는 IO 디스패처. 앱 전체에서 하나다. */
        private val storageDispatcher = Dispatchers.IO.limitedParallelism(1)
    }
}
