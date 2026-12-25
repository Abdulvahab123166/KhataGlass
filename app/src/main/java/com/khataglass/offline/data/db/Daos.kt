package com.khataglass.offline.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Projection joining each party with its exact SQL-aggregated totals and latest activity timestamp.
 */
data class PartyAggregateTuple(
    @Embedded val party: PartyEntity,
    @ColumnInfo(name = "totalGavePaise") val totalGavePaise: Long,
    @ColumnInfo(name = "totalGotPaise") val totalGotPaise: Long,
    @ColumnInfo(name = "transactionCount") val transactionCount: Int,
    @ColumnInfo(name = "lastActivityMillis") val lastActivityMillis: Long
)

/**
 * Projection for cashbook/report entries including owning party details.
 */
data class TransactionWithPartyTuple(
    @Embedded val transaction: TransactionEntity,
    @ColumnInfo(name = "partyName") val partyName: String,
    @ColumnInfo(name = "partyType") val partyType: PartyType
)

@Dao
interface PartyDao {

    @Query(
        """
        SELECT 
            p.*,
            COALESCE(SUM(CASE WHEN t.type = 'GAVE' THEN t.amountPaise ELSE 0 END), 0) AS totalGavePaise,
            COALESCE(SUM(CASE WHEN t.type = 'GOT' THEN t.amountPaise ELSE 0 END), 0) AS totalGotPaise,
            COUNT(t.id) AS transactionCount,
            COALESCE(MAX(t.timestampMillis), p.updatedAtMillis) AS lastActivityMillis
        FROM parties p
        LEFT JOIN transactions t ON t.partyId = p.id
        GROUP BY p.id
        ORDER BY lastActivityMillis DESC, p.id DESC
        """
    )
    fun observeAllWithTotals(): Flow<List<PartyAggregateTuple>>

    @Query(
        """
        SELECT 
            p.*,
            COALESCE(SUM(CASE WHEN t.type = 'GAVE' THEN t.amountPaise ELSE 0 END), 0) AS totalGavePaise,
            COALESCE(SUM(CASE WHEN t.type = 'GOT' THEN t.amountPaise ELSE 0 END), 0) AS totalGotPaise,
            COUNT(t.id) AS transactionCount,
            COALESCE(MAX(t.timestampMillis), p.updatedAtMillis) AS lastActivityMillis
        FROM parties p
        LEFT JOIN transactions t ON t.partyId = p.id
        GROUP BY p.id
        ORDER BY lastActivityMillis DESC, p.id DESC
        """
    )
    suspend fun getAllWithTotalsOnce(): List<PartyAggregateTuple>

    @Query("SELECT * FROM parties WHERE id = :partyId")
    fun observeById(partyId: Long): Flow<PartyEntity?>

    @Query("SELECT * FROM parties WHERE id = :partyId")
    suspend fun getById(partyId: Long): PartyEntity?

    @Query("SELECT * FROM parties ORDER BY id ASC")
    suspend fun getAllOnce(): List<PartyEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(party: PartyEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(parties: List<PartyEntity>)

    @Update
    suspend fun update(party: PartyEntity)

    @Query("UPDATE parties SET dueDateMillis = :dueDateMillis, updatedAtMillis = :updatedAtMillis WHERE id = :partyId")
    suspend fun updateDueDate(partyId: Long, dueDateMillis: Long?, updatedAtMillis: Long)

    @Query("UPDATE parties SET updatedAtMillis = :updatedAtMillis WHERE id = :partyId")
    suspend fun touchUpdatedAt(partyId: Long, updatedAtMillis: Long)

    @Query("DELETE FROM parties WHERE id = :partyId")
    suspend fun deleteById(partyId: Long)

    @Query("DELETE FROM parties")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {

    @Query("SELECT * FROM transactions WHERE partyId = :partyId ORDER BY timestampMillis ASC, id ASC")
    fun observeByParty(partyId: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE partyId = :partyId ORDER BY timestampMillis ASC, id ASC")
    suspend fun getByPartyOnce(partyId: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT receiptFileName FROM transactions WHERE partyId = :partyId AND receiptFileName IS NOT NULL")
    suspend fun getReceiptFilesForParty(partyId: Long): List<String>

    @Query("SELECT receiptFileName FROM transactions WHERE receiptFileName IS NOT NULL")
    suspend fun getAllReceiptFiles(): List<String>

    @Query("SELECT * FROM transactions ORDER BY timestampMillis ASC, id ASC")
    suspend fun getAllOnce(): List<TransactionEntity>

    @Query(
        """
        SELECT t.*, p.name AS partyName, p.type AS partyType
        FROM transactions t
        INNER JOIN parties p ON p.id = t.partyId
        WHERE t.timestampMillis >= :fromMillis
        ORDER BY t.timestampMillis DESC, t.id DESC
        """
    )
    fun observeAllWithPartySince(fromMillis: Long): Flow<List<TransactionWithPartyTuple>>

    @Query(
        """
        SELECT t.*, p.name AS partyName, p.type AS partyType
        FROM transactions t
        INNER JOIN parties p ON p.id = t.partyId
        WHERE t.timestampMillis >= :fromMillis
        ORDER BY t.timestampMillis DESC, t.id DESC
        """
    )
    suspend fun getAllWithPartySinceOnce(fromMillis: Long): List<TransactionWithPartyTuple>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}
