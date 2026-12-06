package com.pgmanager.app.ui.owner

import com.pgmanager.app.ui.tour.ARJUN_EMAIL
import com.pgmanager.app.ui.tour.TourReport
import com.pgmanager.app.ui.tour.TourFill
import com.pgmanager.app.ui.tour.tourTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.Resident
import com.pgmanager.app.logic.Billing
import com.pgmanager.app.logic.Ops
import com.pgmanager.app.logic.Validate
import com.pgmanager.app.ui.LocalNav
import com.pgmanager.app.ui.LocalStore
import com.pgmanager.app.ui.Screen
import com.pgmanager.app.ui.components.AppScaffold
import com.pgmanager.app.ui.components.Choice
import com.pgmanager.app.ui.components.DateField
import com.pgmanager.app.ui.components.DocSlot
import com.pgmanager.app.ui.components.EmptyState
import com.pgmanager.app.ui.components.Input
import com.pgmanager.app.ui.components.KeyValue
import com.pgmanager.app.ui.components.Panel
import com.pgmanager.app.ui.components.PrimaryButton
import com.pgmanager.app.ui.components.SecondaryButton
import com.pgmanager.app.ui.components.SectionTitle
import com.pgmanager.app.ui.components.SignatureField
import com.pgmanager.app.ui.theme.Brand
import com.pgmanager.app.ui.theme.BrandSoft
import com.pgmanager.app.ui.theme.Good
import com.pgmanager.app.ui.theme.GoodSoft
import com.pgmanager.app.ui.theme.Muted
import com.pgmanager.app.ui.tryUpdate
import com.pgmanager.app.util.Docs
import com.pgmanager.app.util.Fmt
import com.pgmanager.app.util.Pdfs
import com.pgmanager.app.util.toast
import java.time.LocalDate

/** Sample details for demos: keeps what's already filled in (e.g. from a booking) and completes the rest. */
fun sampleResident(r: Resident): Resident {
    val last = r.fullName.trim().split(" ").drop(1).lastOrNull() ?: "Sharma"
    return r.copy(
        fullName = r.fullName.ifBlank { "Aditi Sharma" },
        phone = r.phone.ifBlank { "9876512345" },
        guardianName = r.guardianName.ifBlank { "Rajesh $last" },
        dob = r.dob.ifBlank { "2003-04-18" },
        address = r.address.ifBlank { "14, Station Road, Near Clock Tower" },
        city = r.city.ifBlank { "Tezpur" },
        state = r.state.ifBlank { "Assam" },
        zip = r.zip.ifBlank { "784001" },
        occupation = r.occupation.ifBlank { "Student" },
        institution = r.institution.ifBlank { if (r.occupation == "Working") "Infosys" else "Gauhati University" },
        course = r.course.ifBlank { if (r.occupation == "Working") "Analyst" else "MBA" },
        idType = "Aadhaar",
        idNumber = r.idNumber.ifBlank { "345678901234" },
        emergencyName = r.emergencyName.ifBlank { "Rajesh $last" },
        emergencyRelation = r.emergencyRelation.ifBlank { "Father" },
        emergencyPhone = r.emergencyPhone.ifBlank { "9864012345" },
    )
}

private val steps = listOf("Personal", "Occupation", "Documents", "Room & rent", "Agreement")
val idTypes = listOf("Aadhaar", "PAN", "Passport", "Driving Licence", "Voter ID", "College / Company ID")

@Composable
fun AdmissionScreen(d: AppData, bookingId: String?, roomId: String?) {
    val nav = LocalNav.current
    val store = LocalStore.current
    val ctx = LocalContext.current
    val p = d.property!!
    val cloud = store.isCloud
    val booking = d.bookings.firstOrNull { it.id == bookingId }
    var r by remember {
        val room = d.room(booking?.roomId ?: roomId)
        mutableStateOf(
            Resident(
                fullName = booking?.name ?: "", phone = booking?.phone ?: "", email = booking?.email ?: "",
                occupation = booking?.occupation?.takeIf { it == "Student" || it == "Working" } ?: "Student",
                roomId = room?.id ?: "", monthlyRent = room?.rent ?: 0, deposit = room?.deposit ?: 0,
                admissionDate = booking?.moveIn ?: LocalDate.now().toString(), bookingId = bookingId,
                ownerSignature = d.residents.lastOrNull { it.ownerSignature != null }?.ownerSignature,
            )
        )
    }
    var step by remember { mutableStateOf(0) }
    var tried by remember { mutableStateOf(false) }
    var depositNow by remember { mutableStateOf(true) }
    var agreed by remember { mutableStateOf(false) }

    fun errors(s: Int): List<String> = buildList {
        when (s) {
            0 -> {
                if (r.fullName.isBlank()) add("name")
                if (!Validate.phone(r.phone)) add("phone")
                if (r.guardianName.isBlank()) add("guardian")
                if (r.address.isBlank()) add("address")
                if (r.zip.isNotBlank() && !Validate.pin(r.zip)) add("zip")
                if (!Validate.email(r.email) || (cloud && r.email.isBlank())) add("email")
            }
            1 -> {
                if (Validate.idNumber(r.idType, r.idNumber) != null) add("id")
                if (r.emergencyName.isBlank()) add("ename")
                if (!Validate.phone(r.emergencyPhone)) add("ephone")
            }
            2 -> {
                if (r.photo == null) add("photo")
                if (r.idFront == null) add("idFront")
            }
            3 -> {
                if (d.room(r.roomId) == null) add("room")
                if (r.monthlyRent <= 0) add("rent")
                if (r.admissionDate.isBlank()) add("date")
            }
            4 -> {
                if (!agreed) add("agree")
                if (r.residentSignature == null) add("rsign")
                if (r.ownerSignature == null) add("osign")
            }
        }
    }
    val errs = if (tried) errors(step) else emptyList()
    // Guided demo: report the step and fill in what the current step needs.
    TourReport("adm:$step")
    TourFill("adm-personal") { r = sampleResident(r).copy(email = ARJUN_EMAIL); tried = false }
    TourFill("adm-docs") {
        r = r.copy(photo = Docs.copyAsset(ctx, "demo/arjun-photo.jpg"), idFront = Docs.copyAsset(ctx, "demo/arjun-id-front.jpg"), idBack = Docs.copyAsset(ctx, "demo/arjun-id-back.jpg"))
    }
    TourFill("adm-sign") {
        agreed = true
        r = r.copy(residentSignature = Docs.demoSignature(ctx, r.fullName), ownerSignature = r.ownerSignature ?: Docs.demoSignature(ctx, "R. Baruah"))
    }
    fun e(key: String, msg: String) = if (key in errs) msg else null

    AppScaffold(
        title = if (booking != null) "Admission for ${booking.name}" else "New admission",
        subtitle = "Step ${step + 1} of ${steps.size} • ${steps[step]}",
        onBack = { if (step > 0) { step--; tried = false } else nav.back() },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (step > 0) SecondaryButton("Back", { step--; tried = false }, Modifier.weight(0.4f).height(52.dp))
                PrimaryButton(
                    if (step == steps.lastIndex) "Complete admission" else "Next",
                    onClick = {
                        tried = true
                        if (errors(step).isNotEmpty()) { ctx.toast(if (step == 4) "Please agree and collect both signatures" else "Please fill the highlighted fields"); return@PrimaryButton }
                        tried = false
                        if (step < steps.lastIndex) step++ else {
                            val ok = store.tryUpdate(ctx) { Ops.admit(it, r, depositNow, LocalDate.now()).first }
                            if (ok) nav.replace(Screen.AdmissionDone(r.id))
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("next").tourTarget("next"),
                )
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            LinearProgressIndicator(
                progress = { (step + 1f) / steps.size },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = Brand, trackColor = BrandSoft,
            )
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (step) {
                    0 -> {
                        if (!cloud) {
                            // Demo only: skip the typing so a demo can get to photos, rules and signatures quickly.
                            Panel(color = com.pgmanager.app.ui.theme.AmberSoft, padding = 12.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Demo shortcut", style = MaterialTheme.typography.titleSmall)
                                        Text("Fills the personal, occupation and emergency details with sample data", style = MaterialTheme.typography.bodySmall, color = Muted)
                                    }
                                    androidx.compose.material3.TextButton(
                                        onClick = { r = sampleResident(r); tried = false; ctx.toast("Sample details filled — tap Next") },
                                        modifier = Modifier.testTag("autofill"),
                                    ) { Text("Fill sample details") }
                                }
                            }
                        }
                        SectionTitle("Resident information")
                        Input(r.fullName, { r = r.copy(fullName = it) }, "Full name", error = e("name", "Required"))
                        Input(r.phone, { r = r.copy(phone = it) }, "Phone no", keyboard = KeyboardType.Phone, prefix = "+91 ", error = e("phone", "Enter a valid 10-digit mobile number"))
                        Input(r.email, { r = r.copy(email = it.trim()) }, if (cloud) "Gmail address (to sign in)" else "Email (optional)", keyboard = KeyboardType.Email,
                            error = e("email", if (cloud && r.email.isBlank()) "Needed so they can sign in with Google" else "Check the email"))
                        Input(r.guardianName, { r = r.copy(guardianName = it) }, "Father / Guardian name", error = e("guardian", "Required"))
                        DateField("Date of birth", r.dob, { r = r.copy(dob = it) })
                        Input(r.address, { r = r.copy(address = it) }, "Permanent address", singleLine = false, minLines = 2, error = e("address", "Required"))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Input(r.city, { r = r.copy(city = it) }, "City", Modifier.weight(1f))
                            Input(r.state, { r = r.copy(state = it) }, "State", Modifier.weight(1f))
                        }
                        Input(r.zip, { r = r.copy(zip = it.filter(Char::isDigit).take(6)) }, "PIN code", keyboard = KeyboardType.Number, error = e("zip", "6-digit PIN code"))
                    }
                    1 -> {
                        SectionTitle("Occupation & verification")
                        Choice(listOf("Student", "Working", "Other"), r.occupation, { r = r.copy(occupation = it) })
                        Input(r.institution, { r = r.copy(institution = it) }, if (r.occupation == "Working") "Company name" else "College / Institute name")
                        Input(r.course, { r = r.copy(course = it) }, if (r.occupation == "Working") "Designation" else "Course")
                        Text("ID proof type", style = MaterialTheme.typography.labelLarge)
                        Choice(idTypes, r.idType, { r = r.copy(idType = it) })
                        Input(r.idNumber, { r = r.copy(idNumber = it.uppercase()) }, "ID number", error = if ("id" in errs) Validate.idNumber(r.idType, r.idNumber) else null)
                        SectionTitle("Emergency contact")
                        Input(r.emergencyName, { r = r.copy(emergencyName = it) }, "Emergency contact name", error = e("ename", "Required"))
                        Choice(listOf("Father", "Mother", "Guardian", "Sibling", "Spouse", "Friend"), r.emergencyRelation, { r = r.copy(emergencyRelation = it) })
                        Input(r.emergencyPhone, { r = r.copy(emergencyPhone = it) }, "Emergency phone", keyboard = KeyboardType.Phone, prefix = "+91 ", error = e("ephone", "Enter a valid mobile number"))
                    }
                    2 -> {
                        SectionTitle("Documents")
                        Text("Take a clear photo of the resident and their ${r.idType}. They're stored on this phone and attached to the admission form.", color = Muted, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DocSlot("Resident photo", r.photo, { r = r.copy(photo = it) }, Modifier.weight(1f), required = true, error = "photo" in errs)
                            DocSlot("${r.idType} — front", r.idFront, { r = r.copy(idFront = it) }, Modifier.weight(1f), required = true, error = "idFront" in errs)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DocSlot("${r.idType} — back", r.idBack, { r = r.copy(idBack = it) }, Modifier.weight(1f))
                            DocSlot("Other (college/company ID)", r.otherDoc, { r = r.copy(otherDoc = it) }, Modifier.weight(1f))
                        }
                    }
                    3 -> {
                        SectionTitle("Choose a room")
                        val rooms = d.rooms.filter { d.freeBedsForAdmission(it, bookingId) > 0 || it.id == r.roomId }.sortedBy { it.number }
                        if (rooms.isEmpty()) EmptyState("No free beds", "Add a room or free up a bed first.")
                        rooms.forEach { room ->
                            val sel = room.id == r.roomId
                            Panel(
                                onClick = { r = r.copy(roomId = room.id, monthlyRent = room.rent, deposit = room.deposit) },
                                color = if (sel) BrandSoft else MaterialTheme.colorScheme.surface, padding = 12.dp,
                                modifier = Modifier.testTag("room:${room.number}"),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Room ${room.number} • ${room.type.label}", style = MaterialTheme.typography.titleSmall)
                                        Text("${d.freeBedsForAdmission(room, bookingId)} of ${room.beds} beds free • ${Fmt.money(room.rent)}/month", style = MaterialTheme.typography.bodySmall, color = Muted)
                                    }
                                    if (sel) Icon(Icons.Outlined.CheckCircle, null, tint = Brand)
                                }
                            }
                        }
                        if ("room" in errs) Text("Choose a room", color = MaterialTheme.colorScheme.error)
                        SectionTitle("Rent & deposit")
                        DateField("Date of admission", r.admissionDate, { r = r.copy(admissionDate = it) })
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Input(if (r.monthlyRent == 0L) "" else r.monthlyRent.toString(), { r = r.copy(monthlyRent = it.filter(Char::isDigit).take(7).toLongOrNull() ?: 0) }, "Monthly rent", Modifier.weight(1f), KeyboardType.Number, prefix = "₹ ", error = e("rent", "Required"))
                            Input(if (r.deposit == 0L) "" else r.deposit.toString(), { r = r.copy(deposit = it.filter(Char::isDigit).take(7).toLongOrNull() ?: 0) }, "Security deposit", Modifier.weight(1f), KeyboardType.Number, prefix = "₹ ")
                        }
                        Text("Payment mode", style = MaterialTheme.typography.labelLarge)
                        Choice(listOf("UPI", "Cash", "Bank transfer"), r.paymentMode, { r = r.copy(paymentMode = it) })
                        Panel(padding = 12.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Deposit received now", style = MaterialTheme.typography.titleSmall)
                                    Text("Turn off if the resident will pay it later in the app", style = MaterialTheme.typography.bodySmall, color = Muted)
                                }
                                Switch(depositNow, { depositNow = it })
                            }
                        }
                        val adm = runCatching { LocalDate.parse(r.admissionDate) }.getOrNull()
                        if (adm != null && r.monthlyRent > 0) Text(
                            "First month's rent: ${Fmt.money(Billing.firstMonthRent(r.monthlyRent, adm))}" + if (adm.dayOfMonth != 1) " (pro-rated from the ${adm.dayOfMonth}${Billing.ordinal(adm.dayOfMonth)})" else "",
                            style = MaterialTheme.typography.bodySmall, color = Muted,
                        )
                    }
                    4 -> {
                        val room = d.room(r.roomId)
                        Panel(color = BrandSoft) {
                            Text("Summary", style = MaterialTheme.typography.titleMedium)
                            KeyValue("Resident", r.fullName)
                            KeyValue("Room", "${room?.number} • ${room?.type?.label}")
                            KeyValue("Admission", Fmt.date(r.admissionDate))
                            KeyValue("Monthly rent", Fmt.money(r.monthlyRent))
                            KeyValue("Security deposit", Fmt.money(r.deposit))
                            KeyValue("Rent due by", "${p.rentDueDay}${Billing.ordinal(p.rentDueDay)} of every month")
                            KeyValue("Late fine", Fmt.money(p.lateFee))
                            KeyValue("Notice period", "${p.noticeDays} days")
                            KeyValue("Lock-in", "${p.lockInMonths} months")
                        }
                        SectionTitle("Rules & regulations")
                        Panel {
                            p.rules.forEachIndexed { i, rule ->
                                Row(Modifier.padding(vertical = 4.dp)) {
                                    Text("${i + 1}.", color = Muted, modifier = Modifier.width(24.dp))
                                    Text(rule, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        SectionTitle("Consent & agreement")
                        Text(p.consent, style = MaterialTheme.typography.bodySmall)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("agree")) {
                            Checkbox(agreed, { agreed = it })
                            Text("${r.fullName.ifBlank { "The resident" }} has read and agrees to the rules, rent and deposit terms", style = MaterialTheme.typography.bodyMedium,
                                color = if ("agree" in errs) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                        }
                        SignatureField("Resident signature", r.residentSignature, { r = r.copy(residentSignature = it) })
                        SignatureField("Owner / Manager signature", r.ownerSignature, { r = r.copy(ownerSignature = it) })
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun AdmissionDoneScreen(d: AppData, id: String) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val r = d.resident(id) ?: return
    val bal = Billing.balance(d.ledgerOf(r.id))
    AppScaffold("Admission complete", r.regNo, onBack = { nav.back() }) { pad ->
        Column(Modifier.padding(pad).padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(shape = RoundedCornerShape(50), color = GoodSoft, modifier = Modifier.size(84.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.CheckCircle, null, tint = Good, modifier = Modifier.size(48.dp)) }
            }
            Text("${r.fullName} is admitted", style = MaterialTheme.typography.headlineSmall)
            Text("Room ${d.room(r.roomId)?.number} • Bed ${r.bedNo} • from ${Fmt.date(r.admissionDate)}", color = Muted)
            Panel {
                KeyValue("Registration no.", r.regNo)
                KeyValue("Rent due now", Fmt.money(bal.dues.coerceAtLeast(0)))
                KeyValue("Deposit held", Fmt.money(bal.depositHeld))
                if (bal.depositDue > 0) KeyValue("Deposit to collect", Fmt.money(bal.depositDue))
                Text("${r.fullName.split(" ").first()} can now sign in as a resident with +91 ${r.phone} to pay rent and raise complaints.", style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 8.dp))
            }
            PrimaryButton("Share signed admission form", {
                try { Docs.share(ctx, Pdfs.admission(ctx, d, r), "application/pdf", "Admission form – ${r.fullName}") } catch (e: Exception) { ctx.toast("Couldn't create the PDF") }
            }, icon = Icons.Outlined.Share)
            SecondaryButton("Open admission form", {
                try { Docs.open(ctx, Pdfs.admission(ctx, d, r), "application/pdf") } catch (e: Exception) { ctx.toast("Couldn't create the PDF") }
            }, Modifier.fillMaxWidth(), Icons.Outlined.Description)
            SecondaryButton("View resident", { nav.replace(Screen.ResidentDetail(r.id)) }, Modifier.fillMaxWidth())
            androidx.compose.material3.TextButton(onClick = { nav.back() }, modifier = Modifier.testTag("done")) { Text("Done", color = Brand, fontWeight = FontWeight.SemiBold) }
        }
    }
}
