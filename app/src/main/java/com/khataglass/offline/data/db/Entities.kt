package com.khataglass.offline.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PartyType {
    CUSTOMER,
    SUPPLIER
}

enum class TransactionType {
    GAVE, // Debit: you gave money/goods (increases receivable "You will get")
    GOT   // Credit: you received money/goods (decreases receivable / increases payable "You will give")
}

@Entity(
    tableName = "parties",
    indices = [
        Index(value = ["type"]),
        Index(value = ["name"]),
        Index(value = ["updatedAtMillis"])
    ]
)
data class PartyEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val phone: String = "",
    val type: PartyType = PartyType.CUSTOMER,
    val address: String = "",
    val note: String = "",
    val dueDateMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = PartyEntity::class,
            parentColumns = ["id"],
            childColumns = ["partyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["partyId"]),
        Index(value = ["timestampMillis"]),
        Index(value = ["partyId", "timestampMillis"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val partyId: Long,
    val type: TransactionType,
    val amountPaise: Long,
    val note: String = "",
    val receiptFileName: String? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)
