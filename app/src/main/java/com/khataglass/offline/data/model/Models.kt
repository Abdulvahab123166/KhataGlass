package com.khataglass.offline.data.model

import com.khataglass.offline.data.db.PartyEntity
import com.khataglass.offline.data.db.PartyType
import com.khataglass.offline.data.db.TransactionEntity

data class PartyWithBalance(
    val party: PartyEntity,
    val totalGavePaise: Long,
    val totalGotPaise: Long,
    val transactionCount: Int,
    val lastActivityMillis: Long
) {
    /**
     * Exact net balance:
     * > 0 => You will get (Receivable)
     * < 0 => You will give (Payable)
     * == 0 => Settled
     */
    val balancePaise: Long get() = totalGavePaise - totalGotPaise
}

data class TransactionWithBalance(
    val transaction: TransactionEntity,
    val runningBalancePaise: Long
)

data class DashboardSummary(
    val totalReceivablePaise: Long = 0L,
    val totalPayablePaise: Long = 0L,
    val netBalancePaise: Long = 0L,
    val partyCount: Int = 0
)

enum class BalanceFilter {
    ALL,
    YOU_WILL_GET,
    YOU_WILL_GIVE,
    SETTLED
}

enum class SortOrder {
    LATEST,
    HIGHEST_AMOUNT,
    NAME_ASC,
    OLDEST
}

enum class ReportPeriod {
    TODAY,
    THIS_WEEK,
    THIS_MONTH,
    ALL_TIME
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class AppLanguage(val tag: String, val nativeLabel: String) {
    ENGLISH("en", "English"),
    HINDI("hi", "हिन्दी"),
    URDU("ur", "اردو");

    companion object {
        fun fromTag(tag: String?): AppLanguage {
            val lower = tag?.lowercase().orEmpty()
            return when {
                lower.startsWith("hi") -> HINDI
                lower.startsWith("ur") -> URDU
                else -> ENGLISH
            }
        }
    }
}

enum class AutoLockDuration(val millis: Long) {
    IMMEDIATELY(0L),
    ONE_MINUTE(60_000L),
    FIVE_MINUTES(300_000L)
}

data class BackupPreview(
    val createdAtMillis: Long,
    val bookName: String,
    val partyCount: Int,
    val transactionCount: Int,
    val receiptCount: Int,
    val schemaVersion: Int,
    val checksumValid: Boolean
)

data class CashbookEntry(
    val transaction: TransactionEntity,
    val partyName: String,
    val partyType: PartyType
)
