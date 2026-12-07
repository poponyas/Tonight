package com.example.tonight.feature.auth.data.local

import com.example.tonight.feature.auth.data.mapper.toSession
import com.example.tonight.feature.auth.data.mapper.toStoredSession

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import com.example.tonight.feature.auth.domain.model.AuthSession
import com.example.tonight.feature.auth.domain.session.AuthSessionStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import java.time.format.DateTimeParseException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EncryptedAuthSessionStore @Inject constructor(@ApplicationContext context: Context) : AuthSessionStore {
    private val file = AtomicFile(File(context.noBackupFilesDir, "auth-session"))

    override suspend fun read(): AuthSession? = storageOperation {
        val encrypted = readFile() ?: return@storageOperation null
        val key = keyStore().getKey(KEY_ALIAS, null) as? SecretKey
        if (key == null || encrypted.size < 1 + IV_BYTES + TAG_BITS / 8 || encrypted[0] != FILE_VERSION) {
            clearFile()
            return@storageOperation null
        }

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, encrypted, 1, IV_BYTES))
        val plaintext = try {
            cipher.doFinal(encrypted, 1 + IV_BYTES, encrypted.size - 1 - IV_BYTES)
        } catch (_: AEADBadTagException) {
            clearFile()
            return@storageOperation null
        }
        try {
            Json.decodeFromString<StoredSession>(plaintext.decodeToString()).toSession()
        } catch (_: IllegalArgumentException) {
            clearFile()
            null
        } catch (_: DateTimeParseException) {
            clearFile()
            null
        } finally {
            plaintext.fill(0)
        }
    }

    override suspend fun write(session: AuthSession): Unit = storageOperation {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val key = keyStore().getKey(KEY_ALIAS, null) as? SecretKey ?: generateKey()
        cipher.init(Cipher.ENCRYPT_MODE, key)
        if (cipher.iv.size != IV_BYTES) throw IOException("Unexpected session IV size")
        val plaintext = Json.encodeToString(session.toStoredSession()).encodeToByteArray()
        val encrypted = try {
            byteArrayOf(FILE_VERSION) + cipher.iv + cipher.doFinal(plaintext)
        } finally {
            plaintext.fill(0)
        }

        val stream = file.startWrite()
        try {
            stream.write(encrypted)
            // AtomicFile.finishWrite reports sync failures only to logcat.
            stream.fd.sync()
            file.finishWrite(stream)
        } catch (error: IOException) {
            file.failWrite(stream)
            throw error
        }
        if (readFile()?.contentEquals(encrypted) != true) throw IOException("Session write failed")
    }

    override suspend fun clear() = storageOperation { clearFile() }

    private fun readFile(): ByteArray? = try {
        file.readFully()
    } catch (error: FileNotFoundException) {
        if (file.baseFile.exists()) throw error
        null
    }

    private fun clearFile() {
        file.delete()
        if (readFile() != null) throw IOException("Session removal failed")
    }

    private fun keyStore() = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }

    private fun generateKey(): SecretKey =
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE).run {
            init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            generateKey()
        }

    private suspend fun <T> storageOperation(operation: () -> T): T = withContext(Dispatchers.IO) {
        try {
            operation()
        } catch (error: GeneralSecurityException) {
            throw IOException("Session key unavailable", error)
        } catch (error: ProviderException) {
            throw IOException("Session encryption unavailable", error)
        }
    }

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "tonight.auth.session"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
        const val FILE_VERSION: Byte = 1
    }
}
