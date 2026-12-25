package com.khataglass.offline.data.repository

import androidx.room.withTransaction
import com.khataglass.offline.data.db.KhataDatabase
import com.khataglass.offline.data.db.PartyEntity
import com.khataglass.offline.data.db.PartyType
import com.khataglass.offline.data.db.TransactionEntity
import com.khataglass.offline.data.db.TransactionType
import com.khataglass.offline.data.model.CashbookEntry
import com.khataglass.offline.data.model.PartyWithBalance
import com.khataglass.offline.data.model.TransactionWithBalance
import com.khataglass.offline.domain.LedgerCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class KhataRepository(
    private val database: KhataDatabase,
    private val receiptStorage: ReceiptStorage
) {
    private val partyDao = database.partyDao()
    private val txDao = database.transactionDao()

    fun observePartiesWithBalance(): Flow<List<PartyWithBalance>> {
        return partyDao.observeAllWithTotals().map { rows ->
            rows.map {
                PartyWithBalance(
                    party = it.party,
                    totalGavePaise = it.totalGavePaise,
                    totalGotPaise = it.totalGotPaise,
                    transactionCount = it.transactionCount,
                    lastActivityMillis = it.lastActivityMillis
                )
            }
        }
    }

    suspend fun getPartiesWithBalanceOnce(): List<PartyWithBalance> = withContext(Dispatchers.IO) {
        partyDao.getAllWithTotalsOnce().map {
            PartyWithBalance(
                party = it.party,
                totalGavePaise = it.totalGavePaise,
                totalGotPaise = it.totalGotPaise,
                transactionCount = it.transactionCount,
                lastActivityMillis = it.lastActivityMillis
            )
        }
    }

    fun observeParty(partyId: Long): Flow<PartyEntity?> = partyDao.observeById(partyId)

    suspend fun getParty(partyId: Long): PartyEntity? = withContext(Dispatchers.IO) {
        partyDao.getById(partyId)
    }

    fun observeLedger(partyId: Long): Flow<List<TransactionWithBalance>> {
        return txDao.observeByParty(partyId).map { list ->
            LedgerCalculator.computeRunningBalances(list)
        }
    }

    suspend fun getLedgerOnce(partyId: Long, chronological: Boolean = true): List<TransactionWithBalance> =
        withContext(Dispatchers.IO) {
            val list = txDao.getByPartyOnce(partyId)
            if (chronological) {
                LedgerCalculator.computeChronologicalBalances(list)
            } else {
                LedgerCalculator.computeRunningBalances(list)
            }
        }

    fun observeCashbookSince(fromMillis: Long): Flow<List<CashbookEntry>> {
        return txDao.observeAllWithPartySince(fromMillis).map { list ->
            list.map { CashbookEntry(it.transaction, it.partyName, it.partyType) }
        }
    }

    suspend fun getCashbookSinceOnce(fromMillis: Long): List<CashbookEntry> =
        withContext(Dispatchers.IO) {
            txDao.getAllWithPartySinceOnce(fromMillis).map {
                CashbookEntry(it.transaction, it.partyName, it.partyType)
            }
        }

    suspend fun saveParty(
        id: Long = 0L,
        name: String,
        phone: String,
        type: PartyType,
        address: String,
        note: String,
        dueDateMillis: Long?
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (id == 0L) {
            partyDao.insert(
                PartyEntity(
                    name = name.trim(),
                    phone = phone.trim(),
                    type = type,
                    address = address.trim(),
                    note = note.trim(),
                    dueDateMillis = dueDateMillis,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
        } else {
            val existing = partyDao.getById(id)
            val entity = PartyEntity(
                id = id,
                name = name.trim(),
                phone = phone.trim(),
                type = type,
                address = address.trim(),
                note = note.trim(),
                dueDateMillis = dueDateMillis,
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
            partyDao.update(entity)
            id
        }
    }

    suspend fun updatePartyDueDate(partyId: Long, dueDateMillis: Long?) = withContext(Dispatchers.IO) {
        partyDao.updateDueDate(partyId, dueDateMillis, System.currentTimeMillis())
    }

    suspend fun deleteParty(partyId: Long) = withContext(Dispatchers.IO) {
        val receiptFiles = txDao.getReceiptFilesForParty(partyId)
        partyDao.deleteById(partyId)
        receiptFiles.forEach { receiptStorage.deleteReceipt(it) }
    }

    suspend fun getTransaction(id: Long): TransactionEntity? = withContext(Dispatchers.IO) {
        txDao.getById(id)
    }

    suspend fun saveTransaction(
        id: Long = 0L,
        partyId: Long,
        type: TransactionType,
        amountPaise: Long,
        note: String,
        receiptFileName: String?,
        timestampMillis: Long
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        var oldReceiptToRemove: String? = null
        val savedId = database.withTransaction {
            if (id == 0L) {
                val txId = txDao.insert(
                    TransactionEntity(
                        partyId = partyId,
                        type = type,
                        amountPaise = amountPaise,
                        note = note.trim(),
                        receiptFileName = receiptFileName,
                        timestampMillis = timestampMillis,
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                )
                partyDao.touchUpdatedAt(partyId, now)
                txId
            } else {
                val existing = txDao.getById(id)
                if (existing?.receiptFileName != null && existing.receiptFileName != receiptFileName) {
                    oldReceiptToRemove = existing.receiptFileName
                }
                txDao.update(
                    TransactionEntity(
                        id = id,
                        partyId = partyId,
                        type = type,
                        amountPaise = amountPaise,
                        note = note.trim(),
                        receiptFileName = receiptFileName,
                        timestampMillis = timestampMillis,
                        createdAtMillis = existing?.createdAtMillis ?: now,
                        updatedAtMillis = now
                    )
                )
                partyDao.touchUpdatedAt(partyId, now)
                id
            }
        }
        oldReceiptToRemove?.let { receiptStorage.deleteReceipt(it) }
        savedId
    }

    suspend fun deleteTransaction(transactionId: Long) = withContext(Dispatchers.IO) {
        var receiptFile: String? = null
        database.withTransaction {
            val existing = txDao.getById(transactionId) ?: return@withTransaction
            receiptFile = existing.receiptFileName
            txDao.deleteById(transactionId)
            partyDao.touchUpdatedAt(existing.partyId, System.currentTimeMillis())
        }
        receiptFile?.let { receiptStorage.deleteReceipt(it) }
    }

    suspend fun getAllPartiesOnce(): List<PartyEntity> = withContext(Dispatchers.IO) {
        partyDao.getAllOnce()
    }

    suspend fun getAllTransactionsOnce(): List<TransactionEntity> = withContext(Dispatchers.IO) {
        txDao.getAllOnce()
    }

    suspend fun getAllReferencedReceipts(): Set<String> = withContext(Dispatchers.IO) {
        txDao.getAllReceiptFiles().toSet()
    }

    /**
     * Atomically replaces all parties and transactions from a validated backup.
     */
    suspend fun replaceAllData(
        parties: List<PartyEntity>,
        transactions: List<TransactionEntity>
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            txDao.deleteAll()
            partyDao.deleteAll()
            if (parties.isNotEmpty()) {
                partyDao.insertAll(parties)
            }
            if (transactions.isNotEmpty()) {
                txDao.insertAll(transactions)
            }
        }
    }
}
