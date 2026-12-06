package com.pgmanager.app.ui.owner

import com.pgmanager.app.ui.tour.tourTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ExitToApp
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.Resident
import com.pgmanager.app.data.ResidentStatus
import com.pgmanager.app.logic.Billing
import com.pgmanager.app.logic.Ops
import com.pgmanager.app.logic.Validate
import com.pgmanager.app.ui.LocalNav
import com.pgmanager.app.ui.LocalStore
import com.pgmanager.app.ui.Screen
import com.pgmanager.app.ui.components.AddChargeDialog
import com.pgmanager.app.ui.components.AppScaffold
import com.pgmanager.app.ui.components.Avatar
import com.pgmanager.app.ui.components.Choice
import com.pgmanager.app.ui.components.ConfirmDialog
import com.pgmanager.app.ui.components.DateField
import com.pgmanager.app.ui.components.Divider
import com.pgmanager.app.ui.components.KeyValue
import com.pgmanager.app.ui.components.LedgerList
import com.pgmanager.app.ui.components.Panel
import com.pgmanager.app.ui.components.PathImage
import com.pgmanager.app.ui.components.RecordPaymentDialog
import com.pgmanager.app.ui.components.ResidentStatusPill
import com.pgmanager.app.ui.components.SecondaryButton
import com.pgmanager.app.ui.components.SectionTitle
import com.pgmanager.app.ui.theme.Amount
import com.pgmanager.app.ui.theme.Bad
import com.pgmanager.app.ui.theme.Good
import com.pgmanager.app.ui.theme.Muted
import com.pgmanager.app.ui.tryUpdate
import com.pgmanager.app.util.Docs
import com.pgmanager.app.util.Fmt
import com.pgmanager.app.util.Pdfs
import com.pgmanager.app.util.dial
import com.pgmanager.app.util.toast
import com.pgmanager.app.util.whatsapp
import java.time.LocalDate

@Composable
fun ResidentDetailScreen(d: AppData, id: String) {
    val nav = LocalNav.current
    val store = LocalStore.current
    val ctx = LocalContext.current
    val r = d.resident(id) ?: return
    val room = d.room(r.roomId)
    val bal = Billing.balance(d.ledgerOf(r.id))
    var section by rememberSaveable { mutableStateOf("Ledger") }
    var pay by remember { mutableStateOf(false) }
    var charge by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf(false) }
    var withdraw by remember { mutableStateOf(false) }
    val p = d.property!!
    val current = r.status != ResidentStatus.CHECKED_OUT
    androidx.compose.runtime.LaunchedEffect(r.id) {
        Docs.prefetch(listOf(r.photo, r.idFront, r.idBack, r.otherDoc, r.residentSignature, r.ownerSignature) + d.checkouts.filter { it.residentId == r.id }.flatMap { listOf(it.residentSignature, it.ownerSignature) })
    }

    AppScaffold(r.fullName, "${r.regNo} • Room ${room?.number ?: "—"}", onBack = { nav.back() }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(r.fullName, r.photo, 60.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(r.fullName, style = MaterialTheme.typography.titleLarge)
                            Text("${room?.type?.label ?: ""} • Room ${room?.number} • Bed ${r.bedNo}", style = MaterialTheme.typography.bodySmall, color = Muted)
                            Text("Since ${Fmt.date(r.admissionDate)}", style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                        ResidentStatusPill(r.status)
                    }
                    if (r.status == ResidentStatus.NOTICE) Text(
                        "Notice given ${Fmt.date(r.noticeDate)} • leaving ${Fmt.date(r.plannedExit)}",
                        style = MaterialTheme.typography.bodySmall, color = Color8A, modifier = Modifier.padding(top = 8.dp),
                    )
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("Call", { ctx.dial(r.phone) }, Modifier.weight(1f), Icons.Outlined.Call)
                        SecondaryButton("WhatsApp", { ctx.whatsapp(r.phone, "Hi ${r.fullName.split(" ").first()}, ") }, Modifier.weight(1f), Icons.Outlined.Chat)
                    }
                }
            }
            item {
                Panel {
                    Text(if (bal.dues > 0) "Amount due" else if (bal.dues < 0) "Advance paid" else "All paid up", color = Muted, style = MaterialTheme.typography.labelLarge)
                    Text(Fmt.money(kotlin.math.abs(bal.dues)), style = Amount, color = if (bal.dues > 0) Bad else Good)
                    if (bal.pending > 0) Text("${Fmt.money(bal.pending)} reported by resident, waiting for your confirmation", style = MaterialTheme.typography.bodySmall, color = Muted)
                    Divider()
                    KeyValue("Monthly rent", Fmt.money(r.monthlyRent))
                    KeyValue("Deposit held", Fmt.money(bal.depositHeld))
                    if (bal.depositDue > 0) KeyValue("Deposit still to pay", Fmt.money(bal.depositDue), valueColor = Bad)
                    if (current) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("Record payment", { pay = true }, Modifier.weight(1f))
                        SecondaryButton("Add charge", { charge = true }, Modifier.weight(1f))
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Admission form", {
                        try { Docs.open(ctx, Pdfs.admission(ctx, d, r), "application/pdf") } catch (e: Exception) { ctx.toast("Couldn't create the PDF") }
                    }, Modifier.weight(1f), Icons.Outlined.Description)
                    if (r.status == ResidentStatus.CHECKED_OUT) {
                        val rec = d.checkouts.lastOrNull { it.residentId == r.id }
                        if (rec != null) SecondaryButton("Checkout record", {
                            try { Docs.open(ctx, Pdfs.checkout(ctx, d, r, rec), "application/pdf") } catch (e: Exception) { ctx.toast("Couldn't create the PDF") }
                        }, Modifier.weight(1f), Icons.Outlined.Description)
                    } else SecondaryButton("Start checkout", { nav.go(Screen.Checkout(r.id)) }, Modifier.weight(1f), Icons.Outlined.ExitToApp)
                }
            }
            if (current) item {
                if (r.status == ResidentStatus.ACTIVE) TextButton(onClick = { notice = true }) { Text("Record notice to vacate") }
                else TextButton(onClick = { withdraw = true }) { Text("Withdraw notice") }
            }
            item { Choice(listOf("Ledger", "Details", "Documents"), section, { section = it }) }
            when (section) {
                "Ledger" -> item { LedgerList(d.ledgerOf(r.id)) }
                "Details" -> item { ResidentDetails(d, r) }
                else -> item { ResidentDocs(r) }
            }
        }
    }

    if (pay) RecordPaymentDialog(bal.dues, bal.depositDue, { pay = false }) { kind, amt, method, ref, date ->
        store.tryUpdate(ctx) { Ops.recordPayment(it, r.id, kind, amt, method, ref, date) }
    }
    if (charge) AddChargeDialog({ charge = false }) { label, amt -> store.tryUpdate(ctx) { Ops.addCharge(it, r.id, label, amt, LocalDate.now()) } }
    if (notice) NoticeDialog(p.noticeDays, { notice = false }) { nd, exit -> store.tryUpdate(ctx) { Ops.giveNotice(it, r.id, nd, exit) } }
    if (withdraw) ConfirmDialog("Withdraw notice?", "${r.fullName} will stay on as an active resident.", "Withdraw", { store.update { Ops.withdrawNotice(it, r.id) } }, { withdraw = false })
}

private val Color8A = com.pgmanager.app.ui.theme.AmberInk

@Composable
fun NoticeDialog(noticeDays: Int, onDismiss: () -> Unit, onSave: (LocalDate, LocalDate) -> Unit) {
    var nd by remember { mutableStateOf(LocalDate.now().toString()) }
    var exit by remember { mutableStateOf(LocalDate.now().plusDays(noticeDays.toLong()).toString()) }
    com.pgmanager.app.ui.tour.TourReport("notice:open")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Notice to vacate") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("$noticeDays days notice is required for the deposit refund.", style = MaterialTheme.typography.bodySmall, color = Muted)
                DateField("Notice given on", nd, { nd = it; exit = LocalDate.parse(it).plusDays(noticeDays.toLong()).toString() })
                DateField("Leaving on", exit, { exit = it })
            }
        },
        confirmButton = { TextButton(onClick = { onSave(LocalDate.parse(nd), LocalDate.parse(exit)); onDismiss() }, modifier = Modifier.tourTarget("noticesave")) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ResidentDetails(d: AppData, r: Resident) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel {
            SectionTitle("Resident information")
            KeyValue("Phone", "+91 ${r.phone}")
            if (r.email.isNotBlank()) KeyValue("Email", r.email)
            KeyValue("Father / Guardian", r.guardianName)
            KeyValue("Date of birth", Fmt.date(r.dob))
            KeyValue("Address", listOf(r.address, r.city, r.state, r.zip).filter { it.isNotBlank() }.joinToString(", "))
        }
        Panel {
            SectionTitle("Occupation & verification")
            KeyValue("Occupation", r.occupation)
            KeyValue("Institute / Company", r.institution.ifBlank { "—" })
            KeyValue("Course / Designation", r.course.ifBlank { "—" })
            KeyValue("ID proof", "${r.idType} • ${Validate.maskId(r.idNumber)}")
        }
        Panel {
            SectionTitle("Emergency contact")
            KeyValue("Name", r.emergencyName)
            KeyValue("Relationship", r.emergencyRelation)
            KeyValue("Phone", r.emergencyPhone)
        }
        Panel {
            SectionTitle("Accommodation")
            KeyValue("Registration", "${r.regNo} • ${Fmt.date(r.regDate)}")
            KeyValue("Room / Bed", "${d.room(r.roomId)?.number ?: "—"} • Bed ${r.bedNo}")
            KeyValue("Admission date", Fmt.date(r.admissionDate))
            KeyValue("Rent / Deposit", "${Fmt.money(r.monthlyRent)} / ${Fmt.money(r.deposit)}")
            KeyValue("Payment mode", r.paymentMode)
            KeyValue("Agreement signed", Fmt.dateTime(r.agreedAt))
            if (r.checkoutDate != null) KeyValue("Checked out", Fmt.date(r.checkoutDate))
        }
    }
}

@Composable
private fun ResidentDocs(r: Resident) {
    val docs = listOf("Photo" to r.photo, "ID front" to r.idFront, "ID back" to r.idBack, "Other document" to r.otherDoc, "Resident signature" to r.residentSignature, "Owner signature" to r.ownerSignature)
        .filter { it.second != null }
    var open by remember { mutableStateOf<Pair<String, String?>?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        docs.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { doc ->
                    Panel(Modifier.weight(1f), onClick = { open = doc }, padding = 8.dp) {
                        PathImage(doc.second, Modifier.fillMaxWidth().aspectRatio(1.3f).clip(RoundedCornerShape(10.dp)),
                            if (doc.first.contains("signature")) ContentScale.Fit else ContentScale.Crop)
                        Text(doc.first, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    open?.let { doc ->
        AlertDialog(
            onDismissRequest = { open = null },
            title = { Text(doc.first) },
            text = { PathImage(doc.second, Modifier.fillMaxWidth().height(360.dp), ContentScale.Fit) },
            confirmButton = { TextButton(onClick = { open = null }) { Text("Close", fontWeight = FontWeight.SemiBold) } },
        )
    }
}
