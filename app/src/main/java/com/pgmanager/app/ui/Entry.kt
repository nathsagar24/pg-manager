package com.pgmanager.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.Property
import com.pgmanager.app.data.ResidentStatus
import com.pgmanager.app.logic.Ops
import com.pgmanager.app.logic.Validate
import com.pgmanager.app.ui.components.AppScaffold
import com.pgmanager.app.ui.components.IconBadge
import com.pgmanager.app.ui.components.Input
import com.pgmanager.app.ui.components.Panel
import com.pgmanager.app.ui.components.PrimaryButton
import com.pgmanager.app.ui.components.SectionTitle
import com.pgmanager.app.ui.theme.Amber
import com.pgmanager.app.ui.theme.AmberSoft
import com.pgmanager.app.ui.theme.Brand
import com.pgmanager.app.ui.theme.BrandDark
import com.pgmanager.app.ui.theme.BrandSoft
import com.pgmanager.app.ui.theme.Info
import com.pgmanager.app.ui.theme.InfoSoft
import com.pgmanager.app.ui.theme.Muted
import com.pgmanager.app.util.toast
import java.time.LocalDate

@Composable
fun WelcomeScreen(data: AppData) {
    val nav = LocalNav.current
    val store = LocalStore.current
    val session = LocalSession.current
    val tour = com.pgmanager.app.ui.tour.LocalTour.current
    val ctx = LocalContext.current
    val p = data.property
    val startTour = { tour.start(com.pgmanager.app.ui.tour.TourCtx(data, nav, session, ctx)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(
            Modifier.fillMaxWidth()
                .background(Brand)
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp)
        ) {
            Column {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Apartment, null, tint = Amber, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(20.dp))
                Text(p?.name ?: "RentNest", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(
                    if (p != null) listOf(p.address, p.city).filter { it.isNotBlank() }.joinToString(", ")
                    else "Run your PG or hostel from your phone — admissions, rent, complaints and checkouts in one place.",
                    color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        Column(Modifier.padding(20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!tour.active) {
                Panel(onClick = startTour, color = Brand, modifier = Modifier.testTag("tour:start")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Outlined.PlayCircle, Brand, Color(0xFFF3EFE4), 46.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text("Guided tour", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text("Follow Arjun from finding a PG to checking out. Just tap the highlighted buttons.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                        }
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = Color.White)
                    }
                }
            }
            if (p == null) {
                Text("Get started", style = MaterialTheme.typography.titleMedium)
                RoleCard(Icons.Outlined.Storefront, "Set up my PG / hostel", "Add your property, rules, UPI ID and rooms", Brand, BrandSoft) { nav.go(Screen.Setup) }
                RoleCard(Icons.Outlined.Search, "Explore with demo data", "A sample PG with rooms, residents and payments", Info, InfoSoft) {
                    store.update { Ops.demo(LocalDate.now()) }
                }
            } else {
                Text("Continue as", style = MaterialTheme.typography.titleMedium)
                RoleCard(Icons.Outlined.Storefront, "Owner / Manager", "Admissions, rent, rooms, complaints, checkouts", Brand, BrandSoft) { nav.go(Screen.OwnerLogin) }
                RoleCard(Icons.Outlined.Person, "Resident", "Pay rent, see your ledger, raise a complaint", com.pgmanager.app.ui.theme.AmberInk, AmberSoft) { nav.go(Screen.ResidentLogin) }
                RoleCard(Icons.Outlined.Search, "Looking for a room", "See vacancies and book a bed", Info, InfoSoft) { nav.go(Screen.Vacancies) }
            }
        }
    }
}

@Composable
private fun RoleCard(icon: ImageVector, title: String, text: String, tint: Color, bg: Color, onClick: () -> Unit) {
    Panel(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tint, bg, 46.dp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = Muted)
        }
    }
}

/** The property form, used for first-time setup and later in Settings. */
@Composable
fun PropertyForm(initial: Property, saveLabel: String, cloud: Boolean = false, onSave: (Property) -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(initial.name) }
    var address by remember { mutableStateOf(initial.address) }
    var city by remember { mutableStateOf(initial.city) }
    var phone by remember { mutableStateOf(initial.phone) }
    var email by remember { mutableStateOf(initial.email) }
    var upi by remember { mutableStateOf(initial.upiId) }
    var upiName by remember { mutableStateOf(initial.upiName) }
    var dueDay by remember { mutableStateOf(initial.rentDueDay.toString()) }
    var lateFee by remember { mutableStateOf(initial.lateFee.toString()) }
    var notice by remember { mutableStateOf(initial.noticeDays.toString()) }
    var lockIn by remember { mutableStateOf(initial.lockInMonths.toString()) }
    var prefix by remember { mutableStateOf(initial.regPrefix) }
    var pin by remember { mutableStateOf(initial.ownerPin) }
    var rules by remember { mutableStateOf(initial.rules) }
    var listed by remember { mutableStateOf(initial.listed) }
    var photos by remember { mutableStateOf(initial.photos) }
    var merchant by remember { mutableStateOf(initial.upiMerchant) }
    var mc by remember { mutableStateOf(initial.upiMerchantCode) }
    var newRule by remember { mutableStateOf("") }
    var tried by remember { mutableStateOf(false) }

    fun err(cond: Boolean, msg: String) = if (tried && cond) msg else null
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("Property")
        Input(name, { name = it }, "PG / Hostel name", error = err(name.isBlank(), "Required"))
        Input(address, { address = it }, "Address", error = err(address.isBlank(), "Required"))
        Input(city, { city = it }, "City, State")
        Input(phone, { phone = it }, "Contact phone", keyboard = KeyboardType.Phone, error = err(!Validate.phone(phone), "Enter a 10-digit mobile number"))
        Input(email, { email = it }, "Email", keyboard = KeyboardType.Email, error = err(!Validate.email(email), "Check the email"))
        com.pgmanager.app.ui.components.PhotosEditor(photos, { photos = it }, "Photos of your PG", Modifier.padding(top = 6.dp))
        SectionTitle("Rent collection")
        Input(upi, { upi = it }, "UPI ID for rent", placeholder = "yourname@okaxis", error = err(!Validate.upi(upi), "Enter a UPI ID like name@bank"))
        Input(upiName, { upiName = it }, "Name on UPI account")
        Panel(padding = 12.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("This is a business UPI ID", style = MaterialTheme.typography.titleSmall)
                    Text("From PhonePe Business, Paytm Business or Google Pay for Business. Residents can then pay in one tap. " +
                        "With a personal UPI ID, banks block in-app payments, so residents pay by scanning a QR code instead.",
                        style = MaterialTheme.typography.bodySmall, color = Muted)
                }
                androidx.compose.material3.Switch(merchant, { merchant = it }, modifier = Modifier.padding(start = 8.dp))
            }
            if (merchant) Input(mc, { mc = it.filter(Char::isDigit).take(4) }, "Merchant code (MCC, optional)", keyboard = KeyboardType.Number, placeholder = "e.g. 7011")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Input(dueDay, { dueDay = it.filter(Char::isDigit).take(2) }, "Rent due by (day)", Modifier.weight(1f), KeyboardType.Number)
            Input(lateFee, { lateFee = it.filter(Char::isDigit).take(6) }, "Late fine (₹)", Modifier.weight(1f), KeyboardType.Number)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Input(notice, { notice = it.filter(Char::isDigit).take(3) }, "Notice (days)", Modifier.weight(1f), KeyboardType.Number)
            Input(lockIn, { lockIn = it.filter(Char::isDigit).take(2) }, "Lock-in (months)", Modifier.weight(1f), KeyboardType.Number)
        }
        SectionTitle(if (cloud) "Registration & listing" else "Access")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Input(prefix, { prefix = it.uppercase().filter(Char::isLetterOrDigit).take(4) }, "Reg. no. prefix", Modifier.weight(1f))
            if (!cloud) Input(pin, { pin = it.filter(Char::isDigit).take(4) }, "Owner PIN", Modifier.weight(1f), KeyboardType.NumberPassword, error = err(pin.length != 4, "4 digits"))
        }
        if (cloud) Panel(padding = 12.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Show my PG to people looking for rooms", style = MaterialTheme.typography.titleSmall)
                    Text("Rooms with free beds appear in “Find a room”", style = MaterialTheme.typography.bodySmall, color = Muted)
                }
                androidx.compose.material3.Switch(listed, { listed = it })
            }
        }
        SectionTitle("Rules & regulations")
        Text("Residents agree to these when they sign the admission form.", color = Muted, style = MaterialTheme.typography.bodySmall)
        rules.forEachIndexed { i, r ->
            Panel(padding = 10.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}.", color = Muted, modifier = Modifier.width(24.dp))
                    Text(r, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    IconButton(onClick = { rules = rules.filterIndexed { j, _ -> j != i } }) { Icon(Icons.Outlined.Close, "Remove rule", tint = Muted) }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Input(newRule, { newRule = it }, "Add a rule", Modifier.weight(1f))
            IconButton(onClick = { if (newRule.isNotBlank()) { rules = rules + newRule.trim(); newRule = "" } }) { Icon(Icons.Outlined.Add, "Add rule") }
        }
        Spacer(Modifier.height(8.dp))
        PrimaryButton(saveLabel, onClick = {
            tried = true
            val ok = name.isNotBlank() && address.isNotBlank() && Validate.phone(phone) && Validate.email(email) && Validate.upi(upi) && (cloud || pin.length == 4)
            if (!ok) { ctx.toast("Please fix the highlighted fields"); return@PrimaryButton }
            onSave(
                initial.copy(
                    name = name.trim(), address = address.trim(), city = city.trim(), phone = Validate.normalizePhone(phone), email = email.trim(),
                    upiId = upi.trim(), upiName = upiName.trim().ifBlank { name.trim() }, rentDueDay = (dueDay.toIntOrNull() ?: 7).coerceIn(1, 28),
                    lateFee = lateFee.toLongOrNull() ?: 0, noticeDays = notice.toIntOrNull() ?: 30, lockInMonths = lockIn.toIntOrNull() ?: 0,
                    regPrefix = prefix.ifBlank { "PG" }, ownerPin = pin, rules = rules, listed = listed, photos = photos, upiMerchant = merchant, upiMerchantCode = mc,
                )
            )
        })
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun SetupScreen(data: AppData) {
    val nav = LocalNav.current
    val store = LocalStore.current
    AppScaffold("Set up your PG", "You can change all of this later", onBack = { nav.back() }) { pad ->
        Box(Modifier.padding(pad)) {
            PropertyForm(data.property ?: Property(), "Save and continue") { p ->
                store.update { it.copy(property = p) }
                nav.reset(Screen.Welcome); nav.go(Screen.Owner)
            }
        }
    }
}

@Composable
fun OwnerLoginScreen(data: AppData) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    var pin by remember { mutableStateOf("") }
    AppScaffold("Owner sign-in", onBack = { nav.back() }) { pad ->
        Column(Modifier.padding(pad).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(Icons.Outlined.Lock, Brand, BrandSoft, 56.dp)
            Text("Enter your 4-digit owner PIN", style = MaterialTheme.typography.titleMedium)
            Input(pin, { pin = it.filter(Char::isDigit).take(4) }, "PIN", keyboard = KeyboardType.NumberPassword)
            PrimaryButton("Continue", onClick = {
                if (pin == data.property?.ownerPin) nav.replace(Screen.Owner) else ctx.toast("Wrong PIN")
            })
        }
    }
}

@Composable
fun ResidentLoginScreen(data: AppData) {
    val nav = LocalNav.current
    val ctx = LocalContext.current
    var phone by remember { mutableStateOf("") }
    AppScaffold("Resident sign-in", onBack = { nav.back() }) { pad ->
        Column(Modifier.padding(pad).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(Icons.Outlined.Person, com.pgmanager.app.ui.theme.AmberInk, AmberSoft, 56.dp)
            Text("Enter the mobile number you gave at admission", style = MaterialTheme.typography.titleMedium)
            Input(phone, { phone = it }, "Mobile number", keyboard = KeyboardType.Phone, prefix = "+91 ")
            PrimaryButton("Continue", onClick = {
                val n = Validate.normalizePhone(phone)
                val r = data.residents.filter { it.phone == n }.minByOrNull { if (it.status == ResidentStatus.CHECKED_OUT) 1 else 0 }
                if (r == null) ctx.toast("No resident found with this number. Ask your PG owner to complete your admission.")
                else nav.replace(Screen.ResidentApp(r.id))
            })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Not a resident yet?", color = Muted)
                TextButton(onClick = { nav.replace(Screen.Vacancies) }) { Text("Find a room") }
            }
        }
    }
}

@Composable
fun FooterActions(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).navigationBarsPadding().padding(16.dp)) { content() }
}
