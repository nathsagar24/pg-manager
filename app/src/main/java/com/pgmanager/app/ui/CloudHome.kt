package com.pgmanager.app.ui

import android.app.Activity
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pgmanager.app.cloud.Cloud
import com.pgmanager.app.cloud.CloudStore
import com.pgmanager.app.cloud.Scope
import com.pgmanager.app.data.Property
import com.pgmanager.app.ui.components.AppScaffold
import com.pgmanager.app.ui.components.EmptyState
import com.pgmanager.app.ui.components.IconBadge
import com.pgmanager.app.ui.components.Input
import com.pgmanager.app.ui.components.Panel
import com.pgmanager.app.ui.components.Pill
import com.pgmanager.app.ui.components.PrimaryButton
import com.pgmanager.app.ui.components.SectionTitle
import com.pgmanager.app.ui.theme.AmberInk
import com.pgmanager.app.ui.theme.AmberSoft
import com.pgmanager.app.ui.theme.Brand
import com.pgmanager.app.ui.theme.BrandSoft
import com.pgmanager.app.ui.theme.Good
import com.pgmanager.app.ui.theme.GoodSoft
import com.pgmanager.app.ui.theme.Info
import com.pgmanager.app.ui.theme.InfoSoft
import com.pgmanager.app.ui.theme.Muted
import com.pgmanager.app.ui.theme.Track
import com.pgmanager.app.util.Fmt
import com.pgmanager.app.util.toast
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

/** Signs in with Google. Returns null when signed in, "" when the user cancelled, otherwise what went wrong. */
suspend fun googleSignIn(activity: Activity): String? = try {
    Cloud.signInWithGoogle(activity); null
} catch (e: androidx.credentials.exceptions.GetCredentialCancellationException) {
    // Google also reports a misconfigured project (missing SHA-1 / Android OAuth client) as "cancelled"
    // right after an account is picked, so say so instead of failing silently.
    android.util.Log.w("PGCloud", "Google sign-in cancelled", e)
    "Sign-in was cancelled (${e.message ?: "no details"}). If you picked an account and still see this, Google " +
        "rejected the app: add the SHA-1 below to Firebase → Project settings → Android app, then update google-services.json.\n\n" +
        "SHA-1: C5:94:BB:82:A4:4A:76:99:4B:47:66:3C:F8:6E:0E:B6:90:8D:2F:70"
} catch (e: Exception) {
    android.util.Log.e("PGCloud", "Google sign-in failed", e)
    val why = e.message?.takeIf { it.isNotBlank() } ?: "no details"
    "${e.javaClass.simpleName}: $why"
}

@Composable
fun SignInErrorDialog(error: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Google sign-in didn't work") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                Text("Common causes: the app's SHA-1 isn't added in Firebase (Project settings → your Android app), Google isn't enabled under Authentication → Sign-in method, or there's no Google account on this phone.",
                    style = MaterialTheme.typography.bodySmall, color = Muted)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                cm.setPrimaryClip(android.content.ClipData.newPlainText("sign-in error", error)); ctx.toast("Copied")
            }) { Text("Copy error") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}

/** The demo always starts from its original sample data, whatever was changed last time. */
fun startDemo(session: Session, nav: Nav) {
    session.local.update { com.pgmanager.app.logic.Ops.demo(java.time.LocalDate.now()) }
    session.useLocal()
    nav.go(Screen.Welcome)
}

@Composable
fun HomeScreen() {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val session = LocalSession.current
    val scope = rememberCoroutineScope()
    var signedIn by remember { mutableStateOf(Cloud.user != null) }
    var busy by remember { mutableStateOf(false) }
    var signInError by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }   // null | "ask" | progress text
    var refresh by remember { mutableIntStateOf(0) }
    var mine by remember { mutableStateOf<List<Property>?>(null) }
    var stays by remember { mutableStateOf<List<Cloud.Link>>(emptyList()) }
    var refs by remember { mutableStateOf<List<Cloud.BookingRef>>(emptyList()) }
    val user = Cloud.user

    LaunchedEffect(signedIn, refresh) {
        val u = Cloud.user ?: return@LaunchedEffect
        try {
            mine = Cloud.myProperties(u.uid)
            stays = Cloud.myResidencies(Cloud.email)
            refs = Cloud.myBookingRefs(u.uid)
        } catch (e: Exception) {
            mine = mine ?: emptyList()
            ctx.toast("Couldn't load your PGs: ${e.message}")
        }
    }

    deleting?.let { state ->
        DeleteAccountDialog(
            busy = state != "ask", status = state, ownsPGs = mine.orEmpty().map { it.name },
            onDismiss = { if (state == "ask") deleting = null },
            onConfirm = {
                deleting = "Deleting…"
                scope.launch {
                    try {
                        session.useLocal()
                        Cloud.deleteAccount(ctx as Activity) { deleting = it }
                        mine = null; stays = emptyList(); refs = emptyList(); signedIn = false
                        ctx.toast("Your account and data have been deleted")
                    } catch (e: Exception) {
                        ctx.toast("Couldn't finish deleting: ${e.message}. Try again.")
                    }
                    deleting = null
                }
            },
        )
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().background(Brand).statusBarsPadding().padding(horizontal = 24.dp, vertical = 28.dp)) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Apartment, null, tint = Color(0xFFF3EFE4), modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    if (user != null) IconButton(onClick = { scope.launch { Cloud.signOut(ctx as Activity); mine = null; signedIn = false } }) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, "Sign out", tint = Color.White)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(if (user != null) "Hi, ${user.displayName?.split(" ")?.firstOrNull() ?: "there"}" else "RentNest", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(
                    if (user != null) user.email ?: "" else "Find a room, or run your PG — rent, residents and complaints in one place.",
                    color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        Column(Modifier.padding(20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (user == null) {
                PrimaryButton(if (busy) "Signing in…" else "Continue with Google", {
                    if (busy) return@PrimaryButton
                    busy = true
                    scope.launch {
                        val err = googleSignIn(ctx as Activity)
                        if (err == null) signedIn = true else if (err.isNotEmpty()) signInError = err
                        busy = false
                    }
                })
                Text("Owners, residents and people booking a room all sign in with Google.", style = MaterialTheme.typography.bodySmall, color = Muted)
                Spacer(Modifier.height(4.dp))
                HomeCard(Icons.Outlined.Search, "Browse rooms", "See PGs with free beds — no sign-in needed", Info, InfoSoft) { nav.go(Screen.Marketplace) }
                HomeCard(Icons.Outlined.Storefront, "Try the demo", "A sample PG on this phone, offline", AmberInk, AmberSoft) { startDemo(session, nav) }
                signInError?.let { SignInErrorDialog(it) { signInError = null } }
            } else if (mine == null) {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                if (stays.isNotEmpty()) {
                    SectionTitle("Where you stay")
                    stays.forEach { l ->
                        HomeCard(Icons.Outlined.Home, l.propertyName, "Room ${l.room} · pay rent, complaints, your ledger", Brand, BrandSoft) {
                            session.use(CloudStore(Scope.ResidentOf(l.pid, Cloud.email)))
                            nav.go(Screen.ResidentApp(l.rid))
                        }
                    }
                }
                if (mine!!.isNotEmpty()) {
                    SectionTitle("Your PGs")
                    mine!!.forEach { p ->
                        HomeCard(Icons.Outlined.Storefront, p.name, listOf(p.city, "${p.freeBeds} beds free").filter { it.isNotBlank() }.joinToString(" · "), Brand, BrandSoft) {
                            session.use(CloudStore(Scope.Owner(p.id)))
                            nav.go(Screen.Owner)
                        }
                    }
                }
                if (refs.isNotEmpty()) {
                    SectionTitle("Your booking requests")
                    refs.forEach { b ->
                        HomeCard(Icons.Outlined.EventAvailable, b.propertyName, "Room ${b.room} · tap to see the status", Info, InfoSoft) {
                            session.use(CloudStore(Scope.Seeker(b.pid, user.uid)))
                            nav.go(Screen.MyBookings)
                        }
                    }
                }
                SectionTitle("More")
                HomeCard(Icons.Outlined.Search, "Find a room", "Browse PGs and hostels with free beds", Info, InfoSoft) { nav.go(Screen.Marketplace) }
                HomeCard(Icons.Outlined.Add, if (mine!!.isEmpty()) "List your PG" else "Add another PG", "Manage admissions, rent and rooms", AmberInk, AmberSoft) { nav.go(Screen.CloudSetup) }
                HomeCard(Icons.Outlined.Storefront, "Try the demo", "A sample PG on this phone, offline", AmberInk, AmberSoft) { startDemo(session, nav) }
                Row {
                    TextButton(onClick = { refresh++ }) { Text("Refresh") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { deleting = "ask" }) { Text("Delete my account", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable
private fun DeleteAccountDialog(busy: Boolean, status: String, ownsPGs: List<String>, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete your account?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (busy) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("  $status", style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    Text("This permanently deletes your RentNest account, your booking requests and your sign-in.", style = MaterialTheme.typography.bodyMedium)
                    if (ownsPGs.isNotEmpty()) Text(
                        "It also deletes ${ownsPGs.joinToString()} and everything in it — rooms, residents, payments, complaints, documents and photos. Residents will lose access.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
                    )
                    Text("If you stayed at a PG, its owner keeps their own record of your stay and payments.", style = MaterialTheme.typography.bodySmall, color = Muted)
                    Input(typed, { typed = it }, "Type DELETE to confirm")
                }
            }
        },
        confirmButton = {
            if (!busy) TextButton(onClick = onConfirm, enabled = typed.trim().equals("DELETE", true)) { Text("Delete forever", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { if (!busy) TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun HomeCard(icon: ImageVector, title: String, text: String, tint: Color, bg: Color, onClick: () -> Unit) {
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

@Composable
fun MarketplaceScreen() {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val session = LocalSession.current
    var all by remember { mutableStateOf<List<Property>?>(null) }
    var q by remember { mutableStateOf("") }
    var onlyFree by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        all = try { Cloud.marketplace() } catch (e: Exception) { ctx.toast("Couldn't load PGs: ${e.message}"); emptyList() }
    }
    val list = (all ?: emptyList())
        .filter { !onlyFree || it.freeBeds > 0 }
        .filter { q.isBlank() || listOf(it.name, it.city, it.address).any { f -> f.contains(q.trim(), true) } }
        .sortedWith(compareByDescending<Property> { it.freeBeds > 0 }.thenBy { it.minRent })
    AppScaffold("Find a room", "PGs and hostels", onBack = { nav.back() }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Input(q, { q = it }, "Search by area, city or name")
                Spacer(Modifier.height(8.dp))
                com.pgmanager.app.ui.components.Choice(listOf("Beds available", "All PGs"), if (onlyFree) "Beds available" else "All PGs", { onlyFree = it == "Beds available" })
            }
            if (all == null) item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (list.isEmpty()) item { EmptyState("No PGs found", "Try another area, or show all PGs.", Icons.Outlined.Bed) }
            items(list, key = { it.id }) { p ->
                Panel(onClick = {
                    session.use(CloudStore(Scope.Seeker(p.id, Cloud.user?.uid)))
                    nav.go(Screen.Vacancies)
                }) {
                    com.pgmanager.app.ui.components.CoverPhoto(
                        p.photos, Modifier.fillMaxWidth().height(160.dp).padding(bottom = 14.dp).clip(RoundedCornerShape(16.dp)),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Outlined.Apartment, Brand, BrandSoft, 48.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.LocationOn, null, tint = Muted, modifier = Modifier.size(14.dp))
                                Text(" " + listOf(p.address, p.city).filter { it.isNotBlank() }.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 1)
                            }
                        }
                    }
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (p.freeBeds > 0) Pill("${p.freeBeds} bed${if (p.freeBeds > 1) "s" else ""} free", Good, GoodSoft) else Pill("Full right now", Muted, Track)
                        Spacer(Modifier.weight(1f))
                        if (p.minRent > 0) Text("from ${Fmt.money(p.minRent)}/month", style = MaterialTheme.typography.titleSmall, color = Brand)
                    }
                }
            }
        }
    }
}

@Composable
fun CloudSetupScreen() {
    val ctx = LocalContext.current
    val nav = LocalNav.current
    val session = LocalSession.current
    val scope = rememberCoroutineScope()
    val user = Cloud.user
    var busy by remember { mutableStateOf(false) }
    AppScaffold("List your PG", "You can change all of this later", onBack = { nav.back() }) { pad ->
        Box(Modifier.padding(pad)) {
            if (user == null) EmptyState("Sign in first", "Go back and continue with Google.")
            else PropertyForm(Property(), if (busy) "Saving…" else "Create my PG", cloud = true) { p ->
                if (busy) return@PropertyForm
                busy = true
                scope.launch {
                    try {
                        val id = Cloud.newPropertyId()
                        Cloud.createProperty(p.copy(id = id, ownerUid = user.uid, ownerEmail = Cloud.email, photos = emptyList()))
                        val st = CloudStore(Scope.Owner(id))
                        session.use(st)
                        nav.home(); nav.go(Screen.Owner)
                        // Photos go through the store so they're uploaded to Storage.
                        if (p.photos.isNotEmpty()) {
                            st.ready.first { it }
                            st.update { d -> d.copy(property = d.property?.copy(photos = p.photos)) }
                        }
                    } catch (e: Exception) {
                        ctx.toast("Couldn't create: ${e.message}")
                    }
                    busy = false
                }
            }
        }
    }
}
