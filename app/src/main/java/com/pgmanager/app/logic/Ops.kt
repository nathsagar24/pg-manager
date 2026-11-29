package com.pgmanager.app.logic

import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.Booking
import com.pgmanager.app.data.BookingStatus
import com.pgmanager.app.data.CheckoutRecord
import com.pgmanager.app.data.EntryKind
import com.pgmanager.app.data.Grievance
import com.pgmanager.app.data.GrievanceStatus
import com.pgmanager.app.data.GrievanceUpdate
import com.pgmanager.app.data.LedgerEntry
import com.pgmanager.app.data.PayStatus
import com.pgmanager.app.data.Property
import com.pgmanager.app.data.Resident
import com.pgmanager.app.data.ResidentStatus
import com.pgmanager.app.data.Room
import com.pgmanager.app.data.RoomType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** All changes to the data, as pure functions (easy to unit test). */
const val DEMO_UPI = "nathbibhuti123@okicici"

object Ops {
    fun now(): String = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES).toString()

    fun refreshDues(d: AppData, today: LocalDate): AppData {
        val p = d.property ?: return d
        var ledger = d.ledger
        for (r in d.residents) {
            val add = Billing.generate(r, p, ledger, today)
            if (add.isNotEmpty()) ledger = ledger + add
        }
        return if (ledger === d.ledger) d else d.copy(ledger = ledger)
    }

    fun upsertRoom(d: AppData, room: Room): AppData =
        if (d.rooms.any { it.id == room.id }) d.copy(rooms = d.rooms.map { if (it.id == room.id) room else it })
        else d.copy(rooms = d.rooms + room)

    fun deleteRoom(d: AppData, roomId: String): AppData {
        require(d.occupants(roomId).isEmpty()) { "Room has residents" }
        return d.copy(rooms = d.rooms.filterNot { it.id == roomId })
    }

    /** Lowest bed number in the room nobody is using. */
    fun nextBed(d: AppData, roomId: String): Int {
        val used = d.occupants(roomId).map { it.bedNo }.toSet()
        return generateSequence(1) { it + 1 }.first { it !in used }
    }

    fun admit(d: AppData, draft: Resident, depositPaidNow: Boolean, today: LocalDate): Pair<AppData, Resident> {
        val p = d.property ?: error("Set up the property first")
        val room = d.room(draft.roomId) ?: error("Choose a room")
        require(d.freeBedsForAdmission(room, draft.bookingId) > 0) { "Room ${room.number} has no free bed" }
        val n = p.regCounter + 1
        val r = draft.copy(
            regNo = "${p.regPrefix}-${today.year}-${n.toString().padStart(4, '0')}",
            regDate = today.toString(),
            bedNo = nextBed(d, room.id),
            phone = Validate.normalizePhone(draft.phone),
            agreedAt = now(),
            agreedRules = p.rules,
            status = ResidentStatus.ACTIVE,
        )
        val entries = buildList {
            if (r.deposit > 0) {
                add(LedgerEntry(residentId = r.id, date = r.admissionDate, kind = EntryKind.DEPOSIT_DUE, amount = r.deposit, note = "Security deposit"))
                if (depositPaidNow) add(
                    LedgerEntry(residentId = r.id, date = r.admissionDate, kind = EntryKind.DEPOSIT_PAID, amount = r.deposit, note = "Deposit paid at admission", method = r.paymentMode)
                )
            }
        }
        val bookings = d.bookings.map { if (it.id == r.bookingId) it.copy(status = BookingStatus.ADMITTED) else it }
        val ledger = d.ledger + entries
        val rent = Billing.generate(r, p, ledger, today)
        val out = d.copy(property = p.copy(regCounter = n), residents = d.residents + r, ledger = ledger + rent, bookings = bookings)
        return out to r
    }

    fun updateResident(d: AppData, r: Resident) = d.copy(residents = d.residents.map { if (it.id == r.id) r else it })

    fun recordPayment(
        d: AppData, residentId: String, kind: EntryKind, amount: Long, method: String, reference: String,
        date: LocalDate, status: PayStatus = PayStatus.CONFIRMED, note: String = "",
    ): AppData {
        require(amount > 0) { "Amount must be more than zero" }
        require(kind == EntryKind.PAYMENT || kind == EntryKind.DEPOSIT_PAID)
        val e = LedgerEntry(
            residentId = residentId, date = date.toString(), kind = kind, amount = amount, method = method,
            reference = reference, status = status,
            note = note.ifBlank { if (kind == EntryKind.PAYMENT) "Rent payment" else "Security deposit" },
        )
        return d.copy(ledger = d.ledger + e)
    }

    fun setPaymentStatus(d: AppData, entryId: String, status: PayStatus) =
        d.copy(ledger = d.ledger.map { if (it.id == entryId) it.copy(status = status) else it })

    fun addCharge(d: AppData, residentId: String, label: String, amount: Long, date: LocalDate): AppData {
        require(amount > 0) { "Amount must be more than zero" }
        return d.copy(ledger = d.ledger + LedgerEntry(residentId = residentId, date = date.toString(), kind = EntryKind.CHARGE, amount = amount, note = label))
    }

    fun giveNotice(d: AppData, residentId: String, noticeDate: LocalDate, plannedExit: LocalDate): AppData {
        require(!plannedExit.isBefore(noticeDate)) { "Leaving date can't be before the notice date" }
        val r = d.resident(residentId) ?: return d
        return updateResident(d, r.copy(status = ResidentStatus.NOTICE, noticeDate = noticeDate.toString(), plannedExit = plannedExit.toString()))
    }

    fun withdrawNotice(d: AppData, residentId: String): AppData {
        val r = d.resident(residentId) ?: return d
        return updateResident(d, r.copy(status = ResidentStatus.ACTIVE, noticeDate = null, plannedExit = null))
    }

    fun raiseGrievance(d: AppData, g: Grievance) = d.copy(grievances = listOf(g) + d.grievances)

    fun updateGrievance(d: AppData, id: String, status: GrievanceStatus?, comment: String, by: String): AppData =
        d.copy(grievances = d.grievances.map {
            if (it.id != id) it else {
                val text = buildString {
                    if (status != null && status != it.status) append("Status → ${status.label}. ")
                    append(comment.trim())
                }.trim()
                it.copy(
                    status = status ?: it.status,
                    updates = if (text.isBlank()) it.updates else it.updates + GrievanceUpdate(now(), by, text),
                )
            }
        })

    fun book(d: AppData, b: Booking): AppData {
        val room = d.room(b.roomId) ?: error("Room not found")
        require(room.listed && d.freeBeds(room) > 0) { "Sorry, room ${room.number} is no longer available" }
        require(d.bookings.none { it.roomId == b.roomId && Validate.normalizePhone(it.phone) == Validate.normalizePhone(b.phone) && it.status == BookingStatus.PENDING }) {
            "You already have a pending request for this room"
        }
        return d.copy(bookings = listOf(b.copy(phone = Validate.normalizePhone(b.phone))) + d.bookings)
    }

    fun setBookingStatus(d: AppData, id: String, status: BookingStatus, note: String = ""): AppData {
        val b = d.bookings.firstOrNull { it.id == id } ?: return d
        if (status == BookingStatus.APPROVED) {
            val room = d.room(b.roomId) ?: error("Room not found")
            require(d.freeBeds(room) > 0) { "No free bed left in room ${room.number}" }
        }
        return d.copy(bookings = d.bookings.map { if (it.id == id) it.copy(status = status, ownerNote = note.ifBlank { it.ownerNote }) else it })
    }

    fun completeCheckout(d: AppData, record: CheckoutRecord, s: Settlement): AppData {
        val r = d.resident(record.residentId) ?: error("Resident not found")
        val date = record.checkoutDate
        val e = mutableListOf<LedgerEntry>()
        fun add(kind: EntryKind, amt: Long, note: String, method: String = "", ref: String = "") {
            if (amt > 0) e += LedgerEntry(residentId = r.id, date = date, kind = kind, amount = amt, note = note, method = method, reference = ref)
        }
        add(EntryKind.DEPOSIT_ADJUST, s.adjusted, "Pending dues recovered from deposit")
        var left = s.deductionsCovered
        for (ded in record.deductions) {
            val take = minOf(left, ded.amount)
            add(EntryKind.DEPOSIT_DEDUCTION, take, ded.label)
            left -= take
        }
        add(EntryKind.CHARGE, s.deductionsUncovered, "Deductions not covered by deposit")
        add(EntryKind.DEPOSIT_DEDUCTION, s.forfeited, "Deposit forfeited: " + s.forfeitReasons.joinToString("; "))
        add(EntryKind.DEPOSIT_REFUND, s.refund, "Deposit refund at checkout", record.refundMethod, record.refundReference)
        val updated = r.copy(status = ResidentStatus.CHECKED_OUT, checkoutDate = date)
        return updateResident(d, updated).copy(ledger = d.ledger + e, checkouts = d.checkouts + record)
    }

    fun demo(today: LocalDate): AppData {
        val p = Property(
            name = "UrbanSpace Living", address = "Near Six Mile, GS Road", city = "Guwahati, Assam",
            phone = "9181022331", email = "urbanspaceliving@gmail.com", upiId = DEMO_UPI,
            upiName = "UrbanSpace Living", ownerPin = "1234", regPrefix = "US",
        )
        val rooms = listOf(
            Room(number = "101", type = RoomType.SINGLE, beds = 1, rent = 9000, deposit = 9000, floor = "Ground", amenities = listOf("AC", "Attached bath", "Wi-Fi", "Meals"), description = "Bright single room facing the garden."),
            Room(number = "102", type = RoomType.DOUBLE, beds = 2, rent = 6500, deposit = 6500, floor = "Ground", amenities = listOf("Attached bath", "Wi-Fi", "Meals")),
            Room(number = "201", type = RoomType.DOUBLE, beds = 2, rent = 7000, deposit = 7000, floor = "First", amenities = listOf("AC", "Balcony", "Wi-Fi", "Meals"), description = "Corner room with balcony."),
            Room(number = "202", type = RoomType.TRIPLE, beds = 3, rent = 5000, deposit = 5000, floor = "First", amenities = listOf("Wi-Fi", "Meals", "Study tables")),
            Room(number = "301", type = RoomType.SINGLE, beds = 1, rent = 8500, deposit = 8500, floor = "Second", amenities = listOf("Attached bath", "Wi-Fi")),
        )
        var d = AppData(property = p, rooms = rooms)
        fun person(name: String, phone: String, room: Room, monthsAgo: Long, occ: String, inst: String) = Resident(
            fullName = name, phone = phone, guardianName = "Mr. " + name.split(" ").last(), dob = "2002-05-14",
            address = "12 Station Road", city = "Jorhat", state = "Assam", zip = "785001", occupation = occ,
            institution = inst, course = if (occ == "Student") "B.Tech" else "Analyst", idType = "Aadhaar",
            idNumber = "4321" + phone.takeLast(8), emergencyName = "Mrs. " + name.split(" ").last(), emergencyRelation = "Mother",
            emergencyPhone = "98640" + phone.takeLast(5), roomId = room.id, admissionDate = today.minusMonths(monthsAgo).withDayOfMonth(1).toString(),
            monthlyRent = room.rent, deposit = room.deposit,
        )
        val people = listOf(
            person("Ananya Sharma", "9876500011", rooms[0], 8, "Student", "Gauhati University"),
            person("Rohit Das", "9876500022", rooms[1], 7, "Working", "Tata Consultancy Services"),
            person("Karan Mehta", "9876500033", rooms[2], 3, "Student", "Royal Global University"),
            person("Priya Baruah", "9876500044", rooms[3], 10, "Working", "Amazon"),
            person("Imran Ali", "9876500055", rooms[3], 2, "Student", "Assam Engineering College"),
        )
        val admitted = mutableListOf<Resident>()
        for (r in people) {
            val (nd, res) = admit(d, r, depositPaidNow = true, today = LocalDate.parse(r.admissionDate))
            d = nd; admitted += res
        }
        // Everyone paid on time each month, except Karan (this month pending) and Imran (paid partly).
        val start = today.withDayOfMonth(1)
        for (res in admitted) {
            var m = LocalDate.parse(res.admissionDate)
            while (m.isBefore(start)) {
                d = recordPayment(d, res.id, EntryKind.PAYMENT, res.monthlyRent, "UPI", "UTR" + (m.monthValue * 7919 + res.monthlyRent), m.plusDays(3))
                m = m.plusMonths(1)
            }
            if (res.fullName.startsWith("Ananya") || res.fullName.startsWith("Rohit") || res.fullName.startsWith("Priya")) {
                d = recordPayment(d, res.id, EntryKind.PAYMENT, res.monthlyRent, "UPI", "UTR4471" + res.monthlyRent, start.plusDays(1).coerceAtMost(today))
            }
        }
        val imran = admitted[4]
        d = recordPayment(d, imran.id, EntryKind.PAYMENT, 3000, "UPI", "UTR99102", today, PayStatus.PENDING, "Rent payment (reported by resident)")
        d = addCharge(d, admitted[2].id, "Electricity (AC) — last month", 640, start)
        d = giveNotice(d, admitted[3].id, today.minusDays(10), today.plusDays(20))
        d = raiseGrievance(d, Grievance(residentId = admitted[2].id, category = "Maintenance", title = "AC not cooling", description = "The AC in room 201 has been blowing warm air since yesterday.", priority = "High", createdAt = now()))
        d = raiseGrievance(d, Grievance(residentId = admitted[1].id, category = "Wi-Fi", title = "Wi-Fi drops at night", description = "Internet disconnects every evening after 10 pm on the ground floor.", status = GrievanceStatus.IN_PROGRESS, createdAt = now(), updates = listOf(GrievanceUpdate(now(), "Owner", "Technician visiting tomorrow."))))
        d = book(d, Booking(roomId = rooms[4].id, name = "Neha Gupta", phone = "9876500066", email = "neha@example.com", occupation = "Student", moveIn = today.plusDays(7).toString(), stayMonths = 10, message = "Looking for a quiet single room near the university.", createdAt = now()))
        return refreshDues(d, today)
    }
}
