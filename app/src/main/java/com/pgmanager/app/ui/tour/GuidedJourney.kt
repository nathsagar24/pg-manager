package com.pgmanager.app.ui.tour

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.composed
import androidx.compose.runtime.getValue
import androidx.compose.foundation.border
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pgmanager.app.data.AppData
import com.pgmanager.app.data.BookingStatus
import com.pgmanager.app.data.EntryKind
import com.pgmanager.app.data.GrievanceStatus
import com.pgmanager.app.data.PayStatus
import com.pgmanager.app.data.ResidentStatus
import com.pgmanager.app.ui.Screen
import com.pgmanager.app.ui.theme.AmberInk
import com.pgmanager.app.ui.theme.AmberSoft
import com.pgmanager.app.ui.theme.Brand
import com.pgmanager.app.ui.theme.BrandSoft
import com.pgmanager.app.ui.theme.Info
import com.pgmanager.app.ui.theme.InfoSoft
import com.pgmanager.app.ui.theme.Muted

const val ARJUN = "Arjun Nath"
const val ARJUN_PHONE = "9876577777"
const val ARJUN_EMAIL = "arjun.nath.demo@gmail.com"
const val ARJUN_COMPLAINT = "Wi-Fi not working in room 102"

fun AppData.arjun() = residents.lastOrNull { it.phone == ARJUN_PHONE }
fun AppData.arjunBooking() = bookings.firstOrNull { it.phone == ARJUN_PHONE }

/** Switching phones: open the app as that person, the way they'd land after signing in. */
private fun openAs(c: TourCtx, screen: Screen) {
    c.nav.home()
    if (c.nav.start != Screen.Welcome) c.nav.go(Screen.Welcome)
    c.nav.go(screen)
}
private fun asOwner(c: TourCtx) = openAs(c, Screen.Owner)
private fun asArjun(c: TourCtx) = c.data.arjun()?.let { openAs(c, Screen.ResidentApp(it.id)) } ?: Unit
private fun asSeeker(c: TourCtx) = openAs(c, Screen.Vacancies)

object GuidedJourney {
    val steps: List<TourStep> = listOf(
        TourStep(Who.NARRATOR, "Meet Arjun",
            "Arjun is moving to Guwahati for his MBA and needs a PG. Follow his journey, from finding a room to checking out. " +
                "Tap the highlighted button at each step; details fill in by themselves.",
            actionLabel = "Open Arjun's phone", action = ::asSeeker,
            done = { c, _ -> c.nav.current is Screen.Vacancies }),
        TourStep(Who.ARJUN, "Arjun looks for a room",
            "Without even signing in, he sees PGs with free beds: rent, deposit and amenities. Room 102 looks right.",
            target = "room:102", done = { c, _ -> c.nav.current is Screen.RoomDetail }),
        TourStep(Who.ARJUN, "Checks the details",
            "Photos, rent, deposit, house rules. He decides to book.",
            target = "book", done = { c, _ -> c.nav.current is Screen.BookRoom }),
        TourStep(Who.ARJUN, "Sends a booking request",
            "His details are filled in. In the real app he signs in with Google here. He sends the request to the owner.",
            target = "sendbooking", fill = "booking", done = { c, _ -> c.data.arjunBooking() != null }),
        TourStep(Who.ARJUN, "Request sent",
            "Arjun can track it here. The owner sees it straight away on their dashboard.",
            actionLabel = "Switch to the owner's phone", action = ::asOwner,
            done = { c, _ -> c.nav.current is Screen.Owner }),
        TourStep(Who.OWNER, "The owner's dashboard",
            "Everything that needs attention is in one list: payments to confirm, complaints, people leaving and the new booking request.",
            target = "attn:bookings", done = { c, _ -> c.nav.current is Screen.Bookings }),
        TourStep(Who.OWNER, "Approve Arjun",
            "Approving reserves the bed, so it's no longer shown as free. In the real app, WhatsApp also opens to tell Arjun.",
            target = "approve:$ARJUN", done = { c, _ -> c.data.arjunBooking()?.status == BookingStatus.APPROVED }),
        TourStep(Who.OWNER, "Arjun arrives on move-in day",
            "Open the approved requests to start his admission.",
            target = "chip:Approved", done = { _, t -> t.at == "bookings:Approved" }),
        TourStep(Who.OWNER, "Start the admission",
            "Everything Arjun entered while booking is carried over.",
            target = "startadm:$ARJUN", done = { c, _ -> c.nav.current is Screen.Admission }),
        TourStep(Who.OWNER, "Admission 1/5: personal details",
            "Guardian, address and contact details. Normally typed in or read from his ID; filled in for the demo. His Gmail lets him sign in as a resident.",
            target = "next", fill = "adm-personal", done = { _, t -> t.at == "adm:1" }),
        TourStep(Who.OWNER, "Admission 2/5: occupation & ID",
            "College, ID proof number and an emergency contact.",
            target = "next", done = { _, t -> t.at == "adm:2" }),
        TourStep(Who.OWNER, "Admission 3/5: documents",
            "The owner photographs Arjun and both sides of his ID card. Sample images are used for the demo.",
            target = "next", fill = "adm-docs", done = { _, t -> t.at == "adm:3" }),
        TourStep(Who.OWNER, "Admission 4/5: room & rent",
            "Room 102 from his booking, rent, deposit, and whether the deposit was paid now.",
            target = "next", done = { _, t -> t.at == "adm:4" }),
        TourStep(Who.OWNER, "Admission 5/5: rules & signatures",
            "Arjun reads the house rules and the rent terms, then both sign on the phone (signed for the demo). A signed admission form PDF is created.",
            target = "next", fill = "adm-sign", done = { c, _ -> c.data.arjun() != null }),
        TourStep(Who.OWNER, "Arjun is admitted",
            "Registration number, bed and dues are set up, and the signed form can be shared on WhatsApp. Arjun now signs in on his own phone.",
            actionLabel = "Switch to Arjun's phone", action = ::asArjun,
            done = { c, _ -> c.nav.current is Screen.ResidentApp }),
        TourStep(Who.ARJUN, "Arjun's home screen",
            "He sees exactly what he owes. This month's rent is charged only for the days he stays. Time to pay.",
            target = "payrent", done = { _, t -> t.at.startsWith("pay:") }),
        TourStep(Who.ARJUN, "Pay by UPI",
            "He scans the QR from any UPI app; the money goes straight to the owner's UPI ID. Then he enters the payment reference.",
            target = "paid", done = { _, t -> t.at == "pay:utr" }),
        TourStep(Who.ARJUN, "Report the payment",
            "The UPI reference (UTR) is filled in. The owner will confirm it.",
            target = "utrsubmit", fill = "utr",
            done = { c, _ -> c.data.arjun()?.let { r -> c.data.ledger.any { it.residentId == r.id && it.kind == EntryKind.PAYMENT } } == true }),
        TourStep(Who.ARJUN, "A few days later…",
            "The Wi-Fi stops working. Arjun raises a complaint from the app.",
            target = "tab:Complaints", done = { _, t -> t.at == "res:tab:2" }),
        TourStep(Who.ARJUN, "Raise a complaint",
            "Complaints go straight to the owner, with a photo if needed.",
            target = "raise", done = { c, _ -> c.nav.current is Screen.NewGrievance }),
        TourStep(Who.ARJUN, "Describe the problem",
            "Category, title and details are filled in.",
            target = "submitcomplaint", fill = "complaint",
            done = { c, _ -> c.data.grievances.any { it.title == ARJUN_COMPLAINT } }),
        TourStep(Who.ARJUN, "Done on Arjun's side",
            "Now the owner sees both the payment and the complaint.",
            actionLabel = "Switch to the owner's phone", action = ::asOwner,
            done = { c, _ -> c.nav.current is Screen.Owner }),
        TourStep(Who.OWNER, "Confirm the rent",
            "The money is in the owner's UPI, so one tap confirms it in Arjun's ledger.",
            target = "confirm:$ARJUN",
            done = { c, _ -> c.data.arjun()?.let { r -> c.data.ledger.none { it.residentId == r.id && it.status == PayStatus.PENDING } } == true }),
        TourStep(Who.OWNER, "Open Arjun's complaint",
            "Complaints are listed with priority and status.",
            target = "issue:$ARJUN_COMPLAINT", done = { c, _ -> c.nav.current is Screen.GrievanceDetail }),
        TourStep(Who.OWNER, "Reply and resolve",
            "The reply and the Resolved status are filled in. Send it, and Arjun sees it on his phone.",
            target = "send", fill = "reply",
            done = { c, _ -> c.data.grievances.firstOrNull { it.title == ARJUN_COMPLAINT }?.status == GrievanceStatus.RESOLVED }),
        TourStep(Who.OWNER, "Months later…",
            "Arjun finishes his course and decides to move out.",
            actionLabel = "Switch to Arjun's phone", action = ::asArjun,
            done = { c, _ -> c.nav.current is Screen.ResidentApp }),
        TourStep(Who.ARJUN, "Give notice",
            "Notice to vacate is given from his profile.",
            target = "tab:Profile", done = { _, t -> t.at == "res:tab:3" }),
        TourStep(Who.ARJUN, "Notice to vacate",
            "The PG needs 30 days' notice for a full deposit refund; the app shows the rule.",
            target = "givenotice", done = { _, t -> t.at == "notice:open" }),
        TourStep(Who.ARJUN, "Choose the dates",
            "He picks the leaving date and saves.",
            target = "noticesave", done = { c, _ -> c.data.arjun()?.status == ResidentStatus.NOTICE }),
        TourStep(Who.ARJUN, "Notice given",
            "The owner sees “Arjun leaves on…” on their dashboard.",
            actionLabel = "Switch to the owner's phone", action = ::asOwner,
            done = { c, _ -> c.nav.current is Screen.Owner }),
        TourStep(Who.OWNER, "Moving-out day",
            "Start Arjun's checkout from the dashboard.",
            target = "checkout:$ARJUN", done = { c, _ -> c.nav.current is Screen.Checkout }),
        TourStep(Who.OWNER, "Checkout checklist",
            "Room, keys and dues are all checked off (ticked for the demo). Because the notice period and lock-in weren't met, the deposit isn't refundable under the rules. The owner can waive that.",
            target = "waive", fill = "checkout", done = { _, t -> t.at == "checkout:waived" }),
        TourStep(Who.OWNER, "Settle and sign off",
            "The full deposit is refunded, both have signed, and a checkout record PDF is created.",
            target = "completecheckout",
            done = { c, _ -> c.data.arjun()?.status == ResidentStatus.CHECKED_OUT }),
        TourStep(Who.OWNER, "Arjun has checked out",
            "His bed is free again and listed for the next person. Arjun keeps his records.",
            actionLabel = "See Arjun's phone", action = ::asArjun,
            done = { c, _ -> c.nav.current is Screen.ResidentApp }),
        TourStep(Who.NARRATOR, "That's the whole journey",
            "Find a room → book → admission with documents and signatures → rent by UPI → complaints → notice → checkout and deposit refund. " +
                "In the real app each person uses their own phone, signed in with Google.",
            actionLabel = "Finish tour"),
    )
}

@Composable
fun TourBanner(tour: Tour, ctx: TourCtx, modifier: Modifier = Modifier) {
    val s = tour.step
    val (fg, bg, icon) = when (s.who) {
        Who.ARJUN -> Triple(Info, InfoSoft, Icons.Outlined.PhoneAndroid)
        Who.OWNER -> Triple(Brand, BrandSoft, Icons.Outlined.Storefront)
        Who.NARRATOR -> Triple(AmberInk, AmberSoft, Icons.Outlined.AutoStories)
    }
    Surface(color = bg, modifier = modifier.fillMaxWidth().testTag("tour:banner")) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(fg), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Text("  ${s.who.label}", style = MaterialTheme.typography.labelLarge, color = fg, fontWeight = FontWeight.Bold)
                Text("  ·  ${tour.index + 1} of ${tour.steps.size}", style = MaterialTheme.typography.labelMedium, color = Muted, modifier = Modifier.weight(1f))
                IconButton(onClick = { tour.exit() }, modifier = Modifier.size(32.dp).testTag("tour:exit")) {
                    Icon(Icons.Outlined.Close, "Exit tour", tint = Muted, modifier = Modifier.size(18.dp))
                }
            }
            LinearProgressIndicator(
                progress = { (tour.index + 1f) / tour.steps.size },
                modifier = Modifier.fillMaxWidth().padding(end = 8.dp, top = 6.dp).height(3.dp).clip(RoundedCornerShape(2.dp)),
                color = fg, trackColor = Color.White.copy(alpha = 0.6f),
            )
            Spacer(Modifier.height(8.dp))
            Text(s.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("tour:title"))
            Text(s.text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp, end = 8.dp))
            if (s.target != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Icon(Icons.Outlined.TouchApp, null, tint = fg, modifier = Modifier.size(16.dp))
                Text(" Tap the highlighted button", style = MaterialTheme.typography.labelMedium, color = fg, fontWeight = FontWeight.SemiBold)
            }
            if (s.actionLabel != null) Row(Modifier.fillMaxWidth().padding(top = 8.dp, end = 8.dp), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = { if (s.action != null) s.action.invoke(ctx) else tour.exit() },
                    colors = ButtonDefaults.buttonColors(containerColor = fg),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.tourActionPulse().testTag("tour:action"),
                ) { Text(s.actionLabel) }
            }
        }
    }
}

/** The banner's own button pulses like a highlighted target. */
private fun Modifier.tourActionPulse(): Modifier = composed {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "p")
    val a by t.animateFloat(0.35f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(650), androidx.compose.animation.core.RepeatMode.Reverse), label = "a")
    this.border(androidx.compose.foundation.BorderStroke(3.dp, Color(0xFFE8A33D).copy(alpha = a)), RoundedCornerShape(14.dp))
}
