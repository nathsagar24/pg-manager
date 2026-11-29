package com.pgmanager.app.cloud

import android.util.Log
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.WriteBatch
import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.Booking
import com.pgmanager.app.data.CheckoutRecord
import com.pgmanager.app.data.EntryKind
import com.pgmanager.app.data.Grievance
import com.pgmanager.app.data.LedgerEntry
import com.pgmanager.app.data.Property
import com.pgmanager.app.data.Resident
import com.pgmanager.app.data.Room
import com.pgmanager.app.data.Store
import com.pgmanager.app.logic.Ops
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.KSerializer
import java.time.LocalDate

/** Which slice of a property this device works with. */
sealed interface Scope {
    val pid: String
    data class Owner(override val pid: String) : Scope
    data class ResidentOf(override val pid: String, val email: String) : Scope
    data class Seeker(override val pid: String, val uid: String?) : Scope
}

/**
 * A property's data in Firestore, as one [AppData]. Screens keep using the same pure [Ops] functions:
 * [update] works out what changed and writes only those documents. Firestore applies writes to its
 * local cache at once (works offline) and syncs when online. Images are written with their local path
 * first and swapped for a Storage path once uploaded.
 *
 * Layout:
 *   properties/{pid}                                  property (public)
 *   properties/{pid}/rooms/{id}                       public
 *   properties/{pid}/residents|ledger|grievances|bookings|checkouts/{id}
 *   memberships/{email}/links/{residentId}            lets a resident find their PG at sign-in
 *   users/{uid}/bookingRefs/{bookingId}               a room seeker's requests across PGs
 */
class CloudStore(val scope: Scope) : Store() {
    private val db = Cloud.db
    private val prop: DocumentReference = db.collection("properties").document(scope.pid)
    private val owner = scope is Scope.Owner
    private val residentEmail = (scope as? Scope.ResidentOf)?.email

    private var base = AppData(partial = !owner)
    private val state = MutableStateFlow(base)
    override val data: StateFlow<AppData> = state
    private val readyFlow = MutableStateFlow(false)
    override val ready: StateFlow<Boolean> = readyFlow
    val error = MutableStateFlow<String?>(null)
    override val isCloud get() = true

    private val regs = mutableListOf<ListenerRegistration>()
    private val arrived = mutableSetOf<String>()
    private val needed = mutableSetOf<String>()

    init { listen() }

    private fun <T> listenList(key: String, q: Query, ser: KSerializer<T>, idOf: (T) -> String, withId: (T, String) -> T, apply: (AppData, List<T>) -> AppData) {
        needed += key
        regs += q.addSnapshotListener { snap, e ->
            if (e != null) { Log.w("PGCloud", "$key: ${e.message}"); error.value = e.message; arrived += key; emit(); return@addSnapshotListener }
            val list = snap!!.documents.mapNotNull { d ->
                d.data?.let { runCatching { withId(FsMap.decode(ser, it), d.id) }.onFailure { x -> Log.w("PGCloud", "decode $key/${d.id}", x) }.getOrNull() }
            }
            synchronized(this) { base = apply(base, list); arrived += key }
            emit()
        }
    }

    private fun listen() {
        needed += "property"
        regs += prop.addSnapshotListener { snap, e ->
            if (e != null) { error.value = e.message; arrived += "property"; emit(); return@addSnapshotListener }
            val p = snap?.data?.let { FsMap.decode(Property.serializer(), it).copy(id = scope.pid) }
            synchronized(this) { base = base.copy(property = p); arrived += "property" }
            emit()
        }
        listenList("rooms", prop.collection("rooms"), Room.serializer(), { it.id }, { r, id -> r.copy(id = id) }) { d, l -> d.copy(rooms = l) }
        when (val s = scope) {
            is Scope.Owner -> {
                listenList("residents", prop.collection("residents"), Resident.serializer(), { it.id }, { r, id -> r.copy(id = id) }) { d, l -> d.copy(residents = l) }
                listenList("ledger", prop.collection("ledger"), LedgerEntry.serializer(), { it.id }, { r, id -> r.copy(id = id) }) { d, l -> d.copy(ledger = l) }
                listenList("grievances", prop.collection("grievances"), Grievance.serializer(), { it.id }, { r, id -> r.copy(id = id) }) { d, l -> d.copy(grievances = l.sortedByDescending { it.createdAt }) }
                listenList("bookings", prop.collection("bookings"), Booking.serializer(), { it.id }, { r, id -> r.copy(id = id) }) { d, l -> d.copy(bookings = l.sortedByDescending { it.createdAt }) }
                listenList("checkouts", prop.collection("checkouts"), CheckoutRecord.serializer(), { it.id }, { r, id -> r.copy(id = id) }) { d, l -> d.copy(checkouts = l) }
            }
            is Scope.ResidentOf -> {
                listenList("residents", prop.collection("residents").whereEqualTo("email", s.email), Resident.serializer(), { it.id }, { r, id -> r.copy(id = id) }) { d, l -> d.copy(residents = l) }
                listenList("ledger", prop.collection("ledger").whereEqualTo("residentEmail", s.email), LedgerEntry.serializer(), { it.id }, { r, id -> r.copy(id = id) }) { d, l -> d.copy(ledger = l) }
                listenList("grievances", prop.collection("grievances").whereEqualTo("residentEmail", s.email), Grievance.serializer(), { it.id }, { r, id -> r.copy(id = id) }) { d, l -> d.copy(grievances = l.sortedByDescending { it.createdAt }) }
                listenList("checkouts", prop.collection("checkouts").whereEqualTo("residentEmail", s.email), CheckoutRecord.serializer(), { it.id }, { r, id -> r.copy(id = id) }) { d, l -> d.copy(checkouts = l) }
            }
            is Scope.Seeker -> if (s.uid != null) {
                listenList("bookings", prop.collection("bookings").whereEqualTo("seekerUid", s.uid), Booking.serializer(), { it.id }, { r, id -> r.copy(id = id) }) { d, l -> d.copy(bookings = l.sortedByDescending { it.createdAt }) }
            }
        }
    }

    private fun emit() {
        val b = synchronized(this) { base }
        // A resident sees this month's rent and late fees even before the owner's app has added them.
        state.value = if (residentEmail != null) Ops.refreshDues(b, LocalDate.now()) else b
        if (arrived.containsAll(needed)) readyFlow.value = true
    }

    override fun update(change: (AppData) -> AppData) {
        val cur = state.value
        var next = change(cur)
        if (owner) next = next.withPublicFields()
        if (next == cur) return
        write(cur, next)
        synchronized(this) {
            base = if (residentEmail != null) {
                // Keep generated rent lines out of the stored copy; emit() regenerates them.
                val stored = base.ledger.map { it.id }.toSet()
                next.copy(ledger = next.ledger.filter { it.id in stored || !(it.kind == EntryKind.RENT || it.kind == EntryKind.LATE_FEE) })
            } else next
        }
        emit()
    }

    private class Upload(val ref: DocumentReference, val field: String, val local: String, val remote: String)
    /** A list of photos where some are still local files: upload those, then save the whole list. */
    private class ListUpload(val ref: DocumentReference, val field: String, val paths: List<String>, val remoteDir: String)

    private fun write(old: AppData, new: AppData) {
        val ops = mutableListOf<(WriteBatch) -> Unit>()
        val uploads = mutableListOf<Upload>()
        val listUploads = mutableListOf<ListUpload>()
        val pid = scope.pid
        fun emailOf(residentId: String) = (new.resident(residentId) ?: old.resident(residentId))?.email?.lowercase() ?: ""
        fun local(p: String?) = p != null && p.startsWith("/")
        fun name(p: String) = p.substringAfterLast('/')

        if (owner && new.property != null && new.property != old.property) {
            val m = FsMap.encode(Property.serializer(), new.property.copy(id = pid, ownerUid = new.property.ownerUid.ifBlank { Cloud.user?.uid ?: "" }))
            ops += { it.set(prop, m) }
            if (new.property.photos.any { local(it) }) listUploads += ListUpload(prop, "photos", new.property.photos, "properties/$pid/photos")
        }

        fun <T> coll(name: String, oldL: List<T>, newL: List<T>, ser: KSerializer<T>, idOf: (T) -> String, allowed: Boolean, keep: (T) -> Boolean = { true }, extra: (T, MutableMap<String, Any?>) -> Unit = { _, _ -> }) {
            if (!allowed) return
            val ch = diff(oldL.filter(keep), newL.filter(keep), idOf)
            ch.upserts.forEach { item ->
                val ref = prop.collection(name).document(idOf(item))
                val m = FsMap.encode(ser, item); extra(item, m)
                ops += { it.set(ref, m) }
            }
            ch.deletes.forEach { id -> val ref = prop.collection(name).document(id); ops += { it.delete(ref) } }
        }

        coll("rooms", old.rooms, new.rooms, Room.serializer(), { it.id }, owner) { r, _ ->
            if (r.photos.any { local(it) }) listUploads += ListUpload(prop.collection("rooms").document(r.id), "photos", r.photos, "properties/$pid/rooms/${r.id}")
        }
        coll("residents", old.residents, new.residents, Resident.serializer(), { it.id }, owner || residentEmail != null) { r, m ->
            m["email"] = r.email.lowercase()
            val ref = prop.collection("residents").document(r.id)
            listOf("photo" to r.photo, "idFront" to r.idFront, "idBack" to r.idBack, "otherDoc" to r.otherDoc,
                "residentSignature" to r.residentSignature, "ownerSignature" to r.ownerSignature).forEach { (f, p) ->
                if (local(p)) uploads += Upload(ref, f, p!!, "properties/$pid/residents/${r.id}/${name(p)}")
            }
            if (owner && r.email.isNotBlank() && old.resident(r.id)?.let { it.email != r.email || it.status != r.status || it.roomId != r.roomId } != false) {
                val link = db.collection("memberships").document(r.email.lowercase()).collection("links").document(r.id)
                val lm = FsMap.encode(Cloud.Link.serializer(), Cloud.Link(pid, r.id, new.property?.name ?: "", r.fullName, new.room(r.roomId)?.number ?: ""))
                ops += { it.set(link, lm) }
            }
        }
        val residentLedger = { e: LedgerEntry -> e.kind == EntryKind.PAYMENT || e.kind == EntryKind.DEPOSIT_PAID }
        coll("ledger", old.ledger, new.ledger, LedgerEntry.serializer(), { it.id }, owner || residentEmail != null, keep = { owner || residentLedger(it) }) { e, m ->
            m["residentEmail"] = emailOf(e.residentId)
        }
        coll("grievances", old.grievances, new.grievances, Grievance.serializer(), { it.id }, owner || residentEmail != null) { g, m ->
            m["residentEmail"] = emailOf(g.residentId)
            if (local(g.photo)) uploads += Upload(prop.collection("grievances").document(g.id), "photo", g.photo!!, "properties/$pid/grievances/${g.id}/${name(g.photo)}")
        }
        coll("checkouts", old.checkouts, new.checkouts, CheckoutRecord.serializer(), { it.id }, owner) { c, m ->
            m["residentEmail"] = emailOf(c.residentId)
            val ref = prop.collection("checkouts").document(c.id)
            listOf("residentSignature" to c.residentSignature, "ownerSignature" to c.ownerSignature).forEach { (f, p) ->
                if (local(p)) uploads += Upload(ref, f, p!!, "properties/$pid/residents/${c.residentId}/${name(p)}")
            }
        }
        val seekerUid = (scope as? Scope.Seeker)?.uid
        coll("bookings", old.bookings, new.bookings, Booking.serializer(), { it.id }, owner || seekerUid != null, keep = { owner || it.seekerUid == seekerUid }) { b, m ->
            if (seekerUid != null && old.bookings.none { it.id == b.id }) {
                val ref = db.collection("users").document(seekerUid).collection("bookingRefs").document(b.id)
                val rm = FsMap.encode(Cloud.BookingRef.serializer(), Cloud.BookingRef(pid, b.id, new.property?.name ?: "", new.room(b.roomId)?.number ?: "", b.createdAt))
                ops += { it.set(ref, rm) }
            }
        }

        if (ops.isEmpty()) return
        // Firestore applies each batch to the local cache immediately; commits sync in the background.
        val commits = ops.chunked(400).map { chunk -> db.batch().also { b -> chunk.forEach { op -> op(b) } }.commit() }
        commits.forEach { t -> t.addOnFailureListener { e -> Log.w("PGCloud", "write failed", e); error.value = "Couldn't save: ${e.message}" } }
        if (uploads.isNotEmpty() || listUploads.isNotEmpty()) Cloud.background.launch {
            try { commits.forEach { it.await() } } catch (e: Exception) { return@launch }
            for (lu in listUploads) try {
                val done = lu.paths.map { p -> if (local(p)) Cloud.upload(p, "${lu.remoteDir}/${name(p)}") else p }
                lu.ref.set(mapOf(lu.field to done), SetOptions.merge()).await()
            } catch (e: Exception) {
                Log.w("PGCloud", "photo upload failed", e); error.value = "Couldn't upload a photo: ${e.message}"
            }
            for (u in uploads) try {
                val gs = Cloud.upload(u.local, u.remote)
                u.ref.set(mapOf(u.field to gs), SetOptions.merge()).await()
            } catch (e: Exception) {
                Log.w("PGCloud", "upload failed ${u.remote}", e); error.value = "Couldn't upload a document: ${e.message}"
            }
        }
    }

    override fun close() {
        regs.forEach { it.remove() }
        regs.clear()
    }
}
