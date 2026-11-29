package com.pgmanager.app

import com.pgmanager.app.cloud.FsMap
import com.pgmanager.app.cloud.diff
import com.pgmanager.app.data.Booking
import com.pgmanager.app.data.CheckoutRecord
import com.pgmanager.app.data.Grievance
import com.pgmanager.app.data.LedgerEntry
import com.pgmanager.app.data.Property
import com.pgmanager.app.data.Resident
import com.pgmanager.app.data.Room
import com.pgmanager.app.logic.Ops
import kotlinx.serialization.KSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CloudMappingTest {
    /** Firestore hands numbers back as Long/Double; simulate that before decoding. */
    private fun <T> roundTrip(ser: KSerializer<T>, v: T): T {
        val m = FsMap.encode(ser, v)
        @Suppress("UNCHECKED_CAST")
        val fromServer = fixNumbers(m) as Map<String, Any?>
        return FsMap.decode(ser, fromServer)
    }
    private fun fixNumbers(v: Any?): Any? = when (v) {
        is Int -> v.toLong()
        is Map<*, *> -> v.mapValues { fixNumbers(it.value) }
        is List<*> -> v.map { fixNumbers(it) }
        else -> v
    }

    @Test fun everyEntitySurvivesFirestore() {
        val d = Ops.demo(LocalDate.parse("2026-11-20")).withPublicFields()
        assertEquals(d.property, roundTrip(Property.serializer(), d.property!!))
        d.rooms.forEach { assertEquals(it, roundTrip(Room.serializer(), it)) }
        d.residents.forEach { assertEquals(it, roundTrip(Resident.serializer(), it)) }
        d.ledger.forEach { assertEquals(it, roundTrip(LedgerEntry.serializer(), it)) }
        d.grievances.forEach { assertEquals(it, roundTrip(Grievance.serializer(), it)) }
        d.bookings.forEach { assertEquals(it, roundTrip(Booking.serializer(), it)) }
    }

    @Test fun extraServerFieldsAreIgnored() {
        val e = LedgerEntry(residentId = "r1", date = "2026-11-01", kind = com.pgmanager.app.data.EntryKind.RENT, amount = 7000)
        val m = FsMap.encode(LedgerEntry.serializer(), e); m["residentEmail"] = "a@b.com"; m["amount"] = 7000.0
        assertEquals(e, FsMap.decode(LedgerEntry.serializer(), m))
    }

    @Test fun publicFieldsAreDerived() {
        val d = Ops.demo(LocalDate.parse("2026-11-20")).withPublicFields()
        // 9 beds, 5 residents, 1 approved? no — 1 pending booking: 4 free.
        assertEquals(4, d.property!!.freeBeds)
        assertEquals(5000, d.property!!.minRent)
        val seekerView = d.copy(residents = emptyList(), ledger = emptyList(), partial = true)
        d.rooms.forEach { assertEquals(d.freeBeds(it), seekerView.freeBeds(it)) }
    }

    @Test fun diffFindsOnlyRealChanges() {
        val a = listOf(Room(id = "1", number = "101", type = com.pgmanager.app.data.RoomType.SINGLE, beds = 1, rent = 1, deposit = 1),
            Room(id = "2", number = "102", type = com.pgmanager.app.data.RoomType.SINGLE, beds = 1, rent = 1, deposit = 1))
        val b = listOf(a[0].copy(rent = 2), Room(id = "3", number = "103", type = com.pgmanager.app.data.RoomType.SINGLE, beds = 1, rent = 1, deposit = 1))
        val ch = diff(a, b) { it.id }
        assertEquals(listOf("1", "3"), ch.upserts.map { it.id })
        assertEquals(listOf("2"), ch.deletes)
        assertTrue(diff(a, a) { it.id }.isEmpty)
    }

    @Test fun rentIdsAreStableSoTwoDevicesDontDuplicate() {
        val d = Ops.demo(LocalDate.parse("2026-11-20"))
        val again = Ops.refreshDues(d.copy(ledger = d.ledger.filterNot { it.id.startsWith("rent-") && it.month == "2026-11" }), LocalDate.parse("2026-11-20"))
        assertEquals(d.ledger.map { it.id }.toSet(), again.ledger.map { it.id }.toSet())
    }
}
