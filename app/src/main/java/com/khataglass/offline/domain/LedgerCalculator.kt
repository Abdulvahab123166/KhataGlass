package com.khataglass.offline.domain

import com.khataglass.offline.data.db.TransactionEntity
import com.khataglass.offline.data.db.TransactionType
import com.khataglass.offline.data.model.DashboardSummary
import com.khataglass.offline.data.model.PartyWithBalance
import com.khataglass.offline.data.model.TransactionWithBalance

/**
 * Pure deterministic ledger calculation engine.
 *
 * Sign convention (matches traditional Indian Khata books):
 * - YOU GAVE (+amountPaise): increases receivable ("You will get")
 * - YOU GOT  (-amountPaise): reduces receivable / increases payable ("You will give")
 *
 * Net balance:
 * - > 0  -> You will get (Receivable)
 * - < 0  -> You will give (Payable)
 * - == 0 -> Settled
 */
object LedgerCalculator {

    /**
     * Computes exact running balances chronologically (timestamp ASC, id ASC)
     * and returns entries in newest-first order for display.
     */
    fun computeRunningBalances(entries: List<TransactionEntity>): List<TransactionWithBalance> {
        if (entries.isEmpty()) return emptyList()

        val sortedChronological = entries.sortedWith(
            compareBy<TransactionEntity> { it.timestampMillis }
                .thenBy { it.id }
        )

        var running = 0L
        val computed = ArrayList<TransactionWithBalance>(sortedChronological.size)
        for (tx in sortedChronological) {
            running = when (tx.type) {
                TransactionType.GAVE -> MoneyUtils.safeAdd(running, tx.amountPaise)
                TransactionType.GOT -> MoneyUtils.safeAdd(running, -tx.amountPaise)
            }
            computed.add(
                TransactionWithBalance(
                    transaction = tx,
                    runningBalancePaise = running
                )
            )
        }
        return computed.asReversed()
    }

    /**
     * Computes exact running balances in chronological order (oldest first),
     * ideal for printed PDF account statements.
     */
    fun computeChronologicalBalances(entries: List<TransactionEntity>): List<TransactionWithBalance> {
        return computeRunningBalances(entries).asReversed()
    }

    /**
     * Computes aggregate Receivable / Payable totals across a list of parties.
     */
    fun computeSummary(parties: List<PartyWithBalance>): DashboardSummary {
        var receivable = 0L
        var payable = 0L
        for (p in parties) {
            if (p.balancePaise > 0L) {
                receivable = MoneyUtils.safeAdd(receivable, p.balancePaise)
            } else if (p.balancePaise < 0L) {
                payable = MoneyUtils.safeAdd(payable, -p.balancePaise)
            }
        }
        return DashboardSummary(
            totalReceivablePaise = receivable,
            totalPayablePaise = payable,
            netBalancePaise = MoneyUtils.safeAdd(receivable, -payable),
            partyCount = parties.size
        )
    }

    /**
     * Predicts the new net balance if a transaction is added or edited.
     */
    fun previewNewBalance(
        currentNetBalancePaise: Long,
        newType: TransactionType,
        newAmountPaise: Long,
        previousTx: TransactionEntity? = null
    ): Long {
        var adjusted = currentNetBalancePaise
        if (previousTx != null) {
            adjusted = when (previousTx.type) {
                TransactionType.GAVE -> MoneyUtils.safeAdd(adjusted, -previousTx.amountPaise)
                TransactionType.GOT -> MoneyUtils.safeAdd(adjusted, previousTx.amountPaise)
            }
        }
        return when (newType) {
            TransactionType.GAVE -> MoneyUtils.safeAdd(adjusted, newAmountPaise)
            TransactionType.GOT -> MoneyUtils.safeAdd(adjusted, -newAmountPaise)
        }
    }

    /**
     * Returns 1-2 uppercase initials from a party name for frosted circular avatars.
     */
    fun extractInitials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return "?"
        val first = firstGrapheme(parts[0])
        return if (parts.size >= 2) {
            (first + firstGrapheme(parts[1])).uppercase()
        } else {
            first.uppercase()
        }
    }

    private fun firstGrapheme(word: String): String {
        if (word.isEmpty()) return ""
        var i = Character.offsetByCodePoints(word, 0, 1)
        while (i < word.length) {
            val cp = word.codePointAt(i)
            val type = Character.getType(cp)
            if (
                type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.COMBINING_SPACING_MARK.toInt() ||
                type == Character.ENCLOSING_MARK.toInt()
            ) {
                i += Character.charCount(cp)
            } else {
                break
            }
        }
        return word.substring(0, i)
    }
}
