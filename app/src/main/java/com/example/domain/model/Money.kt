package com.example.domain.model

import kotlin.math.abs

/**
 * Pure Kotlin monetary and precision primitives for Markets OS.
 *
 * Rules enforced from Day 1 (zero Float/Double anywhere in accounting math):
 * 1. IQD settlement balances, invoice totals, debts, and expenses are stored as whole IQD [Long].
 * 2. Inventory unit costs (Moving Weighted Average) are stored in [CostMicroIqd] (1 IQD = 10,000 micros),
 *    preserving 4 fractional digits to eliminate cumulative drift during weighted-average recalculations.
 * 3. USD amounts are stored in [UsdAmount] cents (1 USD = 100 cents).
 * 4. Every conversion locks an [ExchangeRate] snapshot on the transaction using HALF_UP rounding.
 */

enum class Currency(val symbolAr: String, val code: String) {
    IQD("د.ع", "IQD"),
    USD("$", "USD"),
}

enum class RoundingMode {
    HALF_UP,
    DOWN,
}

enum class CashRoundingStep(val stepIqd: Long, val labelAr: String) {
    EXACT(1L, "دقيق (1 د.ع)"),
    IQD_100(100L, "أقرب 100 د.ع"),
    IQD_250(250L, "أقرب 250 د.ع"),
    IQD_500(500L, "أقرب 500 د.ع"),
}

@JvmInline
value class IqdAmount(val value: Long) : Comparable<IqdAmount> {
    operator fun plus(other: IqdAmount): IqdAmount = IqdAmount(Math.addExact(value, other.value))
    operator fun minus(other: IqdAmount): IqdAmount = IqdAmount(Math.subtractExact(value, other.value))
    operator fun times(qty: Long): IqdAmount = IqdAmount(Math.multiplyExact(value, qty))
    operator fun unaryMinus(): IqdAmount = IqdAmount(-value)
    override fun compareTo(other: IqdAmount): Int = value.compareTo(other.value)

    fun roundToDenomination(step: CashRoundingStep, mode: RoundingMode = RoundingMode.HALF_UP): IqdAmount {
        if (step == CashRoundingStep.EXACT || step.stepIqd <= 1L) return this
        val s = step.stepIqd
        val absVal = abs(value)
        val remainder = absVal % s
        val base = absVal - remainder
        val roundedAbs = when (mode) {
            RoundingMode.HALF_UP -> if (remainder * 2L >= s) base + s else base
            RoundingMode.DOWN -> base
        }
        return IqdAmount(if (value < 0) -roundedAbs else roundedAbs)
    }

    fun formatArabic(): String = "${formatGrouped(value)} د.ع"

    companion object {
        val ZERO = IqdAmount(0L)
    }
}

@JvmInline
value class CostMicroIqd(val micros: Long) : Comparable<CostMicroIqd> {
    override fun compareTo(other: CostMicroIqd): Int = micros.compareTo(other.micros)

    fun toWholeIqd(mode: RoundingMode = RoundingMode.HALF_UP): IqdAmount =
        IqdAmount(divideRounded(micros, SCALE, mode))

    fun totalCostForQuantity(quantity: Long, mode: RoundingMode = RoundingMode.HALF_UP): IqdAmount {
        val totalMicros = Math.multiplyExact(micros, quantity)
        return IqdAmount(divideRounded(totalMicros, SCALE, mode))
    }

    fun formatArabic(): String {
        val whole = micros / SCALE
        val frac = abs(micros % SCALE)
        return if (frac == 0L) {
            "${formatGrouped(whole)} د.ع"
        } else {
            val trimmed = frac.toString().padStart(4, '0').trimEnd('0')
            "${formatGrouped(whole)}.$trimmed د.ع"
        }
    }

    companion object {
        const val SCALE: Long = 10_000L
        val ZERO = CostMicroIqd(0L)
        fun fromWholeIqd(iqd: Long): CostMicroIqd = CostMicroIqd(Math.multiplyExact(iqd, SCALE))
        fun fromWholeIqd(iqd: IqdAmount): CostMicroIqd = fromWholeIqd(iqd.value)
    }
}

@JvmInline
value class UsdAmount(val cents: Long) : Comparable<UsdAmount> {
    operator fun plus(other: UsdAmount): UsdAmount = UsdAmount(Math.addExact(cents, other.cents))
    operator fun minus(other: UsdAmount): UsdAmount = UsdAmount(Math.subtractExact(cents, other.cents))
    operator fun unaryMinus(): UsdAmount = UsdAmount(-cents)
    override fun compareTo(other: UsdAmount): Int = cents.compareTo(other.cents)

    fun formatUsd(): String {
        val sign = if (cents < 0) "-" else ""
        val absCents = abs(cents)
        val dollars = absCents / 100L
        val remCents = absCents % 100L
        return if (remCents == 0L) {
            "$sign\$${formatGrouped(dollars)}"
        } else {
            "$sign\$${formatGrouped(dollars)}.${remCents.toString().padStart(2, '0')}"
        }
    }

    companion object {
        val ZERO = UsdAmount(0L)
        fun fromDollars(dollars: Long): UsdAmount = UsdAmount(Math.multiplyExact(dollars, 100L))
    }
}

/**
 * Exchange rate snapshot locked per transaction.
 * Example: 1 USD = 1,500 IQD -> iqdPerUsd = 1500L.
 */
data class ExchangeRate(val iqdPerUsd: Long) {
    init {
        require(iqdPerUsd > 0L) { "Exchange rate must be strictly positive" }
    }

    fun usdToIqd(usd: UsdAmount, mode: RoundingMode = RoundingMode.HALF_UP): IqdAmount =
        IqdAmount(divideRounded(Math.multiplyExact(usd.cents, iqdPerUsd), 100L, mode))

    fun iqdToUsd(iqd: IqdAmount, mode: RoundingMode = RoundingMode.HALF_UP): UsdAmount =
        UsdAmount(divideRounded(Math.multiplyExact(iqd.value, 100L), iqdPerUsd, mode))

    fun formatArabic(): String = "1\$ = ${formatGrouped(iqdPerUsd)} د.ع"

    companion object {
        val DEFAULT_IRAQ = ExchangeRate(1_500L)
    }
}

internal fun divideRounded(numerator: Long, denominator: Long, mode: RoundingMode): Long {
    require(denominator > 0L) { "Denominator must be positive" }
    if (numerator == 0L) return 0L
    val negative = numerator < 0L
    val absNum = abs(numerator)
    val q = absNum / denominator
    val r = absNum % denominator
    val rounded = when (mode) {
        RoundingMode.HALF_UP -> if (r * 2L >= denominator) q + 1L else q
        RoundingMode.DOWN -> q
    }
    return if (negative) -rounded else rounded
}

fun formatGrouped(value: Long): String {
    val sign = if (value < 0L) "-" else ""
    val digits = abs(value).toString()
    val sb = StringBuilder(sign)
    val len = digits.length
    for (i in 0 until len) {
        sb.append(digits[i])
        val remaining = len - i - 1
        if (remaining > 0 && remaining % 3 == 0) {
            sb.append(',')
        }
    }
    return sb.toString()
}
