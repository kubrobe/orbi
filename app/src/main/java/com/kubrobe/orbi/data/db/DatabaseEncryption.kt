package com.kubrobe.orbi.data.db

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts the money database at rest (SQLCipher, AES-256).
 *
 * - The database passphrase is 32 random bytes, written as hex.
 * - It is stored only wrapped (AES-GCM) by a key that lives in the Android Keystore and never leaves it,
 *   in a file excluded from backups. Nobody can read the data by copying the files off the phone.
 * - An older plaintext `orbi.db` is converted once on the first start after the update.
 * - Fail closed: if the wrapped key is gone but an encrypted database exists, we stop instead of silently
 *   starting an empty database next to the old one.
 */
internal object DatabaseEncryption {
    private const val KEY_ALIAS = "orbi_db_wrap_key"
    private const val KEY_FILE = "orbi_db.key"
    private const val DB_NAME = "orbi.db"
    private val PLAIN_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.ISO_8859_1)

    @Volatile private var loaded = false

    /** Prepares the database file (converting a plaintext one if needed) and returns the open-helper factory. */
    @Synchronized
    fun factory(context: Context): SupportOpenHelperFactory {
        if (!loaded) {
            System.loadLibrary("sqlcipher")
            loaded = true
        }
        val dbFile = context.getDatabasePath(DB_NAME)
        val passphrase = passphrase(context, createIfMissing = !dbFile.exists() || isPlain(dbFile))
        convertIfPlain(dbFile, passphrase)
        return SupportOpenHelperFactory(passphrase.toByteArray(Charsets.US_ASCII))
    }

    fun isPlain(file: File): Boolean {
        if (!file.exists() || file.length() < PLAIN_HEADER.size) return false
        val head = ByteArray(PLAIN_HEADER.size)
        file.inputStream().use { if (it.read(head) != head.size) return false }
        return isPlainHeader(head)
    }

    fun isPlainHeader(head: ByteArray): Boolean =
        head.size >= PLAIN_HEADER.size && PLAIN_HEADER.indices.all { head[it] == PLAIN_HEADER[it] }

    private fun convertIfPlain(dbFile: File, passphrase: String) {
        val tmp = File(dbFile.path + ".enc")
        // A crash between "delete old" and "rename new" leaves only the encrypted copy: finish the move.
        if (!dbFile.exists() && tmp.exists()) {
            tmp.renameTo(dbFile)
            return
        }
        if (!isPlain(dbFile)) {
            tmp.delete()
            return
        }
        tmp.delete()
        val plain = SQLiteDatabase.openOrCreateDatabase(dbFile.path, "", null, null, null)
        try {
            val version = plain.version
            plain.rawExecSQL("ATTACH DATABASE '${tmp.path.replace("'", "''")}' AS encrypted KEY '$passphrase'")
            plain.rawExecSQL("SELECT sqlcipher_export('encrypted')")
            plain.rawExecSQL("PRAGMA encrypted.user_version = $version")
            plain.rawExecSQL("DETACH DATABASE encrypted")
        } finally {
            plain.close()
        }
        File(dbFile.path + "-wal").delete()
        File(dbFile.path + "-shm").delete()
        File(dbFile.path + "-journal").delete()
        check(dbFile.delete() && tmp.renameTo(dbFile)) { "could not replace the plaintext database" }
    }

    private fun passphrase(context: Context, createIfMissing: Boolean): String {
        val keyFile = File(context.noBackupFilesDir, KEY_FILE)
        val wrapKey = wrapKey()
        if (keyFile.exists()) {
            val blob = keyFile.readBytes()
            check(blob.size > 12 + 16) { "database key file is damaged" }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, wrapKey, GCMParameterSpec(128, blob, 0, 12))
            return String(cipher.doFinal(blob, 12, blob.size - 12), Charsets.US_ASCII)
        }
        check(createIfMissing) { "the database key is missing; refusing to open the encrypted database" }
        val random = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val hex = random.joinToString("") { "%02x".format(it) }
        random.fill(0)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, wrapKey)
        val blob = cipher.iv + cipher.doFinal(hex.toByteArray(Charsets.US_ASCII))
        val tmp = File(keyFile.path + ".tmp")
        tmp.writeBytes(blob)
        check(tmp.renameTo(keyFile)) { "could not save the database key" }
        return hex
    }

    private fun wrapKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }
}
