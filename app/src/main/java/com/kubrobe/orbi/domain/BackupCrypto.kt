package com.kubrobe.orbi.domain

import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class BackupException(val reason: Reason) : Exception(reason.name) {
    enum class Reason { NOT_A_BACKUP, WRONG_PASSWORD_OR_DAMAGED, TOO_NEW, TOO_BIG, INVALID_CONTENT }
}

/**
 * Password-encrypted backup container, pure JVM so it can be unit-tested.
 *
 * File layout: "ORBI1" | iterations (4 bytes) | salt (16) | iv (12) | AES-256-GCM ciphertext + tag.
 * The key comes from the password with PBKDF2-HMAC-SHA256. The header is authenticated too (GCM
 * additional data), so changing the iteration count or salt makes the file fail to open.
 */
object BackupCrypto {
    private val MAGIC = "ORBI1".toByteArray(Charsets.US_ASCII)
    const val ITERATIONS = 210_000
    const val MIN_PASSWORD_LENGTH = 8
    /** What a restore will accept after decrypting, so a crafted file can't fill the phone's memory. */
    const val MAX_PLAIN_BYTES = 64 * 1024 * 1024
    private const val MIN_ITERATIONS = 100_000
    private const val MAX_ITERATIONS = 2_000_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val HEADER_BYTES = 5 + 4 + SALT_BYTES

    fun encrypt(password: CharArray, plain: ByteArray, iterations: Int = ITERATIONS, random: SecureRandom = SecureRandom()): ByteArray {
        require(password.size >= MIN_PASSWORD_LENGTH) { "password too short" }
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS)
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val header = ByteBuffer.allocate(HEADER_BYTES).put(MAGIC).putInt(iterations).put(salt).array()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt, iterations), GCMParameterSpec(128, iv))
        cipher.updateAAD(header)
        return header + iv + cipher.doFinal(plain)
    }

    fun decrypt(password: CharArray, file: ByteArray): ByteArray {
        if (file.size < HEADER_BYTES + IV_BYTES + 16 || !file.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            throw BackupException(BackupException.Reason.NOT_A_BACKUP)
        }
        val buffer = ByteBuffer.wrap(file)
        buffer.position(MAGIC.size)
        val iterations = buffer.int
        if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) throw BackupException(BackupException.Reason.NOT_A_BACKUP)
        val salt = ByteArray(SALT_BYTES).also(buffer::get)
        val iv = ByteArray(IV_BYTES).also(buffer::get)
        if (file.size - buffer.position() > MAX_PLAIN_BYTES + 16) throw BackupException(BackupException.Reason.TOO_BIG)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(password, salt, iterations), GCMParameterSpec(128, iv))
            cipher.updateAAD(file, 0, HEADER_BYTES)
            cipher.doFinal(file, buffer.position(), file.size - buffer.position())
        } catch (e: GeneralSecurityException) {
            // Wrong password and a damaged or tampered file look the same on purpose.
            throw BackupException(BackupException.Reason.WRONG_PASSWORD_OR_DAMAGED)
        }
    }

    private fun key(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        try {
            val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(raw, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}

/** CSV cells for spreadsheets. Cells that start with = + - @ would run as formulas in Excel, so they get a leading apostrophe. */
object Csv {
    fun cell(value: String): String {
        val safe = if (value.isNotEmpty() && value[0] in "=+-@\t\r") "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    fun row(cells: List<String>): String = cells.joinToString(",") { cell(it) }
}
