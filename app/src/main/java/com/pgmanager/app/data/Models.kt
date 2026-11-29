package com.pgmanager.app.data

import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

object Defaults {
    val rules = listOf(
        "Rent must be paid on or before the 7th of every month to avoid a late fine of Rs 500.",
        "Security deposit is refundable at the time of leaving after deducting pending dues or damages.",
        "Residents must maintain cleanliness in rooms and common areas.",
        "Smoking, alcohol consumption, and illegal substances are prohibited inside the premises.",
        "Overnight guests are not allowed without management permission.",
        "Loud noise or disturbance is not allowed.",
        "Management will not be responsible for loss of personal belongings or any unforeseen incident occurring inside a resident's room.",
        "A minimum 30 days notice must be given before vacating the PG or else security deposit will not be refunded.",
        "Minimum lock in period is 6 months. Security deposit will not be refunded if lock in period is not completed.",
        "Meals will be served only during notified timings.",
        "Residents are responsible for any damage caused to property or furniture by them.",
    )
    const val consent =
        "I hereby declare that the information provided by me is true and correct. I agree to abide by all the " +
            "rules and regulations of the property. I understand that violation of the rules may result in " +
            "termination of my stay without refund."
    const val checkoutAck =
        "I acknowledge that the room and issued items have been checked and that the dues / deductions recorded " +
            "above have been explained to me and all the payments are clear. This acknowledgement does not waive " +
            "either party's rights under the applicable agreement or law."
}

@Serializable
data class Property(
    val id: String = "",
    val ownerUid: String = "",
    val ownerEmail: String = "",
    /** Shown to people looking for a room (marketplace). */
    val listed: Boolean = true,
    /** Kept up to date by the owner's app so the marketplace can show them without reading residents. */
    val freeBeds: Int = 0,
    val minRent: Long = 0,
    val regCounter: Int = 0,
    /** Optional photos of the PG shown to people looking for a room (first one is the cover). */
    val photos: List<String> = emptyList(),
    val name: String = "",
    val address: String = "",
    val city: String = "",
    val phone: String = "",
    val email: String = "",
    val upiId: String = "",
    val upiName: String = "",
    /** A business/merchant UPI ID (PhonePe/Paytm/Google Pay for Business). Only these reliably accept payments started from another app. */
    val upiMerchant: Boolean = false,
    /** Merchant category code from the business UPI app, if it gives one. */
    val upiMerchantCode: String = "",
    val rules: List<String> = Defaults.rules,
    val consent: String = Defaults.consent,
    val rentDueDay: Int = 7,
    val lateFee: Long = 500,
    val noticeDays: Int = 30,
    val lockInMonths: Int = 6,
    val ownerPin: String = "",
    val regPrefix: String = "PG",
)

@Serializable
enum class RoomType(val label: String, val defaultBeds: Int) {
    SINGLE("Single", 1), DOUBLE("Double", 2), TRIPLE("Triple", 3), DORM("Dormitory", 4)
}

@Serializable
data class Room(
    val id: String = newId(),
    val number: String,
    val type: RoomType,
    val beds: Int,
    val rent: Long,
    val deposit: Long,
    val floor: String = "",
    val amenities: List<String> = emptyList(),
    val listed: Boolean = true,
    val description: String = "",
    val gender: String = "Any",
    /** Free beds as last published by the owner (what residents and room seekers see). */
    val freePublic: Int = 0,
    val photos: List<String> = emptyList(),
)

@Serializable
enum class ResidentStatus(val label: String) { ACTIVE("Active"), NOTICE("On notice"), CHECKED_OUT("Checked out") }

@Serializable
data class Resident(
    val id: String = newId(),
    val regNo: String = "",
    val regDate: String = "",
    // Resident information
    val fullName: String = "",
    val phone: String = "",
    val email: String = "",
    val guardianName: String = "",
    val dob: String = "",
    val address: String = "",
    val city: String = "",
    val state: String = "",
    val zip: String = "",
    // Occupation & verification
    val occupation: String = "Student",
    val institution: String = "",
    val course: String = "",
    val idType: String = "Aadhaar",
    val idNumber: String = "",
    // Emergency contact
    val emergencyName: String = "",
    val emergencyRelation: String = "",
    val emergencyPhone: String = "",
    // Accommodation
    val roomId: String = "",
    val bedNo: Int = 1,
    val admissionDate: String = "",
    val monthlyRent: Long = 0,
    val deposit: Long = 0,
    val paymentMode: String = "UPI",
    // Documents (paths inside app storage)
    val photo: String? = null,
    val idFront: String? = null,
    val idBack: String? = null,
    val otherDoc: String? = null,
    // Agreement
    val residentSignature: String? = null,
    val ownerSignature: String? = null,
    val agreedAt: String = "",
    val agreedRules: List<String> = emptyList(),
    // Lifecycle
    val status: ResidentStatus = ResidentStatus.ACTIVE,
    val noticeDate: String? = null,
    val plannedExit: String? = null,
    val checkoutDate: String? = null,
    val bookingId: String? = null,
)

@Serializable
enum class EntryKind(val label: String) {
    RENT("Rent"),
    LATE_FEE("Late fee"),
    CHARGE("Charge"),
    PAYMENT("Payment"),
    DEPOSIT_DUE("Security deposit due"),
    DEPOSIT_PAID("Deposit received"),
    DEPOSIT_ADJUST("Dues adjusted from deposit"),
    DEPOSIT_DEDUCTION("Deduction from deposit"),
    DEPOSIT_REFUND("Deposit refunded"),
}

@Serializable
enum class PayStatus { CONFIRMED, PENDING, REJECTED }

@Serializable
data class LedgerEntry(
    val id: String = newId(),
    val residentId: String,
    val date: String,
    val kind: EntryKind,
    val amount: Long,
    val note: String = "",
    val method: String = "",
    val reference: String = "",
    val month: String? = null,
    val status: PayStatus = PayStatus.CONFIRMED,
)

@Serializable
enum class GrievanceStatus(val label: String) { OPEN("Open"), IN_PROGRESS("In progress"), RESOLVED("Resolved") }

@Serializable
data class GrievanceUpdate(val at: String, val by: String, val text: String)

@Serializable
data class Grievance(
    val id: String = newId(),
    val residentId: String,
    val category: String,
    val title: String,
    val description: String,
    val priority: String = "Normal",
    val photo: String? = null,
    val status: GrievanceStatus = GrievanceStatus.OPEN,
    val createdAt: String,
    val updates: List<GrievanceUpdate> = emptyList(),
)

@Serializable
enum class BookingStatus(val label: String) {
    PENDING("Pending"), APPROVED("Approved"), REJECTED("Declined"), CANCELLED("Cancelled"), ADMITTED("Admitted")
}

@Serializable
data class Booking(
    val id: String = newId(),
    val roomId: String,
    val name: String,
    val phone: String,
    val email: String = "",
    val occupation: String = "",
    val moveIn: String,
    val stayMonths: Int = 6,
    val message: String = "",
    val status: BookingStatus = BookingStatus.PENDING,
    val createdAt: String,
    val ownerNote: String = "",
    val seekerUid: String = "",
)

@Serializable
data class CheckItem(val key: String, val done: Boolean = false, val remark: String = "")

@Serializable
data class Deduction(val label: String, val amount: Long)

@Serializable
data class CheckoutRecord(
    val id: String = newId(),
    val residentId: String,
    val checkoutDate: String,
    val checkoutTime: String,
    val items: List<CheckItem>,
    val duesAtCheckout: Long,
    val depositHeld: Long,
    val deductions: List<Deduction>,
    val forfeited: Long,
    val adjustedFromDeposit: Long,
    val refund: Long,
    val residentOwes: Long,
    val refundMethod: String,
    val refundReference: String,
    val refundDate: String,
    val notes: String,
    val residentSignature: String?,
    val ownerSignature: String?,
    val completedAt: String,
)

@Serializable
data class AppData(
    val property: Property? = null,
    val rooms: List<Room> = emptyList(),
    val residents: List<Resident> = emptyList(),
    val ledger: List<LedgerEntry> = emptyList(),
    val grievances: List<Grievance> = emptyList(),
    val bookings: List<Booking> = emptyList(),
    val checkouts: List<CheckoutRecord> = emptyList(),
    /** True when this copy holds only part of the property's data (a resident's or room seeker's view). */
    val partial: Boolean = false,
) {
    fun room(id: String?) = rooms.firstOrNull { it.id == id }
    fun resident(id: String?) = residents.firstOrNull { it.id == id }
    fun ledgerOf(residentId: String) = ledger.filter { it.residentId == residentId }
    val currentResidents get() = residents.filter { it.status != ResidentStatus.CHECKED_OUT }
    fun occupants(roomId: String) = currentResidents.filter { it.roomId == roomId }
    fun reservedBeds(roomId: String) = bookings.count { it.roomId == roomId && it.status == BookingStatus.APPROVED }
    fun freeBeds(room: Room) =
        if (partial) room.freePublic.coerceAtLeast(0)
        else (room.beds - occupants(room.id).size - reservedBeds(room.id)).coerceAtLeast(0)

    /** Copies the derived public numbers (free beds, cheapest rent) into rooms and property. */
    fun withPublicFields(): AppData {
        if (partial || property == null) return this
        val rs = rooms.map { it.copy(freePublic = freeBeds(it)) }
        val listedFree = rs.filter { it.listed }
        return copy(
            rooms = rs,
            property = property.copy(
                freeBeds = listedFree.sumOf { it.freePublic },
                minRent = listedFree.filter { it.freePublic > 0 }.minOfOrNull { it.rent } ?: rs.minOfOrNull { it.rent } ?: 0,
            ),
        )
    }
    /** Beds free for a new admission (an approved booking's own bed counts as free for that booking). */
    fun freeBedsForAdmission(room: Room, bookingId: String?) =
        freeBeds(room) + if (bookings.any { it.id == bookingId && it.roomId == room.id && it.status == BookingStatus.APPROVED }) 1 else 0
}

/** Checkout checklist, taken from the resident checkout form. */
object Checklist {
    data class Item(val key: String, val text: String)
    data class Section(val title: String, val items: List<Item>)

    val sections = listOf(
        Section(
            "Resident & payment clearance", listOf(
                Item("notice", "Checkout notice period served"),
                Item("utilities", "Electricity, AC, food, laundry and other applicable charges settled"),
                Item("dues", "Outstanding dues or penalties settled"),
                Item("deposit", "Security deposit refunded after deductions, if any"),
            )
        ),
        Section(
            "Room & inventory inspection", listOf(
                Item("belongings", "All personal belongings and food items removed"),
                Item("bed", "Bed, mattress, pillow and linen checked"),
                Item("cupboard", "Cupboard, drawers, shelves and keys checked"),
                Item("furniture", "Study table, chair, lights, fan and switches checked"),
                Item("equipment", "AC, remote, geyser and other provided equipment checked"),
                Item("structure", "Walls, doors, windows, locks, curtains and bathroom checked"),
                Item("cleaned", "Room cleaned and handed over in agreed condition"),
                Item("damage", "Damage beyond normal wear and tear checked"),
            )
        ),
        Section(
            "Property & access return", listOf(
                Item("keys", "Room and furniture key returned"),
                Item("access", "Resident removed from access groups"),
            )
        ),
        Section(
            "Final handover", listOf(
                Item("inspection", "Final room inspection completed by staff / manager"),
                Item("confirm", "Resident confirms no personal belongings remain"),
            )
        ),
    )
    val allKeys get() = sections.flatMap { s -> s.items.map { it.key } }
    fun text(key: String) = sections.flatMap { it.items }.firstOrNull { it.key == key }?.text ?: key
}
