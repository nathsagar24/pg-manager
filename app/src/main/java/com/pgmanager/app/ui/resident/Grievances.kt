package com.pgmanager.app.ui.resident

import com.pgmanager.app.ui.tour.ARJUN_COMPLAINT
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.Grievance
import com.pgmanager.app.data.GrievanceStatus
import com.pgmanager.app.logic.Ops
import com.pgmanager.app.ui.LocalNav
import com.pgmanager.app.ui.LocalStore
import com.pgmanager.app.ui.components.AppScaffold
import com.pgmanager.app.ui.components.Choice
import com.pgmanager.app.ui.components.DocSlot
import com.pgmanager.app.ui.components.Input
import com.pgmanager.app.ui.components.KeyValue
import com.pgmanager.app.ui.components.Panel
import com.pgmanager.app.ui.components.PathImage
import com.pgmanager.app.ui.components.Pill
import com.pgmanager.app.ui.components.PrimaryButton
import com.pgmanager.app.ui.components.SectionTitle
import com.pgmanager.app.ui.components.statusColors
import com.pgmanager.app.ui.theme.BrandSoft
import com.pgmanager.app.ui.theme.Muted
import com.pgmanager.app.util.Fmt
import com.pgmanager.app.util.dial
import com.pgmanager.app.util.toast

val grievanceCategories = listOf("Maintenance", "Cleanliness", "Food", "Electricity / Water", "Wi-Fi", "Security", "Roommate", "Other")

@Composable
fun NewGrievanceScreen(d: AppData, residentId: String) {
    val nav = LocalNav.current
    val store = LocalStore.current
    val ctx = LocalContext.current
    var category by remember { mutableStateOf("Maintenance") }
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("Normal") }
    var photo by remember { mutableStateOf<String?>(null) }
    var tried by remember { mutableStateOf(false) }
    TourFill("complaint") {
        category = "Wi-Fi"; title = ARJUN_COMPLAINT; priority = "Normal"
        desc = "No internet in room 102 since last night. The router light is red."
    }
    AppScaffold("Raise a complaint", d.property?.name, onBack = { nav.back() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("What is it about?", style = MaterialTheme.typography.labelLarge)
            Choice(grievanceCategories, category, { category = it })
            Input(title, { title = it.take(80) }, "Short title", placeholder = "e.g. Geyser not working", error = if (tried && title.isBlank()) "Required" else null)
            Input(desc, { desc = it }, "Describe the problem", singleLine = false, minLines = 4, error = if (tried && desc.isBlank()) "Required" else null)
            Text("How urgent?", style = MaterialTheme.typography.labelLarge)
            Choice(listOf("Normal", "High"), priority, { priority = it })
            DocSlot("Photo (optional)", photo, { photo = it }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            PrimaryButton("Submit complaint", modifier = Modifier.tourTarget("submitcomplaint"), onClick = {
                tried = true
                if (title.isBlank() || desc.isBlank()) return@PrimaryButton
                store.update {
                    Ops.raiseGrievance(it, Grievance(residentId = residentId, category = category, title = title.trim(), description = desc.trim(), priority = priority, photo = photo, createdAt = Ops.now()))
                }
                ctx.toast("Complaint sent to the owner")
                nav.back()
            })
        }
    }
}

@Composable
fun GrievanceDetailScreen(d: AppData, id: String, asOwner: Boolean) {
    val nav = LocalNav.current
    val store = LocalStore.current
    val ctx = LocalContext.current
    val g = d.grievances.firstOrNull { it.id == id } ?: return
    val r = d.resident(g.residentId)
    var comment by remember { mutableStateOf("") }
    var status by remember(g.status) { mutableStateOf(g.status) }
    val (fg, bg) = statusColors(g.status)
    TourFill("reply") { status = GrievanceStatus.RESOLVED; comment = "Router restarted and replaced the cable — should work now." }
    AppScaffold(g.title, g.category, onBack = { nav.back() }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill(g.status.label, fg, bg)
                    if (g.priority == "High") Text("  High priority", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.height(8.dp))
                Text(g.description, style = MaterialTheme.typography.bodyMedium)
                if (g.photo != null) PathImage(g.photo, Modifier.fillMaxWidth().height(200.dp).padding(top = 10.dp).clip(RoundedCornerShape(12.dp)), ContentScale.Crop)
                Spacer(Modifier.height(8.dp))
                KeyValue("Raised", Fmt.dateTime(g.createdAt))
                if (asOwner && r != null) {
                    KeyValue("By", "${r.fullName} • Room ${d.room(r.roomId)?.number}")
                    androidx.compose.material3.TextButton(onClick = { ctx.dial(r.phone) }) { Text("Call ${r.fullName.split(" ").first()}") }
                }
            }
            SectionTitle("Updates")
            if (g.updates.isEmpty()) Text("No updates yet.", color = Muted)
            g.updates.forEach { u ->
                val mine = (u.by == "Owner") == asOwner
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Panel(Modifier.fillMaxWidth(0.85f), color = if (mine) BrandSoft else MaterialTheme.colorScheme.surface, padding = 12.dp) {
                        Text(u.by, style = MaterialTheme.typography.labelMedium, color = Muted)
                        Text(u.text, style = MaterialTheme.typography.bodyMedium)
                        Text(Fmt.dateTime(u.at), style = MaterialTheme.typography.labelSmall, color = Muted)
                    }
                }
            }
            if (asOwner) {
                Text("Status", style = MaterialTheme.typography.labelLarge)
                Choice(GrievanceStatus.entries.map { it.label }, status.label, { l -> status = GrievanceStatus.entries.first { it.label == l } })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Input(comment, { comment = it }, if (asOwner) "Reply to resident" else "Add a comment", Modifier.weight(1f))
                Spacer(Modifier.width(6.dp))
                IconButton(modifier = Modifier.tourTarget("send"), onClick = {
                    if (comment.isBlank() && status == g.status) return@IconButton
                    store.update { Ops.updateGrievance(it, g.id, if (asOwner) status else null, comment, if (asOwner) "Owner" else (r?.fullName ?: "Resident")) }
                    comment = ""
                }) { Icon(Icons.AutoMirrored.Outlined.Send, "Send") }
            }
            if (!asOwner && g.status == GrievanceStatus.RESOLVED) androidx.compose.material3.TextButton(onClick = {
                store.update { Ops.updateGrievance(it, g.id, GrievanceStatus.OPEN, "Reopened: still not fixed", r?.fullName ?: "Resident") }
            }) { Text("Still not fixed? Reopen") }
            Spacer(Modifier.height(24.dp))
        }
    }
}
