package com.pgmanager.app

import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.Booking
import com.pgmanager.app.data.BookingStatus
import com.pgmanager.app.data.Checklist
import com.pgmanager.app.data.CheckItem
import com.pgmanager.app.data.CheckoutRecord
import com.pgmanager.app.data.Deduction
import com.pgmanager.app.data.EntryKind
import com.pgmanager.app.data.PayStatus
import com.pgmanager.app.data.Property
import com.pgmanager.app.data.Resident
import com.pgmanager.app.data.ResidentStatus
import com.pgmanager.app.data.Room
import com.pgmanager.app.data.RoomType
import com.pgmanager.app.logic.Billing
import com.pgmanager.app.logic.Ops
import com.pgmanager.app.logic.SettlementCalc
import com.pgmanager.app.logic.Upi
import com.pgmanager.app.logic.Validate
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate

class LogicTest {
    private val prop = Property(name = "Test PG", upiId = "test@okaxis", ownerPin = "1234", regPrefix = "TP")
    private val room = Room(number = "101", type = RoomType.DOUBLE, beds = 2, rent = 6000, deposit = 6000)
    private fun base() = AppData(property = prop, rooms = listOf(room))
    private fun draft(name: String = "Asha", phone: String = "9876543210", date: String = "2026-01-10") = Resident(
        fullName = name, phone = phone, roomId = room.id, monthlyRent = 6000, deposit = 6000, admissionDate = date,
    )

    @Test fun firstMonthIsProRated() {
        assertEquals(6000, Billing.firstMonthRent(6000, LocalDate.parse("2026-01-01")))
        // 10 Jan → 22 of 31 days
        assertEquals(4258, Billing.firstMonthRent(6000, LocalDate.parse("2026-01-10")))
    }

    @Test fun admissionCreatesDepositAndFirstRent() {
        val (d, r) = Ops.admit(base(), draft(), depositPaidNow = true, today = LocalDate.parse("2026-01-10"))
        assertEquals("TP-2026-0001", r.regNo)
        assertEquals(1, r.bedNo)
        val b = Billing.balance(d.ledgerOf(r.id))
        assertEquals(4258, b.dues)
        assertEquals(6000, b.depositHeld)
        assertEquals(0, b.depositDue)
        assertEquals(1, d.freeBeds(room))
    }

    @Test fun rentAccruesMonthlyAndLateFeeOnlyWhenUnpaid() {
        var (d, r) = Ops.admit(base(), draft(), true, LocalDate.parse("2026-01-10"))
        d = Ops.recordPayment(d, r.id, EntryKind.PAYMENT, 4258, "UPI", "x", LocalDate.parse("2026-01-10"))
        // Feb paid on the 5th (on time); March not paid at all.
        d = Ops.refreshDues(d, LocalDate.parse("2026-02-05"))
        d = Ops.recordPayment(d, r.id, EntryKind.PAYMENT, 6000, "UPI", "y", LocalDate.parse("2026-02-05"))
        d = Ops.refreshDues(d, LocalDate.parse("2026-03-20"))
        val l = d.ledgerOf(r.id)
        assertEquals(3, l.count { it.kind == EntryKind.RENT })
        val late = l.filter { it.kind == EntryKind.LATE_FEE }
        assertEquals(1, late.size)
        assertEquals("2026-03", late[0].month)
        assertEquals(6500, Billing.balance(l).dues)
        // Running again adds nothing.
        assertEquals(d, Ops.refreshDues(d, LocalDate.parse("2026-03-20")))
    }

    @Test fun pendingPaymentsDontCountUntilConfirmed() {
        var (d, r) = Ops.admit(base(), draft(date = "2026-01-01"), true, LocalDate.parse("2026-01-01"))
        d = Ops.recordPayment(d, r.id, EntryKind.PAYMENT, 6000, "UPI", "123456789012", LocalDate.parse("2026-01-02"), PayStatus.PENDING)
        assertEquals(6000, Billing.balance(d.ledgerOf(r.id)).dues)
        assertEquals(6000, Billing.balance(d.ledgerOf(r.id)).pending)
        val id = d.ledger.first { it.status == PayStatus.PENDING }.id
        d = Ops.setPaymentStatus(d, id, PayStatus.CONFIRMED)
        assertEquals(0, Billing.balance(d.ledgerOf(r.id)).dues)
    }

    @Test fun roomCannotBeOverfilled() {
        var d = base()
        d = Ops.admit(d, draft("A", "9876543210"), true, LocalDate.parse("2026-01-01")).first
        d = Ops.admit(d, draft("B", "9876543211"), true, LocalDate.parse("2026-01-01")).first
        assertEquals(listOf(1, 2), d.residents.map { it.bedNo })
        try { Ops.admit(d, draft("C", "9876543212"), true, LocalDate.parse("2026-01-01")); fail("should be full") } catch (e: IllegalArgumentException) { }
    }

    @Test fun bookingReservesBedAndConvertsOnAdmission() {
        var d = base()
        d = Ops.admit(d, draft("A", "9876543210"), true, LocalDate.parse("2026-01-01")).first
        val b = Booking(roomId = room.id, name = "Neha", phone = "+91 98765 00066", moveIn = "2026-02-01", createdAt = "2026-01-15T10:00")
        d = Ops.book(d, b)
        assertEquals("9876500066", d.bookings[0].phone)
        d = Ops.setBookingStatus(d, b.id, BookingStatus.APPROVED)
        assertEquals(0, d.freeBeds(room))
        // Nobody else can book or be admitted, but the booking holder can.
        try { Ops.book(d, b.copy(id = "other", phone = "9000000000")); fail() } catch (e: IllegalArgumentException) { }
        try { Ops.admit(d, draft("X", "9123456789"), true, LocalDate.parse("2026-02-01")); fail() } catch (e: IllegalArgumentException) { }
        val (d2, r) = Ops.admit(d, draft("Neha", "9876500066", "2026-02-01").copy(bookingId = b.id), true, LocalDate.parse("2026-02-01"))
        assertEquals(BookingStatus.ADMITTED, d2.bookings[0].status)
        assertEquals(2, r.bedNo)
    }

    @Test fun settlementRefundsAfterDuesAndDeductions() {
        val adm = LocalDate.parse("2026-01-01")
        var (d, r) = Ops.admit(base(), draft(date = "2026-01-01"), true, adm)
        d = Ops.recordPayment(d, r.id, EntryKind.PAYMENT, 6000, "UPI", "x", adm)
        repeat(6) { i -> d = Ops.recordPayment(d, r.id, EntryKind.PAYMENT, 6000, "UPI", "m$i", LocalDate.parse("2026-0${i + 2}-02")) }
        d = Ops.refreshDues(d, LocalDate.parse("2026-08-03")) // Feb..Aug rent added, all paid on time except August
        d = Ops.addCharge(d, r.id, "Electricity", 800, LocalDate.parse("2026-08-03"))
        d = Ops.giveNotice(d, r.id, LocalDate.parse("2026-07-01"), LocalDate.parse("2026-08-03"))
        val bal = Billing.balance(d.ledgerOf(d.resident(r.id)!!.id))
        assertEquals(6800, bal.dues) // August rent + electricity
        val s = SettlementCalc.settle(prop, bal, adm, LocalDate.parse("2026-07-01"), LocalDate.parse("2026-08-03"), 500, false)
        assertTrue(s.noticeServed); assertTrue(s.lockInCompleted)
        assertEquals(6000, s.adjusted)
        assertEquals(0, s.deductionsCovered)
        assertEquals(1300, s.residentOwes)
        assertEquals(0, s.refund)
    }

    @Test fun depositForfeitedWithoutNoticeUnlessWaived() {
        val adm = LocalDate.parse("2026-01-01")
        var (d, r) = Ops.admit(base(), draft(date = "2026-01-01"), true, adm)
        d = Ops.recordPayment(d, r.id, EntryKind.PAYMENT, 6000, "UPI", "x", adm)
        val bal = Billing.balance(d.ledgerOf(r.id))
        val out = LocalDate.parse("2026-01-25")
        val s = SettlementCalc.settle(prop, bal, adm, null, out, 0, false)
        assertEquals(2, s.forfeitReasons.size)
        assertEquals(6000, s.forfeited); assertEquals(0, s.refund)
        val w = SettlementCalc.settle(prop, bal, adm, null, out, 1000, true)
        assertEquals(0, w.forfeited); assertEquals(5000, w.refund)

        val rec = CheckoutRecord(
            residentId = r.id, checkoutDate = out.toString(), checkoutTime = "10:00 AM",
            items = Checklist.allKeys.map { CheckItem(it, true) }, duesAtCheckout = 0, depositHeld = 6000,
            deductions = listOf(Deduction("Broken chair", 1000)), forfeited = 0, adjustedFromDeposit = 0, refund = 5000,
            residentOwes = 0, refundMethod = "UPI", refundReference = "R1", refundDate = out.toString(), notes = "",
            residentSignature = "a", ownerSignature = "b", completedAt = "2026-01-25T10:00",
        )
        d = Ops.completeCheckout(d, rec, w)
        val after = Billing.balance(d.ledgerOf(r.id))
        assertEquals(0, after.depositHeld)
        assertEquals(0, after.dues)
        assertEquals(ResidentStatus.CHECKED_OUT, d.resident(r.id)!!.status)
        assertEquals(2, d.freeBeds(room))
    }

    @Test fun upiLinkAndResponse() {
        val u = Upi.uri("urbanspace@okaxis", "UrbanSpace Living", 6500, "Rent US-2026-0001 Room 101", "PG1")
        assertEquals("upi://pay?pa=urbanspace%40okaxis&pn=UrbanSpace%20Living&am=6500.00&cu=INR&tn=Rent%20US-2026-0001%20Room%20101", u)
        assertTrue(Upi.uri("shop@okaxis", "Shop", 10, "x", "PG1", merchant = true).endsWith("&tr=PG1"))
        val ok = Upi.parse("txnId=AXI123&responseCode=00&Status=SUCCESS&txnRef=PG1&ApprovalRefNo=612345678901")
        assertEquals(Upi.Status.SUCCESS, ok.status); assertEquals("612345678901", ok.reference)
        assertEquals(Upi.Status.FAILURE, Upi.parse("Status=FAILURE&txnId=1").status)
        assertEquals(Upi.Status.UNKNOWN, Upi.parse(null).status)
    }

    @Test fun validation() {
        assertTrue(Validate.phone("+91 98765 43210")); assertFalse(Validate.phone("12345"))
        assertTrue(Validate.upi("name.1@okhdfcbank")); assertFalse(Validate.upi("name@"))
        assertNull(Validate.idNumber("Aadhaar", "2345 6789 0123")); assertTrue(Validate.idNumber("Aadhaar", "1234") != null)
        assertNull(Validate.idNumber("PAN", "abcde1234f"))
        assertEquals("••••••••0123", Validate.maskId("2345 6789 0123"))
    }

    @Test fun demoDataSurvivesJsonRoundTrip() {
        val d = Ops.demo(LocalDate.parse("2026-11-20"))
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val back = json.decodeFromString(AppData.serializer(), json.encodeToString(AppData.serializer(), d))
        assertEquals(d, back)
        assertEquals(5, d.currentResidents.size)
        // Karan hasn't paid November → rent + late fee + electricity outstanding.
        val karan = d.residents.first { it.fullName.startsWith("Karan") }
        assertEquals(7000 + 500 + 640, Billing.balance(d.ledgerOf(karan.id)).dues)
        // Ananya paid everything on time → nothing due, no late fees.
        val ananya = d.residents.first { it.fullName.startsWith("Ananya") }
        assertEquals(0, Billing.balance(d.ledgerOf(ananya.id)).dues)
        assertTrue(d.ledgerOf(ananya.id).none { it.kind == EntryKind.LATE_FEE })
    }
}
