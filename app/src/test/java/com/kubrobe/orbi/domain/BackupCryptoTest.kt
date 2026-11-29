package com.kubrobe.orbi.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupCryptoTest {
    private val password = "correct horse battery".toCharArray()
    // The minimum iteration count keeps the tests fast; the app uses a much higher one.
    private val iterations = 100_000

    @Test
    fun roundTrip() {
        val plain = "my private money data".toByteArray()
        val file = BackupCrypto.encrypt(password, plain, iterations)
        assertTrue(file.size > plain.size)
        assertArrayEquals(plain, BackupCrypto.decrypt(password, file))
    }

    @Test
    fun wrongPasswordIsRejected() {
        val file = BackupCrypto.encrypt(password, byteArrayOf(1, 2, 3), iterations)
        try {
            BackupCrypto.decrypt("wrong password!".toCharArray(), file)
            fail("should not open")
        } catch (e: BackupException) {
            assertEquals(BackupException.Reason.WRONG_PASSWORD_OR_DAMAGED, e.reason)
        }
    }

    @Test
    fun tamperedFileIsRejected() {
        val file = BackupCrypto.encrypt(password, ByteArray(100) { it.toByte() }, iterations)
        file[file.size - 5] = (file[file.size - 5].toInt() xor 1).toByte()
        try {
            BackupCrypto.decrypt(password, file)
            fail("should not open")
        } catch (e: BackupException) {
            assertEquals(BackupException.Reason.WRONG_PASSWORD_OR_DAMAGED, e.reason)
        }
    }

    @Test
    fun otherFilesAreNotBackups() {
        try {
            BackupCrypto.decrypt(password, ByteArray(200) { 7 })
            fail("should not open")
        } catch (e: BackupException) {
            assertEquals(BackupException.Reason.NOT_A_BACKUP, e.reason)
        }
    }

    @Test
    fun shortPasswordIsRefused() {
        try {
            BackupCrypto.encrypt("short".toCharArray(), byteArrayOf(1), iterations)
            fail("should refuse")
        } catch (e: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun csvCellsCannotRunAsFormulas() {
        assertEquals("'=1+1", Csv.cell("=1+1"))
        assertEquals("'-5", Csv.cell("-5"))
        assertEquals("\"a,b\"", Csv.cell("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", Csv.cell("say \"hi\""))
        assertEquals("plain", Csv.cell("plain"))
    }
}
