package dev.sathwiky.zeruel.core.data.security

import android.content.Context
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.SecureRandom

/** Supplies the SQLCipher passphrase for the encrypted database. */
interface DatabaseKeyProvider {
    /** Returns the raw passphrase bytes, generating and persisting one on first use. */
    fun passphrase(): ByteArray
}

/**
 * Production provider: a random 32-byte passphrase persisted in an EncryptedSharedPreferences file
 * whose master key lives in the Android Keystore (hardware-backed where available). The passphrase
 * itself therefore never exists in plaintext on disk.
 */
class KeystoreDatabaseKeyProvider(private val context: Context) : DatabaseKeyProvider {
    override fun passphrase(): ByteArray {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        val prefs = EncryptedSharedPreferences.create(
            context,
            PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
        prefs.getString(KEY, null)?.let { return Base64.decode(it, Base64.NO_WRAP) }
        val fresh = ByteArray(32).also { SecureRandom().nextBytes(it) }
        prefs.edit().putString(KEY, Base64.encodeToString(fresh, Base64.NO_WRAP)).apply()
        return fresh
    }

    private companion object {
        const val PREFS_FILE = "zeruel_db_keys"
        const val KEY = "db_passphrase"
    }
}

/** Test/fallback provider with a fixed in-memory passphrase. Never used in production. */
class InMemoryDatabaseKeyProvider(
    private val key: ByteArray = ByteArray(32) { it.toByte() },
) : DatabaseKeyProvider {
    override fun passphrase(): ByteArray = key
}
