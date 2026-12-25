package com.khataglass.offline

import com.khataglass.offline.data.db.PartyEntity
import com.khataglass.offline.data.db.PartyType
import com.khataglass.offline.data.db.TransactionEntity
import com.khataglass.offline.data.db.TransactionType
import com.khataglass.offline.data.repository.BackupSerializer
import com.khataglass.offline.data.repository.ReceiptStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BackupSerializerTest {

    @Test
    fun roundTripsPartiesTransactionsAndChecksum() {
        val parties = listOf(
            PartyEntity(id = 1, name = "Amir", phone = "9876543210", type = PartyType.CUSTOMER, note = "Friend"),
            PartyEntity(id = 2, name = "Sharma Traders", type = PartyType.SUPPLIER, dueDateMillis = 1790000000000L)
        )
        val txs = listOf(
            TransactionEntity(
                id = 10,
                partyId = 1,
                type = TransactionType.GAVE,
                amountPaise = 2_635_900L,
                note = "for hospital discharge",
                receiptFileName = "rcpt_1234.jpg",
                timestampMillis = 1790000001000L
            ),
            // Orphan partyId should be filtered out on restore
            TransactionEntity(
                id = 11,
                partyId = 999,
                type = TransactionType.GOT,
                amountPaise = 50_000L
            )
        )

        val json = BackupSerializer.serializeData(
            BackupSerializer.Payload(parties = parties, transactions = txs, bookName = "ادھار لین دین")
        )
        val hash = BackupSerializer.sha256Hex(json.toByteArray(Charsets.UTF_8))

        val restored = BackupSerializer.deserializeData(json)
        assertEquals("ادھار لین دین", restored.bookName)
        assertEquals(2, restored.parties.size)
        assertEquals(1, restored.transactions.size) // orphan excluded
        assertEquals(2_635_900L, restored.transactions[0].amountPaise)
        assertEquals("rcpt_1234.jpg", restored.transactions[0].receiptFileName)

        // Checksum matches identically
        val hash2 = BackupSerializer.sha256Hex(json.toByteArray(Charsets.UTF_8))
        assertEquals(hash, hash2)
    }

    @Test
    fun sanitizesZipSlipReceiptFileNames() {
        assertNull(ReceiptStorage.sanitizeFileName(".."))
        assertNull(ReceiptStorage.sanitizeFileName("../secret.db"))
        assertNull(ReceiptStorage.sanitizeFileName("a..b.jpg"))
        assertNull(ReceiptStorage.sanitizeFileName("bad name;rm.jpg"))
        assertNotNull(ReceiptStorage.sanitizeFileName("rcpt_179000_abcd1234.jpg"))
        assertEquals("rcpt_1.jpg", ReceiptStorage.sanitizeFileName("receipts/rcpt_1.jpg"))
    }
}
