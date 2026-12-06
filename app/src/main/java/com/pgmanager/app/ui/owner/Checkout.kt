package com.pgmanager.app.ui.owner

import com.pgmanager.app.ui.tour.LocalTour
import com.pgmanager.app.ui.tour.TourReport
import com.pgmanager.app.ui.tour.TourFill
import com.pgmanager.app.ui.tour.tourTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.CheckItem
import com.pgmanager.app.data.Checklist
import com.pgmanager.app.data.CheckoutRecord
import com.pgmanager.app.data.Deduction
import com.pgmanager.app.data.Defaults
import com.pgmanager.app.logic.Billing
import com.pgmanager.app.logic.Ops
import com.pgmanager.app.logic.SettlementCalc
import com.pgmanager.app.ui.LocalNav
import com.pgmanager.app.ui.LocalStore
import com.pgmanager.app.ui.components.AddChargeDialog
import com.pgmanager.app.ui.components.AppScaffold
import com.pgmanager.app.ui.components.Choice
import com.pgmanager.app.ui.components.DateField
import com.pgmanager.app.ui.components.Divider
import com.pgmanager.app.ui.components.Input
import com.pgmanager.app.ui.components.KeyValue
import com.pgmanager.app.ui.components.Panel
import com.pgmanager.app.ui.components.PrimaryButton
import com.pgmanager.app.ui.components.RecordPaymentDialog
import com.pgmanager.app.ui.components.SecondaryButton
import com.pgmanager.app.ui.components.SectionTitle
import com.pgmanager.app.ui.components.SignatureField
import com.pgmanager.app.ui.theme.AmberSoft
import com.pgmanager.app.ui.theme.Bad
import com.pgmanager.app.ui.theme.Brand
import com.pgmanager.app.ui.theme.BrandSoft
import com.pgmanager.app.ui.theme.Good
import com.pgmanager.app.ui.theme.Muted
import com.pgmanager.app.ui.tryUpdate
import com.pgmanager.app.util.Docs
import com.pgmanager.app.util.Fmt
import com.pgmanager.app.util.Pdfs
import com.pgmanager.app.util.toast
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CheckoutScreen(d: AppData, residentId: String) {
    val nav = LocalNav.current
    val store = LocalStore.current
    val ctx = LocalContext.current
    val r = d.resident(residentId) ?: return
    val p = d.property!!
    val room = d.room(r.roomId)
    val items = remember { mutableStateMapOf<String, Boolean>() }
    val remarks = remember { mutableStateMapOf<String, String>() }
    var date by remember { mutableStateOf(r.plannedExit?.takeIf { !LocalDate.parse(it).isAfter(LocalDate.now()) } ?: LocalDate.now().toString()) }
    val time = remember { LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)) }
    var deductions by remember { mutableStateOf(listOf<Deduction>()) }
    var dedLabel by remember { mutableStateOf("") }
    var dedAmount by remember { mutableStateOf("") }
    var waive by remember { mutableStateOf(false) }
    var method by remember { mutableStateOf("UPI") }
    var refRef by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var rSign by remember { mutableStateOf<String?>(null) }
    var oSign by remember { mutableStateOf<String?>(null) }
    var pay by remember { mutableStateOf(false) }
    var charge by remember { mutableStateOf(false) }

    val bal = Billing.balance(d.ledgerOf(r.id))
    val checkout = LocalDate.parse(date)
    val s = SettlementCalc.settle(
        p, bal, LocalDate.parse(r.admissionDate), r.noticeDate?.let { LocalDate.parse(it) }, checkout,
        deductions.sumOf { it.amount }, waive,
    )
    val allDone = Checklist.allKeys.all { items[it] == true }
    val tour = LocalTour.current
    TourReport(if (waive) "checkout:waived" else "checkout")
    TourFill("checkout") {
        Checklist.allKeys.forEach { items[it] = true }
        rSign = Docs.demoSignature(ctx, r.fullName); oSign = Docs.demoSignature(ctx, "R. Baruah")
    }

    AppScaffold("Checkout", "${r.fullName} • Room ${room?.number} • Bed ${r.bedNo}", onBack = { nav.back() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel {
                KeyValue("Phone", "+91 ${r.phone}")
                KeyValue("Move-in date", Fmt.date(r.admissionDate))
                KeyValue("Notice given", r.noticeDate?.let { Fmt.date(it) } ?: "No notice recorded")
                DateField("Checkout date", date, { date = it })
                KeyValue("Checkout time", time)
            }

            Checklist.sections.forEachIndexed { si, sec ->
                SectionTitle("${si + 1}. ${sec.title}")
                Panel(padding = 8.dp) {
                    sec.items.forEachIndexed { i, item ->
                        if (i > 0) Divider()
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("check:${item.key}")) {
                            Checkbox(items[item.key] == true, { items[item.key] = it })
                            Text(item.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        }
                        if (item.key in setOf("damage", "utilities", "structure", "equipment", "keys") || !remarks[item.key].isNullOrBlank()) {
                            Input(remarks[item.key] ?: "", { remarks[item.key] = it }, "Remarks", Modifier.padding(start = 48.dp, end = 8.dp, bottom = 4.dp))
                        }
                    }
                }
            }
            TextButton(onClick = { Checklist.allKeys.forEach { items[it] = true } }, modifier = Modifier.testTag("checkall")) { Text("Mark all as done") }

            SectionTitle("5. Final settlement")
            Panel {
                KeyValue("Pending dues", Fmt.money(s.dues), valueColor = if (s.dues > 0) Bad else Good)
                KeyValue("Deposit held", Fmt.money(s.depositHeld))
                if (bal.pending > 0) Text("${Fmt.money(bal.pending)} in payments is still waiting for confirmation (Money tab).", style = MaterialTheme.typography.bodySmall, color = Bad)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                    SecondaryButton("Add final charge", { charge = true }, Modifier.weight(1f))
                    SecondaryButton("Record payment", { pay = true }, Modifier.weight(1f))
                }
            }
            Text("Deductions from deposit (damages, cleaning…)", style = MaterialTheme.typography.labelLarge)
            deductions.forEachIndexed { i, ded ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ded.label, modifier = Modifier.weight(1f))
                    Text(Fmt.money(ded.amount), fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { deductions = deductions.filterIndexed { j, _ -> j != i } }) { Icon(Icons.Outlined.Close, "Remove") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Input(dedLabel, { dedLabel = it }, "Deduction", Modifier.weight(1.4f))
                Input(dedAmount, { dedAmount = it.filter(Char::isDigit).take(6) }, "Amount", Modifier.weight(1f), KeyboardType.Number, prefix = "₹")
                TextButton(onClick = {
                    val a = dedAmount.toLongOrNull() ?: 0
                    if (dedLabel.isNotBlank() && a > 0) { deductions = deductions + Deduction(dedLabel.trim(), a); dedLabel = ""; dedAmount = "" }
                }) { Text("Add") }
            }
            if (s.forfeitReasons.isNotEmpty()) Panel(color = AmberSoft) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Warning, null, tint = Bad)
                    Text(" Deposit not refundable as per rules", style = MaterialTheme.typography.titleSmall)
                }
                s.forfeitReasons.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Text("Waive and refund anyway", modifier = Modifier.weight(1f))
                    Switch(waive, { waive = it }, modifier = Modifier.testTag("waive").tourTarget("waive"))
                }
            }
            Panel(color = BrandSoft) {
                KeyValue("Deposit held", Fmt.money(s.depositHeld))
                if (s.adjusted > 0) KeyValue("− Dues recovered", Fmt.money(s.adjusted))
                if (s.deductionsCovered > 0) KeyValue("− Deductions", Fmt.money(s.deductionsCovered))
                if (s.forfeited > 0) KeyValue("− Forfeited", Fmt.money(s.forfeited), valueColor = Bad)
                Divider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Refund to resident", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text(Fmt.money(s.refund), style = MaterialTheme.typography.titleLarge, color = Brand, modifier = Modifier.testTag("refund"))
                }
                if (s.residentOwes > 0) Text("Resident still owes ${Fmt.money(s.residentOwes)} — collect it before signing off.", color = Bad, style = MaterialTheme.typography.bodySmall)
            }
            if (s.refund > 0) {
                Text("Refund method", style = MaterialTheme.typography.labelLarge)
                Choice(listOf("UPI", "Cash", "Bank transfer"), method, { method = it })
                Input(refRef, { refRef = it }, "Refund reference / UTR")
            }
            Input(notes, { notes = it }, "Notes / damage details", singleLine = false, minLines = 2)

            SectionTitle("6. Acknowledgement")
            Text(Defaults.checkoutAck, style = MaterialTheme.typography.bodySmall, color = Muted)
            SignatureField("Resident signature", rSign, { rSign = it })
            SignatureField("Owner / Representative signature", oSign, { oSign = it })
            Spacer(Modifier.height(4.dp))
            PrimaryButton("Complete checkout", modifier = Modifier.tourTarget("completecheckout"), onClick = {
                when {
                    !allDone -> ctx.toast("Tick every checklist item first")
                    s.residentOwes > 0 -> ctx.toast("Collect the remaining ${Fmt.money(s.residentOwes)} first")
                    rSign == null || oSign == null -> ctx.toast("Both signatures are needed")
                    else -> {
                        val rec = CheckoutRecord(
                            residentId = r.id, checkoutDate = date, checkoutTime = time,
                            items = Checklist.allKeys.map { CheckItem(it, items[it] == true, remarks[it] ?: "") },
                            duesAtCheckout = s.dues, depositHeld = s.depositHeld, deductions = deductions, forfeited = s.forfeited,
                            adjustedFromDeposit = s.adjusted, refund = s.refund, residentOwes = s.residentOwes,
                            refundMethod = if (s.refund > 0) method else "", refundReference = refRef.trim(), refundDate = date,
                            notes = notes.trim(), residentSignature = rSign, ownerSignature = oSign, completedAt = Ops.now(),
                        )
                        if (store.tryUpdate(ctx) { Ops.completeCheckout(it, rec, s) }) {
                            val after = store.data.value
                            // (The guided demo stays in the app instead of opening the share sheet.)
                            if (!tour.active) try { Docs.share(ctx, Pdfs.checkout(ctx, after, after.resident(r.id)!!, rec), "application/pdf", "Checkout – ${r.fullName}") } catch (e: Exception) { }
                            ctx.toast("${r.fullName} checked out")
                            nav.back()
                        }
                    }
                }
            })
            Spacer(Modifier.height(24.dp))
        }
    }
    if (pay) RecordPaymentDialog(bal.dues, bal.depositDue, { pay = false }) { kind, amt, m, ref, dt -> store.tryUpdate(ctx) { Ops.recordPayment(it, r.id, kind, amt, m, ref, dt) } }
    if (charge) AddChargeDialog({ charge = false }) { label, amt -> store.tryUpdate(ctx) { Ops.addCharge(it, r.id, label, amt, checkout) } }
}
