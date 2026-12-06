package com.pgmanager.app.ui.resident

import com.pgmanager.app.ui.tour.TourReport
import com.pgmanager.app.ui.tour.TourFill
import com.pgmanager.app.ui.tour.tourTarget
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.asImageBitmap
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
                        modifier = Modifier.testTag("tab:$l").tourTarget("tab:$l"),
                        colors = NavigationBarItemDefaults.colors(indicatorColor = BrandSoft, selectedIconColor = Brand, selectedTextColor = Brand),
                    )
                }
            }
        },
        fab = {
            if (tab == 2 && r.status != ResidentStatus.CHECKED_OUT) ExtendedFloatingActionButton(
                onClick = { nav.go(Screen.NewGrievance(r.id)) }, icon = { Icon(Icons.Outlined.Add, null) }, text = { Text("Raise complaint") },
                containerColor = Brand, contentColor = Color.White, modifier = Modifier.testTag("fab").tourTarget("raise"),
            )
        },
    ) { pad ->
        TourReport("res:tab:$tab")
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
                            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(54.dp).testTag("payrent").tourTarget("payrent"),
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

private data class UpiApp(val pkg: String?, val label: String)

/** UPI apps installed on this phone, best first: the one that worked last time, Google Pay last. */
private fun upiApps(ctx: android.content.Context, uri: String): List<UpiApp> {
    val pm = ctx.packageManager
    val generic = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
    val handlers = try { pm.queryIntentActivities(generic, 0).map { it.activityInfo.packageName } } catch (e: Exception) { emptyList() }
    val known = Upi.knownApps.map { it.first }.filter { pkg -> try { pm.getPackageInfo(pkg, 0); true } catch (e: Exception) { false } }
    val last = ctx.getSharedPreferences("session", 0).getString("upiApp", null)
    return (known + handlers).distinct().filter { it != ctx.packageName }
        .sortedWith(compareBy({ it != last }, { it == Upi.GPAY }, { pkg -> Upi.knownApps.indexOfFirst { it.first == pkg }.let { i -> if (i < 0) 99 else i } }))
        .map { pkg ->
            val label = Upi.knownApps.firstOrNull { it.first == pkg }?.second
                ?: try { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() } catch (e: Exception) { pkg }
            UpiApp(pkg, label + if (pkg == last) " · worked last time" else "")
        }
}

private fun qrBitmap(text: String, size: Int = 720): android.graphics.Bitmap {
    val m = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, size, size)
    val bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.RGB_565)
    for (x in 0 until size) for (y in 0 until size) bmp.setPixel(x, y, if (m[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    return bmp
}

/** Saves the QR to Pictures/RentNest so any UPI app can "scan from gallery". Returns false if it couldn't. */
private fun saveToGallery(ctx: android.content.Context, bmp: android.graphics.Bitmap, name: String): Boolean = try {
    if (android.os.Build.VERSION.SDK_INT >= 29) {
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/RentNest")
        }
        val uri = ctx.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
        ctx.contentResolver.openOutputStream(uri)!!.use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        true
    } else {
        // Older Android: hand the image to the share sheet (e.g. save to Photos / send to self).
        val f = java.io.File(ctx.cacheDir, "$name.png")
        f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        com.pgmanager.app.util.Docs.share(ctx, f, "image/png", "UPI QR code")
        true
    }
} catch (e: Exception) { false }

private fun openApp(ctx: android.content.Context, pkg: String): Boolean {
    val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
    return try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (e: Exception) { false }
}

/**
 * Pays the owner, then records the payment in the ledger.
 * Business UPI IDs: one tap in the resident's UPI app (the app reports success back).
 * Personal UPI IDs: banks block payments started by another app ("exceeded the bank limit"), so the resident
 * scans a QR code instead (save it, open their UPI app, scan from gallery) and enters the UTR for the owner to confirm.
 */
@Composable
fun PayDialog(d: AppData, r: Resident, kind: EntryKind, suggested: Long, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val store = LocalStore.current
    val p = d.property!!
    var amount by remember { mutableStateOf(suggested.coerceAtLeast(0).toString()) }
    var step by remember { mutableStateOf("choose") }   // choose | qr | utr
    var utr by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var tried by remember { mutableStateOf<UpiApp?>(null) }
    var showDirect by remember { mutableStateOf(p.upiMerchant) }
    val txnRef = remember { "RN" + System.currentTimeMillis() }
    val what = if (kind == EntryKind.PAYMENT) "Rent" else "Deposit"
    val payee = p.upiName.ifBlank { p.name }
    val a = amount.toLongOrNull() ?: 0
    val uri = Upi.uri(p.upiId, payee, a, "$what ${r.regNo} Room ${d.room(r.roomId)?.number ?: ""}", txnRef, p.upiMerchant, p.upiMerchantCode)
    val apps = remember(uri) { upiApps(ctx, uri) }
    val qr = remember(uri) { qrBitmap(uri) }
    TourReport("pay:$step")
    TourFill("utr") { utr = "412345678901" }

    fun record(status: PayStatus, ref: String, note: String) {
        store.tryUpdate(ctx) { Ops.recordPayment(it, r.id, kind, a, "UPI", ref, LocalDate.now(), status, note) }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val extras = res.data?.extras
        val response = res.data?.getStringExtra("response")
            ?: extras?.keySet()?.joinToString("&") { k -> "$k=${extras.get(k)}" }
        val result = Upi.parse(response)
        val app = tried?.label?.substringBefore(" ·") ?: "The UPI app"
        when (result.status) {
            Upi.Status.SUCCESS -> {
                tried?.pkg?.let { ctx.getSharedPreferences("session", 0).edit().putString("upiApp", it).apply() }
                record(PayStatus.CONFIRMED, result.reference, "$what paid via UPI"); ctx.toast("Payment successful"); onDone()
            }
            Upi.Status.SUBMITTED -> {
                record(PayStatus.PENDING, result.reference, "$what paid via UPI (processing)"); ctx.toast("Payment is processing — the owner will confirm it"); onDone()
            }
            Upi.Status.FAILURE -> problem = "$app didn't complete the payment. If it said “bank limit”, your bank is blocking payments " +
                "started from other apps — scan the QR code instead. No money is taken for a failed payment."
            Upi.Status.UNKNOWN -> problem = "$app didn't say whether it worked. If money left your account, enter the UTR. Otherwise scan the QR code."
        }
    }

    fun launchDirect(app: UpiApp) {
        if (a <= 0) { ctx.toast("Enter an amount"); return }
        problem = null; tried = app
        val i = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply { app.pkg?.let { setPackage(it) } }
        try { launcher.launch(i) } catch (e: ActivityNotFoundException) {
            problem = if (app.pkg == null) "No UPI app found on this phone. Scan the QR code from another phone, then enter the UTR." else "${app.label} couldn't open this payment."
        }
    }

    @Composable
    fun DirectButtons() {
        apps.forEach { app ->
            androidx.compose.material3.OutlinedButton(onClick = { launchDirect(app) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Text("Pay with ${app.label}", modifier = Modifier.weight(1f))
            }
        }
        androidx.compose.material3.OutlinedButton(
            onClick = { launchDirect(UpiApp(null, "your UPI app")) }, modifier = Modifier.fillMaxWidth().testTag("upipay"), shape = RoundedCornerShape(14.dp),
        ) { Text(if (apps.isEmpty()) "Pay with UPI" else "Choose another UPI app", modifier = Modifier.weight(1f)) }
    }

    when (step) {
        "choose" -> AlertDialog(
            onDismissRequest = onDone,
            title = { Text("Pay $what") },
            text = {
                Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("To $payee · ${p.upiId}", style = MaterialTheme.typography.bodySmall, color = Muted)
                    Input(amount, { amount = it.filter(Char::isDigit).take(7) }, "Amount", keyboard = KeyboardType.Number, prefix = "₹ ")
                    if (problem != null) Text(problem!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    if (p.upiMerchant) {
                        DirectButtons()
                        Row {
                            TextButton(onClick = { if (a > 0) step = "qr" else ctx.toast("Enter an amount") }) { Text("Show QR code") }
                            TextButton(onClick = { step = "utr" }) { Text("Already paid? Enter UTR") }
                        }
                    } else {
                        // Scan & pay
                        Text("Scan & pay — works with every UPI app", style = MaterialTheme.typography.titleSmall)
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            androidx.compose.foundation.Image(qr.asImageBitmap(), "UPI QR code for ${Fmt.money(a)}", Modifier.size(190.dp).testTag("payqr"))
                        }
                        Text("1. Save the QR  2. Open your UPI app → Scan → choose from gallery  3. Come back and enter the UTR",
                            style = MaterialTheme.typography.bodySmall, color = Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton("Save QR", {
                                if (a <= 0) ctx.toast("Enter an amount")
                                else if (saveToGallery(ctx, qr, "RentNest-${r.regNo}-$a")) ctx.toast("Saved to Pictures/RentNest") else ctx.toast("Couldn't save — take a screenshot instead")
                            }, Modifier.weight(1f))
                            SecondaryButton("Copy UPI ID", {
                                val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("UPI ID", p.upiId)); ctx.toast("UPI ID copied")
                            }, Modifier.weight(1f))
                        }
                        if (apps.any { it.pkg != null }) {
                            Text("Open your UPI app", style = MaterialTheme.typography.labelLarge)
                            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                apps.filter { it.pkg != null }.take(5).forEach { app ->
                                    androidx.compose.material3.AssistChip(onClick = { if (!openApp(ctx, app.pkg!!)) ctx.toast("Couldn't open ${app.label}") },
                                        label = { Text(app.label.substringBefore(" ·")) })
                                }
                            }
                        }
                        PrimaryButton("I've paid — enter UTR", { step = "utr" }, Modifier.tourTarget("paid"))
                        if (!showDirect) TextButton(onClick = { showDirect = true }) { Text("Try one-tap payment (your bank may block it)") }
                        else DirectButtons()
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } },
        )
        "qr" -> AlertDialog(
            onDismissRequest = onDone,
            title = { Text("Scan to pay ${Fmt.money(a)}") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    androidx.compose.foundation.Image(qr.asImageBitmap(), "UPI QR code", Modifier.fillMaxWidth().aspectRatio(1f))
                    Text("Scan with any UPI app — from another phone, or save it and use “scan from gallery”. Then enter the UTR.",
                        style = MaterialTheme.typography.bodySmall, color = Muted)
                    TextButton(onClick = { if (saveToGallery(ctx, qr, "RentNest-${r.regNo}-$a")) ctx.toast("Saved to Pictures/RentNest") }) { Text("Save QR to gallery") }
                }
            },
            confirmButton = { TextButton(onClick = { step = "utr" }) { Text("I've paid — enter UTR") } },
            dismissButton = { TextButton(onClick = { step = "choose" }) { Text("Back") } },
        )
        else -> AlertDialog(
            onDismissRequest = onDone,
            title = { Text("Report a payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Enter the 12-digit UTR / UPI reference shown in your UPI app after paying. The owner will confirm it.", style = MaterialTheme.typography.bodySmall, color = Muted)
                    Input(amount, { amount = it.filter(Char::isDigit).take(7) }, "Amount", keyboard = KeyboardType.Number, prefix = "₹ ")
                    Input(utr, { utr = it.trim() }, "UTR / reference number")
                }
            },
            confirmButton = {
                TextButton(modifier = Modifier.tourTarget("utrsubmit"), onClick = {
                    if (utr.length < 6) { ctx.toast("Enter the reference number"); return@TextButton }
                    if (a <= 0) { ctx.toast("Enter an amount"); return@TextButton }
                    record(PayStatus.PENDING, utr, "$what payment (reported by resident)"); ctx.toast("Sent to the owner for confirmation"); onDone()
                }) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { step = "choose" }) { Text("Back") } },
        )
    }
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
    // The notice card is the last item; scroll to it when the guided tour points at it.
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    val tour = com.pgmanager.app.ui.tour.LocalTour.current
    val noticeTarget = tour.isTarget("givenotice")
    androidx.compose.runtime.LaunchedEffect(noticeTarget) { if (noticeTarget) list.animateScrollToItem(3) }
    LazyColumn(state = list,contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    SecondaryButton("Give notice to vacate", { notice = true }, Modifier.padding(top = 8.dp).tourTarget("givenotice"))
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
