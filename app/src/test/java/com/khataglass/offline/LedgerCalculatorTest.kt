package com.khataglass.offline

import com.khataglass.offline.data.db.PartyEntity
import com.khataglass.offline.data.db.PartyType
import com.khataglass.offline.data.db.TransactionEntity
import com.khataglass.offline.data.db.TransactionType
import com.khataglass.offline.data.model.PartyWithBalance
import com.khataglass.offline.domain.LedgerCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class LedgerCalculatorTest {

    @Test
    fun runningBalancesMatchReferenceScreenshotScenario() {
        // Recreates Amir's ledger from reference screenshot 1:
        // Opening balance before 11 Sep 26 = ₹ 26,059
        // 11 Sep 26: YOU GAVE ₹ 300   -> Bal ₹ 26,359
        // 09 Oct 26: YOU GOT  ₹ 5,000 -> Bal ₹ 21,359
        // 28 Oct 26: YOU GAVE ₹ 5,000 -> Bal ₹ 26,359
        val entries = listOf(
            TransactionEntity(id = 4, partyId = 1, type = TransactionType.GAVE, amountPaise = 500_000L, timestampMillis = 4000L),
            TransactionEntity(id = 2, partyId = 1, type = TransactionType.GAVE, amountPaise = 30_000L, timestampMillis = 2000L),
            TransactionEntity(id = 1, partyId = 1, type = TransactionType.GAVE, amountPaise = 2_605_900L, timestampMillis = 1000L),
            TransactionEntity(id = 3, partyId = 1, type = TransactionType.GOT, amountPaise = 500_000L, timestampMillis = 3000L)
        )

        val newestFirst = LedgerCalculator.computeRunningBalances(entries)
        assertEquals(4, newestFirst.size)
        // 28 Oct (id=4) -> Bal 26,359
        assertEquals(4L, newestFirst[0].transaction.id)
        assertEquals(2_635_900L, newestFirst[0].runningBalancePaise)
        // 09 Oct (id=3) -> Bal 21,359
        assertEquals(3L, newestFirst[1].transaction.id)
        assertEquals(2_135_900L, newestFirst[1].runningBalancePaise)
        // 11 Sep (id=2) -> Bal 26,359
        assertEquals(2L, newestFirst[2].transaction.id)
        assertEquals(2_635_900L, newestFirst[2].runningBalancePaise)
    }

    @Test
    fun summaryTotalsMatchReferenceDashboardScenario() {
        // Recreates reference screenshot 2 totals:
        // You will give: ₹ 40,000 (Nazma 30,000 + Gulshan 10,000)
        // You will get:  ₹ 34,359 (Nadeemulhaque 3,000 + Amir 26,359 + Other 5,000)
        val parties = listOf(
            PartyWithBalance(PartyEntity(id = 1, name = "Nazma Fufi"), 0L, 3_000_000L, 1, 1L),
            PartyWithBalance(PartyEntity(id = 2, name = "Gulshan"), 0L, 1_000_000L, 1, 1L),
            PartyWithBalance(PartyEntity(id = 3, name = "Nadeemulhaque"), 300_000L, 0L, 1, 1L),
            PartyWithBalance(PartyEntity(id = 4, name = "Amir"), 2_635_900L, 0L, 1, 1L),
            PartyWithBalance(PartyEntity(id = 5, name = "Other"), 500_000L, 0L, 1, 1L),
            PartyWithBalance(PartyEntity(id = 6, name = "Salman"), 50_000L, 50_000L, 2, 1L)
        )

        val summary = LedgerCalculator.computeSummary(parties)
        assertEquals(3_435_900L, summary.totalReceivablePaise)
        assertEquals(4_000_000L, summary.totalPayablePaise)
        assertEquals(-564_100L, summary.netBalancePaise)
        assertEquals(6, summary.partyCount)
    }

    @Test
    fun previewNewBalanceHandlesAddAndEdit() {
        // Adding YOU GAVE 500 to balance 1000 -> 1500
        assertEquals(
            150_000L,
            LedgerCalculator.previewNewBalance(100_000L, TransactionType.GAVE, 50_000L)
        )
        // Editing an existing YOU GAVE 500 -> YOU GOT 300 on current balance 1000 -> (1000 - 500) - 300 = 200
        val existing = TransactionEntity(id = 1, partyId = 1, type = TransactionType.GAVE, amountPaise = 50_000L)
        assertEquals(
            20_000L,
            LedgerCalculator.previewNewBalance(100_000L, TransactionType.GOT, 30_000L, existing)
        )
    }

    @Test
    fun extractsInitialsSafelyForEnglishHindiAndUrdu() {
        assertEquals("ZB", LedgerCalculator.extractInitials("Zubair Bhai Kuwait"))
        assertEquals("A", LedgerCalculator.extractInitials("Amir"))
        assertEquals("रा", LedgerCalculator.extractInitials("राम"))
        assertEquals("عخ", LedgerCalculator.extractInitials("علی خان"))
        assertEquals("?", LedgerCalculator.extractInitials("   "))
    }
}
