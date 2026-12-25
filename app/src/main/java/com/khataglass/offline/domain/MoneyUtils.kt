package com.khataglass.offline.domain

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/**
 * Exact Indian Rupee money utilities using integer paise (1 ₹ = 100 paise).
 * Zero floating-point arithmetic is used anywhere in calculations or formatting.
 */
object MoneyUtils {
    /** Maximum single transaction or input value: ₹ 99,99,99,99,999.99 */
    const val MAX_AMOUNT_PAISE: Long = 99_999_999_999_99L

    /**
     * Formats paise into Indian numbering format (e.g. 123456750 -> "₹ 12,34,567.50").
     */
    fun formatRupees(
        paise: Long,
        showSymbol: Boolean = true,
        showPlusSign: Boolean = false,
        showNegativeSign: Boolean = false,
        trimZeroPaise: Boolean = true
    ): String {
        val isNegative = paise < 0L
        val absBig = if (paise == Long.MIN_VALUE) {
            BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.ONE)
        } else {
            BigInteger.valueOf(if (isNegative) -paise else paise)
        }

        val hundred = BigInteger.valueOf(100L)
        val rupees = absBig.divide(hundred).toString()
        val remPaise = absBig.remainder(hundred).toInt()

        val grouped = formatIndianGrouping(rupees)
        val decimals = if (trimZeroPaise && remPaise == 0) {
            ""
        } else {
            ".${remPaise.toString().padStart(2, '0')}"
        }

        val sign = when {
            isNegative && showNegativeSign -> "-"
            !isNegative && paise > 0L && showPlusSign -> "+"
            else -> ""
        }
        val symbol = if (showSymbol) "₹ " else ""
        return "$sign$symbol$grouped$decimals"
    }

    /**
     * Formats a non-negative integer string using Indian Lakh/Crore grouping:
     * 123 -> 123
     * 1234 -> 1,234
     * 123456 -> 1,23,456
     * 12345678 -> 1,23,45,678
     */
    fun formatIndianGrouping(digitsOnly: String): String {
        val clean = digitsOnly.trimStart('0').ifEmpty { "0" }
        if (clean.length <= 3) return clean

        val lastThree = clean.substring(clean.length - 3)
        var rest = clean.substring(0, clean.length - 3)
        val sb = StringBuilder()

        while (rest.length > 2) {
            sb.insert(0, ",${rest.substring(rest.length - 2)}")
            rest = rest.substring(0, rest.length - 2)
        }
        if (rest.isNotEmpty()) {
            sb.insert(0, rest)
        }
        sb.append(',')
        sb.append(lastThree)
        return sb.toString()
    }

    /**
     * Parses user-entered rupee string into exact paise.
     * Supports:
     * - Commas, spaces, and ₹ prefix
     * - Up to 2 decimal places (e.g. "250.5", "250.50")
     * - Simple '+' expressions for quick billing (e.g. "500+250.50" -> 75050L)
     *
     * Returns null if invalid, <= 0, or exceeds [MAX_AMOUNT_PAISE].
     */
    fun parsePaise(rawInput: String): Long? {
        val cleaned = rawInput
            .replace("₹", "")
            .replace(",", "")
            .replace(" ", "")
            .replace("\u00A0", "")
            .trim()
        if (cleaned.isEmpty()) return null

        val parts = cleaned.split("+")
        if (parts.isEmpty() || parts.any { it.isEmpty() }) return null

        var total = BigInteger.ZERO
        val maxBig = BigInteger.valueOf(MAX_AMOUNT_PAISE)
        val hundred = BigDecimal.valueOf(100L)

        for (part in parts) {
            if (!AMOUNT_PART_REGEX.matches(part)) return null
            val decimal = try {
                BigDecimal(part)
            } catch (_: NumberFormatException) {
                return null
            }
            if (decimal < BigDecimal.ZERO) return null
            val paise = try {
                decimal.multiply(hundred).setScale(0, RoundingMode.UNNECESSARY).toBigIntegerExact()
            } catch (_: ArithmeticException) {
                return null
            }
            total = total.add(paise)
            if (total > maxBig) return null
        }

        if (total <= BigInteger.ZERO) return null
        return total.toLong()
    }

    /**
     * Evaluates a live rupee expression preview (returns 0L if empty/invalid).
     */
    fun previewPaise(rawInput: String): Long? {
        val cleaned = rawInput
            .replace("₹", "")
            .replace(",", "")
            .replace(" ", "")
            .trim()
        if (!cleaned.contains("+")) return null
        return parsePaise(cleaned.trimEnd('+'))
    }

    /**
     * Converts paise to an editable input string (without grouping commas or symbol).
     */
    fun toEditableString(paise: Long): String {
        val abs = kotlin.math.abs(paise)
        val rupees = abs / 100L
        val rem = (abs % 100L).toInt()
        return if (rem == 0) {
            rupees.toString()
        } else {
            "$rupees.${rem.toString().padStart(2, '0')}"
        }
    }

    /**
     * Safe checked addition for two Long paise values, avoiding silent overflow.
     */
    fun safeAdd(a: Long, b: Long): Long {
        val r = a + b
        if (((a xor r) and (b xor r)) < 0L) {
            return if (a >= 0L) Long.MAX_VALUE else Long.MIN_VALUE
        }
        return r
    }

    private val AMOUNT_PART_REGEX = Regex("^\\d+(\\.\\d{0,2})?$")
}
