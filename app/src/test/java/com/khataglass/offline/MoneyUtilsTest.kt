package com.khataglass.offline

import com.khataglass.offline.domain.MoneyUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyUtilsTest {

    @Test
    fun formatsIndianNumberingAccurately() {
        assertEquals("₹ 0", MoneyUtils.formatRupees(0L))
        assertEquals("₹ 500", MoneyUtils.formatRupees(50_000L))
        assertEquals("₹ 1,000", MoneyUtils.formatRupees(100_000L))
        assertEquals("₹ 26,359", MoneyUtils.formatRupees(2_635_900L))
        assertEquals("₹ 1,00,000", MoneyUtils.formatRupees(10_000_000L))
        assertEquals("₹ 12,34,567.50", MoneyUtils.formatRupees(123_456_750L))
        assertEquals("₹ 9,87,65,432.05", MoneyUtils.formatRupees(9_876_543_205L))
        assertEquals("₹ 40,000.00", MoneyUtils.formatRupees(4_000_000L, trimZeroPaise = false))
        assertEquals("-₹ 300", MoneyUtils.formatRupees(-30_000L, showNegativeSign = true))
        assertEquals("+₹ 300", MoneyUtils.formatRupees(30_000L, showPlusSign = true))
    }

    @Test
    fun parsesExactPaiseWithoutFloatingPointError() {
        // Classic IEEE-754 float trap: 0.1 + 0.2 == 0.30000000000000004
        assertEquals(30L, MoneyUtils.parsePaise("0.1+0.2"))
        assertEquals(75_050L, MoneyUtils.parsePaise("500+250.50"))
        assertEquals(2_635_900L, MoneyUtils.parsePaise("₹ 26,359"))
        assertEquals(10_000_050L, MoneyUtils.parsePaise("1,00,000.5"))
        assertEquals(500L, MoneyUtils.parsePaise("5"))
        assertEquals(1L, MoneyUtils.parsePaise("0.01"))
    }

    @Test
    fun rejectsInvalidOrOverflowAmounts() {
        assertNull(MoneyUtils.parsePaise(""))
        assertNull(MoneyUtils.parsePaise("0"))
        assertNull(MoneyUtils.parsePaise("0.00"))
        assertNull(MoneyUtils.parsePaise("-50"))
        assertNull(MoneyUtils.parsePaise("10.123")) // > 2 decimals
        assertNull(MoneyUtils.parsePaise("abc"))
        assertNull(MoneyUtils.parsePaise("100+"))
        assertNull(MoneyUtils.parsePaise("999999999999999999")) // overflow
    }

    @Test
    fun editableStringRoundTripsCleanly() {
        assertEquals("26359", MoneyUtils.toEditableString(2_635_900L))
        assertEquals("250.50", MoneyUtils.toEditableString(25_050L))
        assertEquals("0.05", MoneyUtils.toEditableString(5L))
    }

    @Test
    fun safeAddClampsOnOverflow() {
        assertEquals(Long.MAX_VALUE, MoneyUtils.safeAdd(Long.MAX_VALUE, 100L))
        assertEquals(Long.MIN_VALUE, MoneyUtils.safeAdd(Long.MIN_VALUE, -100L))
    }
}
