package com.pgmanager.app.logic

import com.pgmanager.app.data.EntryKind
import com.pgmanager.app.data.EntryKind.CHARGE
import com.pgmanager.app.data.EntryKind.DEPOSIT_ADJUST
import com.pgmanager.app.data.EntryKind.DEPOSIT_DEDUCTION
import com.pgmanager.app.data.EntryKind.DEPOSIT_DUE
import com.pgmanager.app.data.EntryKind.DEPOSIT_PAID
import com.pgmanager.app.data.EntryKind.DEPOSIT_REFUND
import com.pgmanager.app.data.EntryKind.LATE_FEE
import com.pgmanager.app.data.EntryKind.PAYMENT
import com.pgmanager.app.data.EntryKind.RENT
import com.pgmanager.app.data.LedgerEntry
import com.pgmanager.app.data.PayStatus
import com.pgmanager.app.data.Property
import com.pgmanager.app.data.Resident
import com.pgmanager.app.data.ResidentStatus
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

data class Balance(
    /** Rent, fees and charges still owed by the resident. Negative = advance paid. */
    val dues: Long,
    /** Part of the security deposit not yet paid. */
    val depositDue: Long,
    /** Deposit the owner currently holds for the resident. */
    val depositHeld: Long,
    /** Payments the resident reported that the owner hasn't confirmed yet. */
    val pending: Long,
    val totalPaid: Long,
)

object Billing {
    private val monthFmt = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
    fun monthLabel(ym: YearMonth): String = ym.format(monthFmt)

    fun isCharge(kind: EntryKind) = kind == RENT || kind == LATE_FEE || kind == CHARGE

    /** Whether an entry increases what the resident owes (shown in red) or reduces it. */
    fun isDebit(kind: EntryKind) = isCharge(kind) || kind == DEPOSIT_DUE

    fun balance(entries: List<LedgerEntry>): Balance {
        val ok = entries.filter { it.status == PayStatus.CONFIRMED }
        fun sum(vararg k: EntryKind) = ok.filter { it.kind in k }.sumOf { it.amount }
        return Balance(
            dues = sum(RENT, LATE_FEE, CHARGE) - sum(PAYMENT) - sum(DEPOSIT_ADJUST),
            depositDue = (sum(DEPOSIT_DUE) - sum(DEPOSIT_PAID)).coerceAtLeast(0),
            depositHeld = sum(DEPOSIT_PAID) - sum(DEPOSIT_ADJUST) - sum(DEPOSIT_DEDUCTION) - sum(DEPOSIT_REFUND),
            pending = entries.filter { it.status == PayStatus.PENDING }.sumOf { it.amount },
            totalPaid = sum(PAYMENT, DEPOSIT_PAID),
        )
    }

    /** Rent for the month a resident joins, for the days they stay that month. */
    fun firstMonthRent(rent: Long, admission: LocalDate): Long {
        if (admission.dayOfMonth == 1) return rent
        val len = admission.lengthOfMonth()
        val days = len - admission.dayOfMonth + 1
        return (rent.toDouble() * days / len).roundToLong()
    }

    fun dueDate(month: YearMonth, property: Property): LocalDate =
        month.atDay(property.rentDueDay.coerceIn(1, month.lengthOfMonth()))

    /**
     * Rent and late-fee entries that should exist for [resident] by [today] but don't yet.
     * Rent is charged for every calendar month of the stay (the first month pro-rated);
     * a late fee is added once for a month when dues were still unpaid at the end of its due day.
     */
    fun generate(resident: Resident, property: Property, existing: List<LedgerEntry>, today: LocalDate): List<LedgerEntry> {
        if (resident.admissionDate.isBlank()) return emptyList()
        val admission = LocalDate.parse(resident.admissionDate)
        if (admission.isAfter(today)) return emptyList()
        val endDate = if (resident.status == ResidentStatus.CHECKED_OUT && resident.checkoutDate != null)
            minOf(LocalDate.parse(resident.checkoutDate), today) else today
        val first = YearMonth.from(admission)
        val last = YearMonth.from(endDate)
        val mine = existing.filter { it.residentId == resident.id }.toMutableList()
        val added = mutableListOf<LedgerEntry>()

        var m = first
        while (!m.isAfter(last)) {
            val key = m.toString()
            if (mine.none { it.kind == RENT && it.month == key }) {
                val isFirst = m == first
                val e = LedgerEntry(
                    id = "rent-${resident.id}-$key",
                    residentId = resident.id,
                    date = (if (isFirst) admission else m.atDay(1)).toString(),
                    kind = RENT,
                    amount = if (isFirst) firstMonthRent(resident.monthlyRent, admission) else resident.monthlyRent,
                    note = "Rent for ${monthLabel(m)}" + if (isFirst && admission.dayOfMonth != 1) " (from ${admission.dayOfMonth})" else "",
                    month = key,
                )
                mine += e; added += e
            }
            m = m.plusMonths(1)
        }

        if (property.lateFee > 0) {
            m = first.plusMonths(1) // no late fee in the joining month
            while (!m.isAfter(last)) {
                val key = m.toString()
                val due = dueDate(m, property)
                if (today.isAfter(due) && endDate.isAfter(due) && mine.none { it.kind == LATE_FEE && it.month == key }) {
                    val dueStr = due.toString()
                    val upTo = mine.filter { it.status == PayStatus.CONFIRMED && it.date <= dueStr }
                    val owed = upTo.filter { isCharge(it.kind) }.sumOf { it.amount } -
                        upTo.filter { it.kind == PAYMENT || it.kind == DEPOSIT_ADJUST }.sumOf { it.amount }
                    if (owed > 0) {
                        val e = LedgerEntry(
                            id = "late-${resident.id}-$key",
                            residentId = resident.id,
                            date = due.plusDays(1).toString(),
                            kind = LATE_FEE,
                            amount = property.lateFee,
                            note = "Late fine: ${monthLabel(m)} rent not paid by ${due.dayOfMonth}${ordinal(due.dayOfMonth)}",
                            month = key,
                        )
                        mine += e; added += e
                    }
                }
                m = m.plusMonths(1)
            }
        }
        return added
    }

    fun ordinal(n: Int) = if (n in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
}

data class Settlement(
    val noticeServed: Boolean,
    val lockInCompleted: Boolean,
    val forfeitReasons: List<String>,
    val dues: Long,
    val depositHeld: Long,
    /** Dues recovered from the deposit. */
    val adjusted: Long,
    /** Damage/other deductions covered by the deposit. */
    val deductionsCovered: Long,
    /** Damage/other deductions the deposit didn't cover (resident still owes these). */
    val deductionsUncovered: Long,
    val forfeited: Long,
    val refund: Long,
    /** What the resident still has to pay after the deposit is used up. */
    val residentOwes: Long,
)

object SettlementCalc {
    fun noticeDaysServed(noticeDate: LocalDate?, checkout: LocalDate): Long =
        if (noticeDate == null) 0 else java.time.temporal.ChronoUnit.DAYS.between(noticeDate, checkout).coerceAtLeast(0)

    fun settle(
        property: Property,
        balance: Balance,
        admission: LocalDate,
        noticeDate: LocalDate?,
        checkout: LocalDate,
        deductions: Long,
        waiveForfeit: Boolean,
    ): Settlement {
        val served = noticeDaysServed(noticeDate, checkout)
        val noticeOk = noticeDate != null && served >= property.noticeDays
        val lockInOk = !checkout.isBefore(admission.plusMonths(property.lockInMonths.toLong()))
        val reasons = buildList {
            if (!noticeOk) add(
                if (noticeDate == null) "No notice was given (${property.noticeDays} days required)"
                else "Only $served of ${property.noticeDays} days notice served"
            )
            if (!lockInOk) add("Lock-in period of ${property.lockInMonths} months not completed")
        }
        val held = balance.depositHeld.coerceAtLeast(0)
        val dues = balance.dues.coerceAtLeast(0)
        val adjusted = minOf(dues, held)
        val afterDues = held - adjusted
        val ded = deductions.coerceAtLeast(0)
        val covered = minOf(ded, afterDues)
        val remaining = afterDues - covered
        val forfeited = if (reasons.isNotEmpty() && !waiveForfeit) remaining else 0
        return Settlement(
            noticeServed = noticeOk,
            lockInCompleted = lockInOk,
            forfeitReasons = reasons,
            dues = dues,
            depositHeld = held,
            adjusted = adjusted,
            deductionsCovered = covered,
            deductionsUncovered = ded - covered,
            forfeited = forfeited,
            refund = remaining - forfeited,
            residentOwes = (dues - adjusted) + (ded - covered),
        )
    }
}
