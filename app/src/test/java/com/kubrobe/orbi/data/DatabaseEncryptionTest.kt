package com.kubrobe.orbi.data

import com.kubrobe.orbi.data.db.DatabaseEncryption
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DatabaseEncryptionTest {
    @Test fun plainSqliteHeaderIsRecognised() {
        val head = "SQLite format 3\u0000".toByteArray(Charsets.ISO_8859_1) + ByteArray(8)
        assertTrue(DatabaseEncryption.isPlainHeader(head))
    }

    @Test fun encryptedOrShortDataIsNotPlain() {
        assertFalse(DatabaseEncryption.isPlainHeader(ByteArray(32) { (it * 7 + 3).toByte() }))
        assertFalse(DatabaseEncryption.isPlainHeader(ByteArray(4)))
    }
}
