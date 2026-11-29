package com.pgmanager.app.ui.resident

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.EntryKind
import com.pgmanager.app.data.PayStatus
import com.pgmanager.app.data.Resident
import com.pgmanager.app.data.ResidentStatus
import com.pgmanager.app.logic.Billing
import com.pgmanager.app.logic.Ops
import com.pgmanager.app.logic.Upi
import com.pgmanager.app.ui.LocalNav
import com.pgmanager.app.ui.LocalStore
import com.pgmanager.app.ui.Screen
import com.pgmanager.app.ui.components.AppScaffold
import com.pgmanager.app.ui.components.Avatar
import com.pgmanager.app.ui.components.ConfirmDialog
import com.pgmanager.app.ui.components.EmptyState
import com.pgmanager.app.ui.components.GrievanceCard
import com.pgmanager.app.ui.components.Input
import com.pgmanager.app.ui.components.KeyValue
import com.pgmanager.app.ui.components.LedgerList
import com.pgmanager.app.ui.components.Panel
import com.pgmanager.app.ui.components.PrimaryButton
import com.pgmanager.app.ui.components.ResidentStatusPill
import com.pgmanager.app.ui.components.SecondaryButton
import com.pgmanager.app.ui.components.SectionTitle
import com.pgmanager.app.ui.owner.NoticeDialog
import com.pgmanager.app.ui.theme.Amber
import com.pgmanager.app.ui.theme.Amount
import com.pgmanager.app.ui.theme.Brand
import com.pgmanager.app.ui.theme.BrandDark
import com.pgmanager.app.ui.theme.BrandSoft
import com.pgmanager.app.ui.theme.Good
import com.pgmanager.app.ui.theme.GoodSoft
import com.pgmanager.app.ui.theme.Muted
import com.pgmanager.app.ui.tryUpdate
import com.pgmanager.app.util.Docs
import com.pgmanager.app.util.Fmt
import com.pgmanager.app.util.Pdfs
import com.pgmanager.app.util.dial
import com.pgmanager.app.util.toast
import java.time.LocalDate

@Composable
fun ResidentHome(d: AppData, id: String) {
    val nav = LocalNav.current
    val r = d.resident(id) ?: return
    var tab by rememberSaveable { mutableStateOf(0) }
    val labels = listOf("Home" to Icons.Outlined.Home, "Payments" to Icons.Outlined.ReceiptLong, "Complaints" to Icons.Outlined.ReportProblem, "Profile" to Icons.Outlined.Person)
    AppScaffold(
        title = if (tab == 0) "Hi, ${r.fullName.split(" ").first()}" else labels[tab].first,
        subtitle = d.property?.name,
        actions = { IconButton(onClick = { nav.home() }) { Icon(Icons.AutoMirrored.Outlined.Logout, "Sign out") } },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                labels.forEachIndexed { i, (l, icon) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i }, icon = { Icon(icon, null) }, label = { Text(l) },
                        modifier = Modifier.testTag("tab:$l"),
                        colors = NavigationBarItemDefaults.colors(indicatorColor = BrandSoft, selectedIconColor = Brand, selectedTextColor = Brand),
                    )
                }
            }
        },
        fab = {
            if (tab == 2 && r.status != ResidentStatus.CHECKED_OUT) ExtendedFloatingActionButton(
                onClick = { nav.go(Screen.NewGrievance(r.id)) }, icon = { Icon(Icons.Outlined.Add, null) }, text = { Text("Raise complaint") },
                containerColor = Brand, contentColor = Color.White, modifier = Modifier.testTag("fab"),
            )
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> HomeTab(d, r) { tab = it }
                1 -> LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp)) { item { LedgerList(d.ledgerOf(r.id)) } }
                2 -> ComplaintsTab(d, r)
                3 -> ProfileTab(d, r)
            }
        }
    }
}

@Composable
private fun HomeTab(d: AppData, r: Resident, goTab: (Int) -> Unit) {
    val p = d.property!!
    val ctx = LocalContext.current
    val bal = Billing.balance(d.ledgerOf(r.id))
    var payFor by remember { mutableStateOf<EntryKind?>(null) }
    val room = d.room(r.roomId)
    val due = Billing.dueDate(java.time.YearMonth.now(), p)
    LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(Brand).padding(24.dp)
            ) {
                Column {
                    Text(if (bal.dues > 0) "Amount due" else "You're all paid up", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium)
                    Text(Fmt.money(bal.dues.coerceAtLeast(0)), style = Amount, color = Color.White, modifier = Modifier.testTag("dues"))
                    Text(
                        if (bal.dues > 0) "Pay by ${Fmt.date(due.toString())} to avoid a ${Fmt.money(p.lateFee)} late fine" else "Next rent of ${Fmt.money(r.monthlyRent)} is due by the ${p.rentDueDay}${Billing.ordinal(p.rentDueDay)}",
                        color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall,
                    )
                    if (bal.pending > 0) Text("${Fmt.money(bal.pending)} waiting for owner confirmation", color = Color(0xFFF3E2B8), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    if (r.status != ResidentStatus.CHECKED_OUT && bal.dues > 0) {
                        Spacer(Modifier.height(14.dp))
                        androidx.compose.material3.Button(
                            onClick = { payFor = EntryKind.PAYMENT },
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Amber, contentColor = MaterialTheme.colorScheme.onSurface),
                            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(54.dp).testTag("payrent"),
                        ) { Text("Pay ${Fmt.money(bal.dues)} with UPI", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall) }
                    }
                }
            }
        }
        if (bal.depositDue > 0 && r.status != ResidentStatus.CHECKED_OUT) item {
            Panel {
                Text("Security deposit pending", style = MaterialTheme.typography.titleSmall)
                Text("${Fmt.money(bal.depositDue)} of your ${Fmt.money(r.deposit)} deposit is still to be paid.", style = MaterialTheme.typography.bodySmall, color = Muted)
                SecondaryButton("Pay deposit", { payFor = EntryKind.DEPOSIT_PAID }, Modifier.padding(top = 8.dp))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Panel(Modifier.weight(1f)) {
                    Text("Deposit held", style = MaterialTheme.typography.bodySmall, color = Muted)
                    Text(Fmt.money(bal.depositHeld), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 4.dp))
                }
                Panel(Modifier.weight(1f)) {
                    Text(if (r.status == ResidentStatus.NOTICE) "Leaving on" else "Next rent due", style = MaterialTheme.typography.bodySmall, color = Muted)
                    val next = if (LocalDate.now().isAfter(due)) Billing.dueDate(java.time.YearMonth.now().plusMonths(1), p) else due
                    Text(if (r.status == ResidentStatus.NOTICE) Fmt.dateShort(r.plannedExit) else Fmt.dateShort(next.toString()), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        item {
            Panel(padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    com.pgmanager.app.ui.components.IconBadge(Icons.Outlined.Home, Brand, BrandSoft, 42.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text("Room ${room?.number} · Bed ${r.bedNo}", style = MaterialTheme.typography.titleSmall)
                        Text("${room?.type?.label} · ${Fmt.money(r.monthlyRent)}/month · since ${Fmt.dateShort(r.admissionDate)}", style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                    ResidentStatusPill(r.status)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("Complaint", { goTab(2) }, Modifier.weight(1f), Icons.Outlined.ReportProblem)
                SecondaryButton("Call owner", { ctx.dial(p.phone) }, Modifier.weight(1f), Icons.Outlined.Call)
            }
        }
        val recent = d.ledgerOf(r.id).sortedByDescending { it.date }.take(4)
        if (recent.isNotEmpty()) {
            item { SectionTitle("Recent", action = "See all") { goTab(1) } }
            item { LedgerList(recent) }
        }
    }
    payFor?.let { kind ->
        PayDialog(d, r, kind, if (kind == EntryKind.PAYMENT) bal.dues else bal.depositDue) { payFor = null }
    }
}

/** Pays the owner via any UPI app, then records the payment in the ledger. */
@Composable
fun PayDialog(d: AppData, r: Resident, kind: EntryKind, suggested: Long, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val store = LocalStore.current
    val p = d.property!!
    var amount by remember { mutableStateOf(suggested.coerceAtLeast(0).toString()) }
    var askUtr by remember { mutableStateOf(false) }
    var utr by remember { mutableStateOf("") }
    val txnRef = remember { "PG" + System.currentTimeMillis() }
    val what = if (kind == EntryKind.PAYMENT) "Rent" else "Deposit"

    fun record(status: PayStatus, ref: String, note: String) {
        val a = amount.toLongOrNull() ?: 0
        store.tryUpdate(ctx) { Ops.recordPayment(it, r.id, kind, a, "UPI", ref, LocalDate.now(), status, note) }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val response = res.data?.getStringExtra("response") ?: res.data?.extras?.keySet()?.joinToString("&") { k -> "$k=${res.data?.extras?.get(k)}" }
        val result = Upi.parse(response)
        when {
            result.status == Upi.Status.SUCCESS -> {
                record(PayStatus.CONFIRMED, result.reference, "$what paid via UPI"); ctx.toast("Payment successful"); onDone()
            }
            result.status == Upi.Status.SUBMITTED -> {
                record(PayStatus.PENDING, result.reference, "$what paid via UPI (processing)"); ctx.toast("Payment is processing — the owner will confirm it"); onDone()
            }
            result.status == Upi.Status.FAILURE -> { ctx.toast("Payment failed or was cancelled"); }
            res.resultCode == Activity.RESULT_CANCELED && response.isNullOrBlank() -> askUtr = true
            else -> askUtr = true
        }
    }

    if (!askUtr) AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Pay $what") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("To ${p.upiName.ifBlank { p.name }} • ${p.upiId}", style = MaterialTheme.typography.bodySmall, color = Muted)
                Input(amount, { amount = it.filter(Char::isDigit).take(7) }, "Amount", keyboard = KeyboardType.Number, prefix = "₹ ")
                Text("Opens your UPI app (GPay, PhonePe, Paytm, BHIM…). The payment is added to your ledger automatically.", style = MaterialTheme.typography.bodySmall, color = Muted)
                TextButton(onClick = { askUtr = true }) { Text("Already paid another way? Enter UTR") }
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.testTag("upipay"), onClick = {
                val a = amount.toLongOrNull() ?: 0
                if (a <= 0) { ctx.toast("Enter an amount"); return@TextButton }
                val room = d.room(r.roomId)?.number ?: ""
                val uri = Upi.uri(p.upiId, p.upiName.ifBlank { p.name }, a, "$what ${r.regNo} Room $room", txnRef)
                try { launcher.launch(Intent(Intent.ACTION_VIEW, Uri.parse(uri))) }
                catch (e: ActivityNotFoundException) { ctx.toast("No UPI app found on this phone"); askUtr = true }
            }) { Text("Pay with UPI", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } },
    ) else AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Report a payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("If the money left your account, enter the 12-digit UTR / reference from your UPI app. The owner will confirm it.", style = MaterialTheme.typography.bodySmall, color = Muted)
                Input(amount, { amount = it.filter(Char::isDigit).take(7) }, "Amount", keyboard = KeyboardType.Number, prefix = "₹ ")
                Input(utr, { utr = it.trim() }, "UTR / reference number")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (utr.length < 6) { ctx.toast("Enter the reference number"); return@TextButton }
                record(PayStatus.PENDING, utr, "$what payment (reported by resident)"); ctx.toast("Sent to the owner for confirmation"); onDone()
            }) { Text("Submit") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } },
    )
}

@Composable
private fun ComplaintsTab(d: AppData, r: Resident) {
    val nav = LocalNav.current
    val mine = d.grievances.filter { it.residentId == r.id }
    LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (mine.isEmpty()) item { EmptyState("No complaints", "Something not working? Tap “Raise complaint” and the owner will be notified.", Icons.Outlined.ReportProblem) }
        items(mine, key = { it.id }) { g -> GrievanceCard(g, null) { nav.go(Screen.GrievanceDetail(g.id, asOwner = false)) } }
    }
}

@Composable
private fun ProfileTab(d: AppData, r: Resident) {
    val ctx = LocalContext.current
    val store = LocalStore.current
    val p = d.property!!
    var notice by remember { mutableStateOf(false) }
    var withdraw by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(r.id) {
        Docs.prefetch(listOf(r.photo, r.idFront, r.idBack, r.residentSignature, r.ownerSignature) + d.checkouts.filter { it.residentId == r.id }.flatMap { listOf(it.residentSignature, it.ownerSignature) })
    }
    LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(r.fullName, r.photo, 56.dp)
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(r.fullName, style = MaterialTheme.typography.titleLarge)
                        Text("${r.regNo} • +91 ${r.phone}", style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                }
                Spacer(Modifier.height(8.dp))
                KeyValue("Occupation", listOf(r.occupation, r.institution).filter { it.isNotBlank() }.joinToString(" • "))
                KeyValue("Emergency contact", "${r.emergencyName} (${r.emergencyRelation}) ${r.emergencyPhone}")
                KeyValue("Agreement signed", Fmt.dateTime(r.agreedAt))
            }
        }
        item {
            SecondaryButton("My admission form & agreement", {
                try { Docs.open(ctx, Pdfs.admission(ctx, d, r), "application/pdf") } catch (e: Exception) { ctx.toast("Couldn't create the PDF") }
            }, Modifier.fillMaxWidth(), Icons.Outlined.Description)
        }
        item {
            Panel {
                SectionTitle("House rules")
                p.rules.forEachIndexed { i, rule -> Text("${i + 1}. $rule", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 3.dp)) }
            }
        }
        item {
            when (r.status) {
                ResidentStatus.ACTIVE -> Panel {
                    Text("Moving out?", style = MaterialTheme.typography.titleSmall)
                    Text("Give ${p.noticeDays} days notice to get your deposit back. Lock-in: ${p.lockInMonths} months from ${Fmt.date(r.admissionDate)}.", style = MaterialTheme.typography.bodySmall, color = Muted)
                    SecondaryButton("Give notice to vacate", { notice = true }, Modifier.padding(top = 8.dp))
                }
                ResidentStatus.NOTICE -> Panel(color = GoodSoft) {
                    Text("Notice given on ${Fmt.date(r.noticeDate)}", style = MaterialTheme.typography.titleSmall, color = Good)
                    Text("You're leaving on ${Fmt.date(r.plannedExit)}. The owner will do the room check and settle your deposit on that day.", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { withdraw = true }) { Text("Withdraw notice") }
                }
                ResidentStatus.CHECKED_OUT -> {
                    val rec = d.checkouts.lastOrNull { it.residentId == r.id }
                    Panel {
                        Text("Checked out on ${Fmt.date(r.checkoutDate)}", style = MaterialTheme.typography.titleSmall)
                        if (rec != null) {
                            KeyValue("Deposit refunded", Fmt.money(rec.refund))
                            SecondaryButton("Checkout record", {
                                try { Docs.open(ctx, Pdfs.checkout(ctx, d, r, rec), "application/pdf") } catch (e: Exception) { ctx.toast("Couldn't create the PDF") }
                            }, Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
        }
    }
    if (notice) NoticeDialog(p.noticeDays, { notice = false }) { nd, exit -> store.tryUpdate(ctx) { Ops.giveNotice(it, r.id, nd, exit) } }
    if (withdraw) ConfirmDialog("Withdraw notice?", "You'll continue staying as usual.", "Withdraw", { store.update { Ops.withdrawNotice(it, r.id) } }, { withdraw = false })
}
