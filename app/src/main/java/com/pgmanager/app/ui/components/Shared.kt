package com.pgmanager.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CallReceived
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.Booking
import com.pgmanager.app.data.BookingStatus
import com.pgmanager.app.data.EntryKind
import com.pgmanager.app.data.Grievance
import com.pgmanager.app.data.GrievanceStatus
import com.pgmanager.app.data.LedgerEntry
import com.pgmanager.app.data.PayStatus
import com.pgmanager.app.data.ResidentStatus
import com.pgmanager.app.data.Room
import com.pgmanager.app.logic.Billing
import com.pgmanager.app.ui.theme.Amber
import com.pgmanager.app.ui.theme.AmberSoft
import com.pgmanager.app.ui.theme.Bad
import com.pgmanager.app.ui.theme.BadSoft
import com.pgmanager.app.ui.theme.Brand
import com.pgmanager.app.ui.theme.BrandSoft
import com.pgmanager.app.ui.theme.Good
import com.pgmanager.app.ui.theme.GoodSoft
import com.pgmanager.app.ui.theme.Info
import com.pgmanager.app.ui.theme.InfoSoft
import com.pgmanager.app.ui.theme.Muted
import com.pgmanager.app.util.Fmt
import java.time.LocalDate

@Composable
fun LedgerRow(e: LedgerEntry, who: String? = null, trailing: @Composable () -> Unit = {}) {
    val debit = Billing.isDebit(e.kind)
    val (icon, tint, bg) = when (e.kind) {
        EntryKind.RENT -> Triple(Icons.Outlined.Home, Brand, BrandSoft)
        EntryKind.LATE_FEE -> Triple(Icons.Outlined.ReportProblem, Bad, BadSoft)
        EntryKind.CHARGE -> Triple(Icons.Outlined.Bolt, com.pgmanager.app.ui.theme.AmberInk, AmberSoft)
        EntryKind.PAYMENT, EntryKind.DEPOSIT_PAID -> Triple(Icons.Outlined.CallReceived, Good, GoodSoft)
        EntryKind.DEPOSIT_DUE -> Triple(Icons.Outlined.Savings, Info, InfoSoft)
        EntryKind.DEPOSIT_REFUND -> Triple(Icons.Outlined.Undo, Info, InfoSoft)
        EntryKind.DEPOSIT_ADJUST, EntryKind.DEPOSIT_DEDUCTION -> Triple(Icons.Outlined.AccountBalance, Muted, com.pgmanager.app.ui.theme.Track)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, tint, bg, 38.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(e.note.ifBlank { e.kind.label }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            val sub = listOfNotNull(who, Fmt.date(e.date), e.method.ifBlank { null }, e.reference.ifBlank { null }).joinToString(" • ")
            Text(sub, style = MaterialTheme.typography.bodySmall, color = Muted)
            if (e.status == PayStatus.PENDING) Pill("Awaiting confirmation", com.pgmanager.app.ui.theme.AmberInk, AmberSoft, Modifier.padding(top = 4.dp))
            if (e.status == PayStatus.REJECTED) Pill("Not received", Bad, BadSoft, Modifier.padding(top = 4.dp))
            trailing()
        }
        Text(
            (if (debit) "" else "+ ") + Fmt.money(e.amount),
            color = when {
                e.status != PayStatus.CONFIRMED -> Muted
                e.kind == EntryKind.PAYMENT || e.kind == EntryKind.DEPOSIT_PAID -> Good
                debit -> MaterialTheme.colorScheme.onSurface
                else -> Muted
            },
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun LedgerList(entries: List<LedgerEntry>, names: Map<String, String>? = null) {
    if (entries.isEmpty()) { EmptyState("No entries yet", "Rent, payments and charges will show up here."); return }
    Panel(padding = 12.dp) {
        entries.sortedWith(compareByDescending<LedgerEntry> { it.date }.thenByDescending { it.kind.ordinal }).forEachIndexed { i, e ->
            if (i > 0) Divider()
            LedgerRow(e, names?.get(e.residentId))
        }
    }
}

@Composable
fun statusColors(s: GrievanceStatus) = when (s) {
    GrievanceStatus.OPEN -> Bad to BadSoft
    GrievanceStatus.IN_PROGRESS -> com.pgmanager.app.ui.theme.AmberInk to AmberSoft
    GrievanceStatus.RESOLVED -> Good to GoodSoft
}

@Composable
fun ResidentStatusPill(s: ResidentStatus) = when (s) {
    ResidentStatus.ACTIVE -> Pill(s.label, Good, GoodSoft)
    ResidentStatus.NOTICE -> Pill(s.label, com.pgmanager.app.ui.theme.AmberInk, AmberSoft)
    ResidentStatus.CHECKED_OUT -> Pill(s.label, Muted, com.pgmanager.app.ui.theme.Track)
}

@Composable
fun BookingStatusPill(s: BookingStatus) = when (s) {
    BookingStatus.PENDING -> Pill(s.label, com.pgmanager.app.ui.theme.AmberInk, AmberSoft)
    BookingStatus.APPROVED -> Pill(s.label, Good, GoodSoft)
    BookingStatus.ADMITTED -> Pill(s.label, Brand, BrandSoft)
    else -> Pill(s.label, Muted, com.pgmanager.app.ui.theme.Track)
}

@Composable
fun GrievanceCard(g: Grievance, who: String?, onClick: () -> Unit) {
    val (fg, bg) = statusColors(g.status)
    Panel(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(g.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.weight(1f))
            if (g.priority == "High") Pill("High", Bad, BadSoft, Modifier.padding(end = 6.dp))
            Pill(g.status.label, fg, bg)
        }
        Text(g.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
        Text(g.description, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 2)
        Text(
            listOfNotNull(who, Fmt.dateTime(g.createdAt), if (g.updates.isNotEmpty()) "${g.updates.size} update(s)" else null).joinToString(" • "),
            style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
fun RoomCard(d: AppData, room: Room, showOccupancy: Boolean, onClick: () -> Unit, footer: @Composable () -> Unit = {}) {
    val free = d.freeBeds(room)
    val occupied = d.occupants(room.id).size
    Panel(onClick = onClick) {
        if (!showOccupancy) CoverPhoto(room.photos, Modifier.fillMaxWidth().height(150.dp).padding(bottom = 12.dp).clip(RoundedCornerShape(14.dp)), roomArt(room))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(BrandSoft).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(room.number, color = Brand, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("${room.type.label} • ${room.beds} bed${if (room.beds > 1) "s" else ""}", style = MaterialTheme.typography.titleSmall)
                Text(listOf(room.floor.ifBlank { null }?.let { "$it floor" }, room.gender.takeIf { it != "Any" }?.let { "$it only" }).filterNotNull().joinToString(" • ").ifBlank { "—" }, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Fmt.money(room.rent), fontWeight = FontWeight.Bold)
                Text("per month", style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
        if (room.amenities.isNotEmpty()) {
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                room.amenities.forEach { Pill(it, Muted, com.pgmanager.app.ui.theme.Track) }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (showOccupancy) {
            LinearProgressIndicator(
                progress = { if (room.beds == 0) 0f else occupied.toFloat() / room.beds },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = if (free == 0) Amber else Brand, trackColor = com.pgmanager.app.ui.theme.Track,
            )
            Row(Modifier.padding(top = 6.dp)) {
                Text("$occupied of ${room.beds} occupied", style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.weight(1f))
                when {
                    free > 0 && room.listed -> Pill("$free free • listed", Good, GoodSoft)
                    free > 0 -> Pill("$free free • not listed", com.pgmanager.app.ui.theme.AmberInk, AmberSoft)
                    else -> Pill("Full", Muted, com.pgmanager.app.ui.theme.Track)
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill(if (free == 1) "1 bed available" else "$free beds available", Good, GoodSoft)
                Spacer(Modifier.width(8.dp))
                Text("Deposit ${Fmt.money(room.deposit)}", style = MaterialTheme.typography.bodySmall, color = Muted)
            }
        }
        footer()
    }
}

@Composable
fun BookingCard(d: AppData, b: Booking, actions: @Composable () -> Unit = {}) {
    val room = d.room(b.roomId)
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(b.name, null, 40.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(b.name, style = MaterialTheme.typography.titleMedium)
                Text("Room ${room?.number ?: "?"} • ${room?.type?.label ?: ""}", style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            BookingStatusPill(b.status)
        }
        Spacer(Modifier.height(8.dp))
        KeyValue("Move-in", Fmt.date(b.moveIn))
        KeyValue("Stay", "${b.stayMonths} months")
        KeyValue("Phone", "+91 ${b.phone}")
        if (b.occupation.isNotBlank()) KeyValue("Occupation", b.occupation)
        if (b.message.isNotBlank()) Text("“${b.message}”", style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 4.dp))
        if (b.ownerNote.isNotBlank()) Text("Owner: ${b.ownerNote}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        actions()
    }
}

/** Dialog to record money received (owner) — rent/dues or deposit. */
@Composable
fun RecordPaymentDialog(suggested: Long, depositDue: Long, onDismiss: () -> Unit, onSave: (kind: EntryKind, amount: Long, method: String, ref: String, date: LocalDate) -> Unit) {
    var toward by remember { mutableStateOf(if (suggested <= 0 && depositDue > 0) "Deposit" else "Rent / dues") }
    var amount by remember { mutableStateOf((if (toward == "Deposit") depositDue else suggested).coerceAtLeast(0).let { if (it == 0L) "" else it.toString() }) }
    var method by remember { mutableStateOf("Cash") }
    var ref by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Choice(listOf("Rent / dues", "Deposit"), toward, {
                    toward = it
                    val v = if (it == "Deposit") depositDue else suggested
                    amount = if (v > 0) v.toString() else ""
                })
                Input(amount, { amount = it.filter(Char::isDigit).take(7) }, "Amount", keyboard = KeyboardType.Number, prefix = "₹ ")
                Choice(listOf("Cash", "UPI", "Bank transfer"), method, { method = it })
                Input(ref, { ref = it }, "Reference / UTR (optional)")
                DateField("Received on", date, { date = it })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = amount.toLongOrNull() ?: 0
                if (a > 0) { onSave(if (toward == "Deposit") EntryKind.DEPOSIT_PAID else EntryKind.PAYMENT, a, method, ref.trim(), LocalDate.parse(date)); onDismiss() }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun AddChargeDialog(onDismiss: () -> Unit, onSave: (label: String, amount: Long) -> Unit) {
    var type by remember { mutableStateOf("Electricity") }
    var label by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a charge") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Choice(listOf("Electricity", "AC", "Food", "Laundry", "Damage", "Other"), type, { type = it })
                Input(label, { label = it }, "Description (optional)")
                Input(amount, { amount = it.filter(Char::isDigit).take(7) }, "Amount", keyboard = KeyboardType.Number, prefix = "₹ ")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = amount.toLongOrNull() ?: 0
                if (a > 0) { onSave(if (label.isBlank()) "$type charges" else "$type: ${label.trim()}", a); onDismiss() }
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

fun roomArt(room: Room) = if (room.beds <= 1) Art.SINGLE else Art.SHARED
