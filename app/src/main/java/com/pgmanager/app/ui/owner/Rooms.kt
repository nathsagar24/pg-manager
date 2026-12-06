package com.pgmanager.app.ui.owner

import com.pgmanager.app.ui.tour.TourReport
import com.pgmanager.app.ui.tour.LocalTour
import com.pgmanager.app.ui.tour.tourTarget
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.BookingStatus
import com.pgmanager.app.data.Room
import com.pgmanager.app.data.RoomType
import com.pgmanager.app.logic.Ops
import com.pgmanager.app.ui.LocalNav
import com.pgmanager.app.ui.LocalStore
import com.pgmanager.app.ui.Screen
import com.pgmanager.app.ui.components.AppScaffold
import com.pgmanager.app.ui.components.BookingCard
import com.pgmanager.app.ui.components.Choice
import com.pgmanager.app.ui.components.ConfirmDialog
import com.pgmanager.app.ui.components.EmptyState
import com.pgmanager.app.ui.components.Input
import com.pgmanager.app.ui.components.Panel
import com.pgmanager.app.ui.components.PrimaryButton
import com.pgmanager.app.ui.components.SecondaryButton
import com.pgmanager.app.ui.components.SectionTitle
import com.pgmanager.app.ui.theme.Bad
import com.pgmanager.app.ui.theme.Muted
import com.pgmanager.app.ui.tryUpdate
import com.pgmanager.app.util.dial
import com.pgmanager.app.util.toast
import com.pgmanager.app.util.whatsapp

val amenityOptions = listOf("AC", "Attached bath", "Balcony", "Wi-Fi", "Meals", "Laundry", "Geyser", "Study tables", "Wardrobe", "Power backup", "Housekeeping", "Parking")

@Composable
fun RoomEditScreen(d: AppData, id: String?) {
    val nav = LocalNav.current
    val store = LocalStore.current
    val ctx = LocalContext.current
    val existing = d.room(id)
    var number by remember { mutableStateOf(existing?.number ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: RoomType.DOUBLE) }
    var beds by remember { mutableStateOf((existing?.beds ?: 2).toString()) }
    var rent by remember { mutableStateOf(existing?.rent?.toString() ?: "") }
    var deposit by remember { mutableStateOf(existing?.deposit?.toString() ?: "") }
    var floor by remember { mutableStateOf(existing?.floor ?: "") }
    var gender by remember { mutableStateOf(existing?.gender ?: "Any") }
    var amenities by remember { mutableStateOf(existing?.amenities ?: emptyList()) }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var listed by remember { mutableStateOf(existing?.listed ?: true) }
    var photos by remember { mutableStateOf(existing?.photos ?: emptyList()) }
    var tried by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    val occupied = if (existing != null) d.occupants(existing.id).size else 0
    val dupe = d.rooms.any { it.number.equals(number.trim(), true) && it.id != existing?.id }

    AppScaffold(if (existing == null) "Add room" else "Room ${existing.number}", if (occupied > 0) "$occupied resident(s) staying" else null, onBack = { nav.back() },
        actions = { if (existing != null && occupied == 0) TextButton(onClick = { delete = true }) { Text("Delete", color = Bad) } }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Input(number, { number = it.take(8) }, "Room number", Modifier.weight(1f), error = if (tried && number.isBlank()) "Required" else if (dupe) "Already exists" else null)
                Input(floor, { floor = it }, "Floor", Modifier.weight(1f), placeholder = "Ground")
            }
            Text("Room type", style = MaterialTheme.typography.labelLarge)
            Choice(RoomType.entries.map { it.label }, type.label, { l -> type = RoomType.entries.first { it.label == l }; beds = type.defaultBeds.toString() })
            Input(beds, { beds = it.filter(Char::isDigit).take(2) }, "Number of beds", keyboard = KeyboardType.Number,
                error = when {
                    tried && (beds.toIntOrNull() ?: 0) < 1 -> "At least 1"
                    (beds.toIntOrNull() ?: 0) < occupied -> "$occupied residents are staying here"
                    else -> null
                })
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Input(rent, { rent = it.filter(Char::isDigit).take(7) }, "Rent per bed / month", Modifier.weight(1f), KeyboardType.Number, prefix = "₹ ", error = if (tried && (rent.toLongOrNull() ?: 0) <= 0) "Required" else null)
                Input(deposit, { deposit = it.filter(Char::isDigit).take(7) }, "Deposit", Modifier.weight(1f), KeyboardType.Number, prefix = "₹ ")
            }
            Text("For", style = MaterialTheme.typography.labelLarge)
            Choice(listOf("Any", "Male", "Female"), gender, { gender = it })
            Text("Amenities", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                amenityOptions.forEach { a ->
                    FilterChip(selected = a in amenities, onClick = { amenities = if (a in amenities) amenities - a else amenities + a }, label = { Text(a) })
                }
            }
            Input(description, { description = it }, "Description for people looking for a room", singleLine = false, minLines = 2)
            com.pgmanager.app.ui.components.PhotosEditor(photos, { photos = it }, "Room photos")
            Panel(padding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("List free beds for booking", style = MaterialTheme.typography.titleSmall)
                        Text("Shown under “Looking for a room” when a bed is free", style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                    Switch(listed, { listed = it })
                }
            }
            Spacer(Modifier.height(4.dp))
            PrimaryButton("Save room", {
                tried = true
                val b = beds.toIntOrNull() ?: 0
                val rn = rent.toLongOrNull() ?: 0
                if (number.isBlank() || dupe || b < 1 || b < occupied || rn <= 0) { ctx.toast("Please fix the highlighted fields"); return@PrimaryButton }
                val room = (existing ?: Room(number = "", type = type, beds = 1, rent = 0, deposit = 0)).copy(
                    number = number.trim(), type = type, beds = b, rent = rn, deposit = deposit.toLongOrNull() ?: 0, floor = floor.trim(),
                    gender = gender, amenities = amenities, description = description.trim(), listed = listed, photos = photos,
                )
                store.update { Ops.upsertRoom(it, room) }
                nav.back()
            })
            Spacer(Modifier.height(24.dp))
        }
    }
    if (delete && existing != null) ConfirmDialog("Delete room ${existing.number}?", "This can't be undone.", "Delete", {
        if (store.tryUpdate(ctx) { Ops.deleteRoom(it, existing.id) }) nav.back()
    }, { delete = false })
}

@Composable
fun BookingsScreen(d: AppData) {
    val nav = LocalNav.current
    val store = LocalStore.current
    val ctx = LocalContext.current
    var filter by rememberSaveable { mutableStateOf("New") }
    val tour = LocalTour.current
    TourReport("bookings:$filter")
    var decline by remember { mutableStateOf<String?>(null) }
    var reason by remember { mutableStateOf("") }
    val list = d.bookings.filter {
        when (filter) {
            "New" -> it.status == BookingStatus.PENDING
            "Approved" -> it.status == BookingStatus.APPROVED
            else -> it.status !in setOf(BookingStatus.PENDING, BookingStatus.APPROVED)
        }
    }
    AppScaffold("Booking requests", d.property?.name, onBack = { nav.back() }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Choice(listOf("New", "Approved", "Closed"), filter, { filter = it }) }
            if (list.isEmpty()) item { EmptyState("No requests", "Bookings from people looking for a room show up here.", Icons.Outlined.EventAvailable) }
            items(list, key = { it.id }) { b ->
                BookingCard(d, b) {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { ctx.dial(b.phone) }) { Icon(Icons.Outlined.Call, "Call") }
                        Spacer(Modifier.weight(1f))
                        when (b.status) {
                            BookingStatus.PENDING -> {
                                TextButton(onClick = { decline = b.id }) { Text("Decline", color = Bad) }
                                SecondaryButton("Approve", modifier = Modifier.tourTarget("approve:${b.name}"), onClick = {
                                    // (In the guided demo, skip opening WhatsApp so the tour stays in the app.)
                                    if (store.tryUpdate(ctx) { Ops.setBookingStatus(it, b.id, BookingStatus.APPROVED, "Bed reserved. See you on move-in day!") } && !tour.active)
                                        ctx.whatsapp(b.phone, "Hi ${b.name.split(" ").first()}, your booking at ${d.property?.name} (room ${d.room(b.roomId)?.number}) is approved. Please bring a photo ID for admission on ${com.pgmanager.app.util.Fmt.date(b.moveIn)}.")
                                })
                            }
                            BookingStatus.APPROVED -> {
                                TextButton(onClick = { store.update { Ops.setBookingStatus(it, b.id, BookingStatus.CANCELLED) } }) { Text("Cancel", color = Bad) }
                                SecondaryButton("Start admission", { nav.go(Screen.Admission(bookingId = b.id)) }, Modifier.tourTarget("startadm:${b.name}"))
                            }
                            else -> {}
                        }
                    }
                }
            }
        }
    }
    decline?.let { id ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { decline = null },
            title = { Text("Decline request") },
            text = { Input(reason, { reason = it }, "Reason (shown to the person)") },
            confirmButton = { TextButton(onClick = { store.update { Ops.setBookingStatus(it, id, BookingStatus.REJECTED, reason.ifBlank { "Sorry, the room isn't available." }) }; decline = null; reason = "" }) { Text("Decline") } },
            dismissButton = { TextButton(onClick = { decline = null }) { Text("Cancel") } },
        )
    }
}
