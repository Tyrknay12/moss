package dev.tyrknay.moss.core.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.tyrknay.moss.core.model.AuthMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class StoredCredentials(
    val serverUrl: String,
    val username: String,
    val secret: String,
    val authMode: AuthMode,
    val apiVersion: String? = null,
    val serverVersion: String? = null,
    val serverType: String? = null,
    val openSubsonic: Boolean = false,
    val extensions: List<String> = emptyList(),
    val serverInfoFetchedAt: Long = 0L,
)

interface CredentialStore {
    suspend fun save(credentials: StoredCredentials)
    suspend fun load(): StoredCredentials?
    suspend fun clear()
}

private val Context.credentialsDataStore: DataStore<Preferences> by preferencesDataStore("moss_credentials")

/**
 * Credentials are encrypted with an AES-GCM key held by the Android Keystore and
 * only the ciphertext is persisted. The plaintext secret never touches disk or logs.
 */
@Singleton
class EncryptedCredentialStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : CredentialStore {

    private val json = Json { ignoreUnknownKeys = true }
    private val dataStore = context.credentialsDataStore
    private val key by lazy { getOrCreateKey() }

    override suspend fun save(credentials: StoredCredentials) {
        val plaintext = json.encodeToString(StoredCredentials.serializer(), credentials)
        val encrypted = withContext(Dispatchers.IO) { encrypt(plaintext) }
        dataStore.edit { prefs -> prefs[KEY_BLOB] = encrypted }
    }

    override suspend fun load(): StoredCredentials? {
        val blob = dataStore.data.first()[KEY_BLOB] ?: return null
        return try {
            val plaintext = withContext(Dispatchers.IO) { decrypt(blob) }
            json.decodeFromString(StoredCredentials.serializer(), plaintext)
        } catch (e: Exception) {
            Timber.w(e, "Stored credentials cannot be decrypted; clearing")
            clear()
            null
        }
    }

    override suspend fun clear() {
        dataStore.edit { prefs -> prefs.remove(KEY_BLOB) }
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = cipher.iv + encrypted
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(blob: String): String {
        val combined = Base64.decode(blob, Base64.NO_WRAP)
        val iv = combined.copyOfRange(0, IV_SIZE)
        val encrypted = combined.copyOfRange(IV_SIZE, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "moss_credentials_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_BITS = 128
        val KEY_BLOB = stringPreferencesKey("credentials_blob")
    }
}
