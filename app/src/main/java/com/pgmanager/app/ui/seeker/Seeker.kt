package com.pgmanager.app.ui.seeker

import com.pgmanager.app.ui.tour.ARJUN_PHONE
import com.pgmanager.app.ui.tour.ARJUN
import com.pgmanager.app.ui.tour.TourFill
import com.pgmanager.app.ui.tour.tourTarget
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.Booking
import com.pgmanager.app.data.BookingStatus
import com.pgmanager.app.logic.Billing
import com.pgmanager.app.logic.Ops
import com.pgmanager.app.logic.Validate
import com.pgmanager.app.ui.LocalNav
import com.pgmanager.app.ui.LocalStore
import com.pgmanager.app.ui.Screen
import com.pgmanager.app.ui.components.AppScaffold
import com.pgmanager.app.ui.components.BookingCard
import com.pgmanager.app.ui.components.Choice
import com.pgmanager.app.ui.components.DateField
import com.pgmanager.app.ui.components.EmptyState
import com.pgmanager.app.ui.components.Input
import com.pgmanager.app.ui.components.KeyValue
import com.pgmanager.app.ui.components.Panel
import com.pgmanager.app.ui.components.Pill
import com.pgmanager.app.ui.components.PrimaryButton
import com.pgmanager.app.ui.components.RoomCard
import com.pgmanager.app.ui.components.SecondaryButton
import com.pgmanager.app.ui.components.SectionTitle
import com.pgmanager.app.ui.theme.Brand
import com.pgmanager.app.ui.theme.BrandDark
import com.pgmanager.app.ui.theme.Good
import com.pgmanager.app.ui.theme.GoodSoft
import com.pgmanager.app.ui.theme.Muted
import com.pgmanager.app.ui.tryUpdate
import com.pgmanager.app.util.Fmt
import com.pgmanager.app.util.dial
import com.pgmanager.app.util.toast
import java.time.LocalDate
import kotlinx.coroutines.launch
import com.pgmanager.app.ui.LocalSession

private fun prefs(ctx: Context) = ctx.getSharedPreferences("session", Context.MODE_PRIVATE)
private fun seekerPhone(ctx: Context) = prefs(ctx).getString("seekerPhone", "") ?: ""

@Composable
fun VacanciesScreen(d: AppData) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val p = d.property ?: return
    var type by rememberSaveable { mutableStateOf("All") }
    var budget by rememberSaveable { mutableStateOf("Any") }
    val rooms = d.rooms.filter { it.listed && d.freeBeds(it) > 0 }
        .filter { type == "All" || it.type.label == type }
        .filter {
            when (budget) {
                "Under ₹6k" -> it.rent < 6000
                "₹6k–8k" -> it.rent in 6000..8000
                "₹8k+" -> it.rent > 8000
                else -> true
            }
        }
        .sortedBy { it.rent }
    val store = LocalStore.current
    val hasBookings = if (store.isCloud) com.pgmanager.app.cloud.Cloud.user != null && d.bookings.isNotEmpty() else seekerPhone(ctx).isNotBlank()
    AppScaffold("Rooms available", p.name, onBack = { nav.back() }, actions = {
        if (hasBookings) TextButton(onClick = { nav.go(Screen.MyBookings) }) { Text("My bookings") }
    }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (p.photos.isNotEmpty()) item { com.pgmanager.app.ui.components.PhotoGallery(p.photos, 200.dp) }
            item {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Brand).padding(18.dp)) {
                    Column {
                        Text(p.name, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                            Icon(Icons.Outlined.LocationOn, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(end = 4.dp))
                            Text(listOf(p.address, p.city).filter { it.isNotBlank() }.joinToString(", "), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            "Rent due by the ${p.rentDueDay}${Billing.ordinal(p.rentDueDay)} • ${p.noticeDays} days notice • ${p.lockInMonths} month lock-in",
                            color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
            item {
                Choice(listOf("All", "Single", "Double", "Triple", "Dormitory"), type, { type = it })
                Spacer(Modifier.height(6.dp))
                Choice(listOf("Any", "Under ₹6k", "₹6k–8k", "₹8k+"), budget, { budget = it })
            }
            if (rooms.isEmpty()) item { EmptyState("No rooms available", "Every bed is taken right now. Check back soon or call ${p.phone}.", Icons.Outlined.Bed) }
            items(rooms, key = { it.id }) { room -> RoomCard(d, room, showOccupancy = false, onClick = { nav.go(Screen.RoomDetail(room.id)) }, modifier = Modifier.tourTarget("room:${room.number}")) }
        }
    }
}

@Composable
fun RoomDetailScreen(d: AppData, id: String) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val room = d.room(id) ?: return
    val p = d.property!!
    val free = d.freeBeds(room)
    AppScaffold("Room ${room.number}", "${room.type.label} • ${p.name}", onBack = { nav.back() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            com.pgmanager.app.ui.components.PhotoGallery(room.photos, 240.dp)
            Panel {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(Fmt.money(room.rent), style = MaterialTheme.typography.headlineMedium)
                    Text(" / month per bed", color = Muted, modifier = Modifier.padding(bottom = 4.dp))
                }
                Pill(if (free > 0) "$free of ${room.beds} beds available" else "Full", Good, GoodSoft, Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(8.dp))
                KeyValue("Security deposit", Fmt.money(room.deposit))
                KeyValue("Room type", "${room.type.label} (${room.beds} bed${if (room.beds > 1) "s" else ""})")
                if (room.floor.isNotBlank()) KeyValue("Floor", room.floor)
                KeyValue("For", room.gender)
                if (room.description.isNotBlank()) Text(room.description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
            }
            if (room.amenities.isNotEmpty()) Panel {
                SectionTitle("Amenities")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    room.amenities.forEach { a ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CheckCircle, null, tint = Brand, modifier = Modifier.padding(end = 4.dp))
                            Text(a)
                        }
                    }
                }
            }
            Panel {
                SectionTitle("House rules")
                p.rules.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp)) }
            }
            PrimaryButton("Request to book", { nav.go(Screen.BookRoom(room.id)) }, Modifier.tourTarget("book"), enabled = free > 0, icon = Icons.Outlined.BookmarkBorder)
            SecondaryButton("Call ${p.name}", { ctx.dial(p.phone) }, Modifier.fillMaxWidth(), Icons.Outlined.Call)
        }
    }
}

@Composable
fun BookRoomScreen(d: AppData, roomId: String) {
    val nav = LocalNav.current
    val store = LocalStore.current
    val ctx = LocalContext.current
    val room = d.room(roomId) ?: return
    val session = com.pgmanager.app.ui.LocalSession.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val cloudUser = com.pgmanager.app.cloud.Cloud.user
    var name by remember { mutableStateOf(cloudUser?.displayName ?: "") }
    var phone by remember { mutableStateOf(seekerPhone(ctx)) }
    var email by remember { mutableStateOf("") }
    var occupation by remember { mutableStateOf("Student") }
    var moveIn by remember { mutableStateOf(LocalDate.now().plusDays(3).toString()) }
    var months by remember { mutableStateOf("6") }
    var msg by remember { mutableStateOf("") }
    var tried by remember { mutableStateOf(false) }
    TourFill("booking") {
        name = ARJUN; phone = ARJUN_PHONE; occupation = "Student"; moveIn = LocalDate.now().toString(); months = "10"
        msg = "Joining an MBA at Gauhati University, looking for a double room."
    }
    AppScaffold("Book room ${room.number}", "${room.type.label} • ${Fmt.money(room.rent)}/month", onBack = { nav.back() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("The owner will review your request and contact you. You'll complete the admission form with your ID when you move in.", style = MaterialTheme.typography.bodySmall, color = Muted)
            Input(name, { name = it }, "Your full name", error = if (tried && name.isBlank()) "Required" else null)
            Input(phone, { phone = it }, "Mobile number", keyboard = KeyboardType.Phone, prefix = "+91 ", error = if (tried && !Validate.phone(phone)) "Enter a valid mobile number" else null)
            if (!store.isCloud) Input(email, { email = it }, "Email (optional)", keyboard = KeyboardType.Email)
            Choice(listOf("Student", "Working", "Other"), occupation, { occupation = it })
            DateField("Move-in date", moveIn, { moveIn = it }, error = if (tried && LocalDate.parse(moveIn).isBefore(LocalDate.now())) "Pick a future date" else null)
            Input(months, { months = it.filter(Char::isDigit).take(2) }, "How many months will you stay?", keyboard = KeyboardType.Number)
            Input(msg, { msg = it }, "Message to the owner (optional)", singleLine = false, minLines = 2)
            Spacer(Modifier.height(6.dp))
            if (store.isCloud && cloudUser == null) {
                PrimaryButton("Sign in with Google to book", {
                    scope.launch {
                        val err = com.pgmanager.app.ui.googleSignIn(ctx as android.app.Activity)
                        if (!err.isNullOrEmpty()) ctx.toast("Sign-in failed: $err")
                        if (err == null) {
                            // Re-open this PG with the signed-in account so the request is linked to it.
                            session.use(com.pgmanager.app.cloud.CloudStore(com.pgmanager.app.cloud.Scope.Seeker(d.property!!.id, com.pgmanager.app.cloud.Cloud.user!!.uid)))
                        }
                    }
                })
                return@Column
            }
            PrimaryButton("Send booking request", modifier = Modifier.tourTarget("sendbooking"), onClick = {
                tried = true
                if (name.isBlank() || !Validate.phone(phone) || LocalDate.parse(moveIn).isBefore(LocalDate.now())) return@PrimaryButton
                val ok = store.tryUpdate(ctx) {
                    Ops.book(it, Booking(
                        roomId = room.id, name = name.trim(), phone = phone, email = (cloudUser?.email ?: email).trim(), occupation = occupation, moveIn = moveIn,
                        stayMonths = months.toIntOrNull() ?: 6, message = msg.trim(), createdAt = Ops.now(), seekerUid = cloudUser?.uid ?: "",
                    ))
                }
                if (ok) {
                    prefs(ctx).edit().putString("seekerPhone", Validate.normalizePhone(phone)).apply()
                    ctx.toast("Request sent!")
                    nav.replace(Screen.MyBookings)
                }
            })
        }
    }
}

@Composable
fun MyBookingsScreen(d: AppData) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val store = LocalStore.current
    val phone = seekerPhone(ctx)
    val uid = com.pgmanager.app.cloud.Cloud.user?.uid
    val mine = if (store.isCloud) d.bookings.filter { it.seekerUid == uid } else d.bookings.filter { it.phone == phone }
    AppScaffold("My booking requests", if (store.isCloud) d.property?.name else "+91 $phone", onBack = { nav.back() }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (mine.isEmpty()) item { EmptyState("No requests yet", "Pick a room to request a booking.") }
            items(mine, key = { it.id }) { b ->
                BookingCard(d, b) {
                    val hint = when (b.status) {
                        BookingStatus.PENDING -> "Waiting for the owner to respond."
                        BookingStatus.APPROVED -> "Your bed is reserved. Bring a photo ID on move-in day to complete admission."
                        BookingStatus.ADMITTED -> "Welcome! Sign in as a resident with this number."
                        else -> ""
                    }
                    if (hint.isNotBlank()) Text(hint, style = MaterialTheme.typography.bodySmall, color = Good, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp))
                    if (b.status == BookingStatus.PENDING || b.status == BookingStatus.APPROVED)
                        TextButton(onClick = { store.update { Ops.setBookingStatus(it, b.id, BookingStatus.CANCELLED) } }) { Text("Cancel request") }
                }
            }
            item { SecondaryButton("See all rooms", { nav.home(); nav.go(if (store.isCloud) Screen.Marketplace else Screen.Vacancies) }, Modifier.fillMaxWidth()) }
        }
    }
}
