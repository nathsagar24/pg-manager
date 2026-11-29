package com.pgmanager.app.ui.owner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.CurrencyRupee
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.BookingStatus
import com.pgmanager.app.data.EntryKind
import com.pgmanager.app.data.GrievanceStatus
import com.pgmanager.app.data.LedgerEntry
import com.pgmanager.app.data.PayStatus
import com.pgmanager.app.data.Property
import com.pgmanager.app.data.ResidentStatus
import com.pgmanager.app.logic.Billing
import com.pgmanager.app.logic.Ops
import com.pgmanager.app.ui.LocalNav
import com.pgmanager.app.ui.LocalStore
import com.pgmanager.app.ui.PropertyForm
import com.pgmanager.app.ui.Screen
import com.pgmanager.app.ui.components.AppScaffold
import com.pgmanager.app.ui.components.Avatar
import com.pgmanager.app.ui.components.Choice
import com.pgmanager.app.ui.components.ConfirmDialog
import com.pgmanager.app.ui.components.Divider
import com.pgmanager.app.ui.components.EmptyState
import com.pgmanager.app.ui.components.GrievanceCard
import com.pgmanager.app.ui.components.Input
import com.pgmanager.app.ui.components.LedgerRow
import com.pgmanager.app.ui.components.Panel
import com.pgmanager.app.ui.components.Pill
import com.pgmanager.app.ui.components.ResidentStatusPill
import com.pgmanager.app.ui.components.RoomCard
import com.pgmanager.app.ui.components.SecondaryButton
import com.pgmanager.app.ui.components.SectionTitle
import com.pgmanager.app.ui.components.StatTile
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
import com.pgmanager.app.util.whatsapp
import java.time.YearMonth

private data class Tab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("Home", Icons.Outlined.Home),
    Tab("Residents", Icons.Outlined.Groups),
    Tab("Rooms", Icons.Outlined.MeetingRoom),
    Tab("Money", Icons.Outlined.CurrencyRupee),
    Tab("Issues", Icons.Outlined.ReportProblem),
)

@Composable
fun OwnerHome(data: AppData) {
    val nav = LocalNav.current
    var tab by rememberSaveable { mutableStateOf(0) }
    val p = data.property ?: return
    AppScaffold(
        title = if (tab == 0) p.name else tabs[tab].label,
        subtitle = if (tab == 0) "Owner dashboard" else p.name,
        actions = {
            IconButton(onClick = { nav.go(Screen.Settings) }) { Icon(Icons.Outlined.Settings, "Settings") }
            IconButton(onClick = { nav.reset(Screen.Welcome) }) { Icon(Icons.AutoMirrored.Outlined.Logout, "Sign out") }
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(t.icon, null) }, label = { Text(t.label) },
                        modifier = Modifier.testTag("tab:${t.label}"),
                        colors = NavigationBarItemDefaults.colors(indicatorColor = BrandSoft, selectedIconColor = Brand, selectedTextColor = Brand),
                    )
                }
            }
        },
        fab = {
            when (tab) {
                0, 1 -> ExtendedFloatingActionButton(
                    onClick = { nav.go(Screen.Admission()) }, icon = { Icon(Icons.Outlined.PersonAdd, null) }, text = { Text("New admission") },
                    containerColor = Brand, contentColor = Color.White, modifier = Modifier.testTag("fab"),
                )
                2 -> ExtendedFloatingActionButton(
                    onClick = { nav.go(Screen.RoomEdit()) }, icon = { Icon(Icons.Outlined.Add, null) }, text = { Text("Add room") },
                    containerColor = Brand, contentColor = Color.White, modifier = Modifier.testTag("fab"),
                )
                else -> {}
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> Dashboard(data, p) { tab = it }
                1 -> ResidentsTab(data)
                2 -> RoomsTab(data)
                3 -> MoneyTab(data)
                4 -> IssuesTab(data)
            }
        }
    }
}

private val listPad = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp)

@Composable
private fun Dashboard(d: AppData, p: Property, goTab: (Int) -> Unit) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val current = d.currentResidents
    val beds = d.rooms.sumOf { it.beds }
    val ym = YearMonth.now().toString()
    val collected = d.ledger.filter { it.status == PayStatus.CONFIRMED && (it.kind == EntryKind.PAYMENT || it.kind == EntryKind.DEPOSIT_PAID) && it.date.startsWith(ym) }.sumOf { it.amount }
    val dues = current.associateWith { Billing.balance(d.ledgerOf(it.id)) }.filter { it.value.dues > 0 }
    val pendingPays = d.ledger.filter { it.status == PayStatus.PENDING }
    val openIssues = d.grievances.count { it.status != GrievanceStatus.RESOLVED }
    val pendingBookings = d.bookings.count { it.status == BookingStatus.PENDING }
    val onNotice = current.filter { it.status == ResidentStatus.NOTICE }
    val names = d.residents.associate { it.id to it.fullName }

    LazyColumn(contentPadding = listPad, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Beds occupied", "${current.size}/$beds", Icons.Outlined.Bed, Brand, BrandSoft, Modifier.weight(1f)) { goTab(2) }
                StatTile("Collected this month", Fmt.money(collected), Icons.Outlined.CurrencyRupee, Good, GoodSoft, Modifier.weight(1f)) { goTab(3) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Pending dues", Fmt.money(dues.values.sumOf { it.dues }), Icons.Outlined.Warning, Bad, BadSoft, Modifier.weight(1f)) { goTab(1) }
                StatTile("Open complaints", "$openIssues", Icons.Outlined.ReportProblem, Color(0xFF8A5A00), AmberSoft, Modifier.weight(1f)) { goTab(4) }
            }
        }
        if (d.rooms.isEmpty()) item {
            Panel(color = AmberSoft) {
                Text("Add your rooms", style = MaterialTheme.typography.titleMedium)
                Text("Add rooms with their rent and deposit so you can admit residents and list vacancies.", style = MaterialTheme.typography.bodySmall, color = Muted)
                Spacer(Modifier.height(8.dp))
                SecondaryButton("Add a room", { nav.go(Screen.RoomEdit()) }, icon = Icons.Outlined.Add)
            }
        }
        if (pendingBookings > 0) item {
            Panel(onClick = { nav.go(Screen.Bookings) }, color = InfoSoft) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.EventAvailable, null, tint = Info)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("$pendingBookings new booking request${if (pendingBookings > 1) "s" else ""}", style = MaterialTheme.typography.titleSmall)
                        Text("Approve or decline room requests", style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                    Text("View", color = Info, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (pendingPays.isNotEmpty()) {
            item { SectionTitle("Payments to confirm") }
            items(pendingPays, key = { it.id }) { e -> PendingPaymentCard(e, names[e.residentId]) }
        }
        if (onNotice.isNotEmpty()) {
            item { SectionTitle("Leaving soon") }
            items(onNotice, key = { "n" + it.id }) { r ->
                Panel(onClick = { nav.go(Screen.ResidentDetail(r.id)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(r.fullName, r.photo, 40.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(r.fullName, style = MaterialTheme.typography.titleSmall)
                            Text("Room ${d.room(r.roomId)?.number} • leaving ${Fmt.date(r.plannedExit)}", style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                        TextButton(onClick = { nav.go(Screen.Checkout(r.id)) }) { Text("Checkout") }
                    }
                }
            }
        }
        item { SectionTitle("Rent due", action = if (dues.isNotEmpty()) "All residents" else null) { goTab(1) } }
        if (dues.isEmpty()) item { Panel(color = GoodSoft) { Text("Everyone is paid up. 🎉", color = Good, fontWeight = FontWeight.Medium) } }
        items(dues.entries.sortedByDescending { it.value.dues }.take(6), key = { "d" + it.key.id }) { (r, b) ->
            Panel(onClick = { nav.go(Screen.ResidentDetail(r.id)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(r.fullName, r.photo, 40.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(r.fullName, style = MaterialTheme.typography.titleSmall)
                        Text("Room ${d.room(r.roomId)?.number} • ${r.phone}", style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Fmt.money(b.dues), color = Bad, fontWeight = FontWeight.Bold)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = {
                        ctx.whatsapp(r.phone, "Hi ${r.fullName.split(" ").first()}, a gentle reminder from ${p.name}: ${Fmt.money(b.dues)} is due. You can pay from the PG Manager app or to UPI ${p.upiId}. Thank you!")
                    }) { Text("WhatsApp reminder") }
                }
            }
        }
    }
}

@Composable
fun PendingPaymentCard(e: LedgerEntry, who: String?) {
    val store = LocalStore.current
    Panel(color = AmberSoft.copy(alpha = 0.5f)) {
        LedgerRow(e, who)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { store.update { Ops.setPaymentStatus(it, e.id, PayStatus.REJECTED) } }) { Text("Not received", color = Bad) }
            TextButton(onClick = { store.update { Ops.setPaymentStatus(it, e.id, PayStatus.CONFIRMED) } }) { Text("Confirm received") }
        }
    }
}

@Composable
private fun ResidentsTab(d: AppData) {
    val nav = LocalNav.current
    var q by remember { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Current") }
    val list = d.residents
        .filter {
            when (filter) {
                "Current" -> it.status != ResidentStatus.CHECKED_OUT
                "Dues" -> it.status != ResidentStatus.CHECKED_OUT && Billing.balance(d.ledgerOf(it.id)).dues > 0
                "On notice" -> it.status == ResidentStatus.NOTICE
                else -> it.status == ResidentStatus.CHECKED_OUT
            }
        }
        .filter { q.isBlank() || it.fullName.contains(q, true) || it.phone.contains(q) || d.room(it.roomId)?.number?.contains(q) == true }
        .sortedBy { d.room(it.roomId)?.number ?: "" }
    LazyColumn(contentPadding = listPad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Input(q, { q = it }, "Search name, phone or room", placeholder = null)
            Spacer(Modifier.height(8.dp))
            Choice(listOf("Current", "Dues", "On notice", "Past"), filter, { filter = it })
        }
        if (list.isEmpty()) item { EmptyState("No residents here", if (d.residents.isEmpty()) "Tap “New admission” to add your first resident." else "Try another filter.", Icons.Outlined.Search) }
        items(list, key = { it.id }) { r ->
            val b = Billing.balance(d.ledgerOf(r.id))
            Panel(onClick = { nav.go(Screen.ResidentDetail(r.id)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(r.fullName, r.photo)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(r.fullName, style = MaterialTheme.typography.titleMedium)
                        Text("Room ${d.room(r.roomId)?.number ?: "—"} • Bed ${r.bedNo} • ${r.regNo}", style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        if (r.status != ResidentStatus.ACTIVE) ResidentStatusPill(r.status)
                        if (b.dues > 0 && r.status != ResidentStatus.CHECKED_OUT) Text(Fmt.money(b.dues) + " due", color = Bad, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 2.dp))
                        else if (r.status == ResidentStatus.ACTIVE) Pill("Paid", Good, GoodSoft)
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomsTab(d: AppData) {
    val nav = LocalNav.current
    val vacant = d.rooms.sumOf { d.freeBeds(it) }
    val pending = d.bookings.count { it.status == BookingStatus.PENDING }
    LazyColumn(contentPadding = listPad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Beds free", "$vacant", Icons.Outlined.Bed, Good, GoodSoft, Modifier.weight(1f))
                StatTile("Booking requests", "$pending", Icons.Outlined.EventAvailable, Info, InfoSoft, Modifier.weight(1f)) { nav.go(Screen.Bookings) }
            }
        }
        item { Text("Rooms with free beds marked “listed” are shown to people looking for a room.", style = MaterialTheme.typography.bodySmall, color = Muted) }
        if (d.rooms.isEmpty()) item { EmptyState("No rooms yet", "Tap “Add room” to add your first room.", Icons.Outlined.MeetingRoom) }
        items(d.rooms.sortedBy { it.number }, key = { it.id }) { room ->
            RoomCard(d, room, showOccupancy = true, onClick = { nav.go(Screen.RoomEdit(room.id)) }) {
                val people = d.occupants(room.id)
                if (people.isNotEmpty()) {
                    Divider()
                    people.sortedBy { it.bedNo }.forEach { r ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Bed ${r.bedNo}", style = MaterialTheme.typography.labelMedium, color = Muted, modifier = Modifier.padding(end = 10.dp))
                            Text(r.fullName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            if (r.status == ResidentStatus.NOTICE) Pill("Leaving ${Fmt.dateShort(r.plannedExit)}", Color(0xFF8A5A00), AmberSoft)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoneyTab(d: AppData) {
    var filter by rememberSaveable { mutableStateOf("All") }
    val names = d.residents.associate { it.id to it.fullName }
    val month = YearMonth.now()
    val inMonth = d.ledger.filter { it.date.startsWith(month.toString()) && it.status == PayStatus.CONFIRMED }
    val billed = inMonth.filter { Billing.isCharge(it.kind) }.sumOf { it.amount }
    val received = inMonth.filter { it.kind == EntryKind.PAYMENT }.sumOf { it.amount }
    val depositsHeld = d.currentResidents.sumOf { Billing.balance(d.ledgerOf(it.id)).depositHeld }
    val pending = d.ledger.filter { it.status == PayStatus.PENDING }
    val list = d.ledger.filter {
        when (filter) {
            "Received" -> it.kind == EntryKind.PAYMENT || it.kind == EntryKind.DEPOSIT_PAID
            "Charges" -> Billing.isCharge(it.kind)
            "Deposits" -> it.kind.name.startsWith("DEPOSIT")
            else -> true
        }
    }.sortedWith(compareByDescending<LedgerEntry> { it.date }.thenByDescending { it.kind.ordinal })
    LazyColumn(contentPadding = listPad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Panel {
                Text(Billing.monthLabel(month), style = MaterialTheme.typography.labelLarge, color = Muted)
                Spacer(Modifier.height(6.dp))
                Row {
                    Column(Modifier.weight(1f)) { Text("Billed", color = Muted, style = MaterialTheme.typography.bodySmall); Text(Fmt.money(billed), style = MaterialTheme.typography.titleLarge) }
                    Column(Modifier.weight(1f)) { Text("Rent received", color = Muted, style = MaterialTheme.typography.bodySmall); Text(Fmt.money(received), style = MaterialTheme.typography.titleLarge, color = Good) }
                }
                Divider()
                Text("Security deposits held: ${Fmt.money(depositsHeld)}", style = MaterialTheme.typography.bodySmall, color = Muted)
            }
        }
        if (pending.isNotEmpty()) {
            item { SectionTitle("Payments to confirm") }
            items(pending, key = { "p" + it.id }) { PendingPaymentCard(it, names[it.residentId]) }
        }
        item {
            SectionTitle("Ledger")
            Choice(listOf("All", "Received", "Charges", "Deposits"), filter, { filter = it })
        }
        if (list.isEmpty()) item { EmptyState("Nothing here yet", "Rent is added automatically each month.") }
        items(list.take(200), key = { "l" + it.id }) { e ->
            Panel(padding = 10.dp) { LedgerRow(e, names[e.residentId]) }
        }
    }
}

@Composable
private fun IssuesTab(d: AppData) {
    val nav = LocalNav.current
    var filter by rememberSaveable { mutableStateOf("Open") }
    val names = d.residents.associate { it.id to "${it.fullName} • Room ${d.room(it.roomId)?.number ?: "—"}" }
    val list = d.grievances.filter {
        when (filter) {
            "Open" -> it.status != GrievanceStatus.RESOLVED
            "Resolved" -> it.status == GrievanceStatus.RESOLVED
            else -> true
        }
    }
    LazyColumn(contentPadding = listPad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Choice(listOf("Open", "Resolved", "All"), filter, { filter = it }) }
        if (list.isEmpty()) item { EmptyState("No complaints", "Complaints raised by residents show up here.") }
        items(list, key = { it.id }) { g -> GrievanceCard(g, names[g.residentId]) { nav.go(Screen.GrievanceDetail(g.id, asOwner = true)) } }
    }
}

@Composable
fun SettingsScreen(data: AppData) {
    val nav = LocalNav.current
    val store = LocalStore.current
    var erase by remember { mutableStateOf(false) }
    val p = data.property ?: return
    AppScaffold("Settings", p.name, onBack = { nav.back() }, actions = {
        TextButton(onClick = { erase = true }) { Text("Erase data", color = Bad) }
    }) { pad ->
        Column(Modifier.padding(pad)) {
            PropertyForm(p, "Save changes") { np ->
                store.update { it.copy(property = np) }
                nav.back()
            }
        }
    }
    if (erase) ConfirmDialog(
        "Erase all data?", "This deletes the property, rooms, residents, payments and complaints from this phone. It can't be undone.",
        "Erase", onConfirm = { store.reset(); nav.reset(Screen.Welcome) }, onDismiss = { erase = false },
    )
}
