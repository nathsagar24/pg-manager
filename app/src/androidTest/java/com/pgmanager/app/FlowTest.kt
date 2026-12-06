package com.pgmanager.app

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToLog
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.core.content.FileProvider
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.isInternal
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pgmanager.app.data.EntryKind
import com.pgmanager.app.data.GrievanceStatus
import com.pgmanager.app.data.PayStatus
import com.pgmanager.app.data.Repo
import com.pgmanager.app.data.ResidentStatus
import com.pgmanager.app.logic.Billing
import com.pgmanager.app.util.Pdfs
import org.hamcrest.Description
import org.hamcrest.CoreMatchers.not
import org.hamcrest.TypeSafeMatcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class FlowTest {
    @get:Rule val rule = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>

    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val store get() = Repo.get(ctx)
    private val shots get() = File(ctx.getExternalFilesDir(null), "shots").apply { mkdirs() }

    @Before fun setUp() {
        com.pgmanager.app.cloud.Cloud.forceLocal = true   // these flows run on the on-device store
        store.reset()
        ctx.getSharedPreferences("session", 0).edit().clear().commit()
        Intents.init()
        // Nothing leaves the app during tests: share sheets, WhatsApp, dialer are answered with OK.
        intending(not(isInternal())).respondWith(ActivityResult(Activity.RESULT_OK, null))
        // "Choose from gallery" returns a generated photo.
        intending(hasAction(Intent.ACTION_GET_CONTENT)).respondWith(ActivityResult(Activity.RESULT_OK, Intent().setData(sampleImage())))
        // The UPI app reports a successful payment.
        intending(upiIntent).respondWith(
            ActivityResult(Activity.RESULT_OK, Intent().putExtra("response", "txnId=AXI0098&responseCode=00&Status=SUCCESS&txnRef=PG1&ApprovalRefNo=633412345678"))
        )
        scenario = ActivityScenario.launch(MainActivity::class.java)
        rule.waitForIdle()
    }

    @After fun tearDown() {
        scenario.close()
        Intents.release()
    }

    // ---------- helpers ----------
    private val upiIntent = object : TypeSafeMatcher<Intent>() {
        override fun describeTo(description: Description) { description.appendText("UPI payment intent") }
        override fun matchesSafely(item: Intent) = item.action == Intent.ACTION_VIEW && item.data?.scheme == "upi"
    }

    private fun sampleImage(): Uri {
        val f = File(ctx.cacheDir, "sample-photo.jpg")
        val bmp = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(221, 239, 234))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 94, 86); textSize = 56f }
        c.drawCircle(300f, 150f, 80f, p)
        c.drawText("SAMPLE ID", 150f, 320f, p)
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(400)
        val bmp = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(shots, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun SemanticsNodeInteraction.tryScroll() = apply { try { performScrollTo() } catch (e: Throwable) { } }

    private fun waitText(text: String, timeout: Long = 8000) {
        rule.waitUntil(timeout) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun click(text: String) {
        try { rule.waitUntil(8000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() } }
        catch (e: Throwable) { shot("FAIL-" + text.filter { it.isLetterOrDigit() }); rule.onRoot().printToLog("FAILTREE"); throw e }
        rule.onAllNodesWithText(text).onFirst().tryScroll().performClick()
        rule.waitForIdle()
    }

    private fun clickTag(tag: String) {
        rule.waitUntil(8000) { rule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag(tag).tryScroll().performClick()
        rule.waitForIdle()
    }

    private fun type(label: String, text: String) {
        // The screen can redraw as the keyboard opens; if the field was replaced mid-typing, find it again.
        repeat(3) { attempt ->
            try {
                rule.waitForIdle()
                val n = rule.onNodeWithTag("field:$label").tryScroll()
                n.performTextClearance()
                n.performTextInput(text)
                return
            } catch (e: AssertionError) {
                if (attempt == 2) throw e
                Thread.sleep(500)
            }
        }
    }

    /** Scrolls a lazy list until an item with [text] is composed. */
    private fun lazyTo(text: String) {
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text, substring = true))
        rule.waitForIdle()
    }

    private fun sign(label: String) {
        rule.onNodeWithTag("sign:$label").tryScroll().performTouchInput {
            swipe(centerLeft.copy(x = centerLeft.x + 40f), center.copy(y = center.y - 30f), 150)
            swipe(center.copy(y = center.y - 30f), centerRight.copy(x = centerRight.x - 40f, y = centerRight.y + 20f), 150)
        }
        clickTag("signsave:$label")
        rule.waitUntil(5000) { rule.onAllNodesWithText("Signed", substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun pickPhoto(slot: String) {
        val before = rule.onAllNodesWithContentDescription("Added").fetchSemanticsNodes().size
        clickTag("doc:$slot")
        click("Choose from gallery")
        rule.waitUntil(8000) { rule.onAllNodesWithContentDescription("Added").fetchSemanticsNodes().size > before }
    }

    private fun ownerSignIn(pin: String) {
        click("Owner / Manager")
        type("PIN", pin)
        click("Continue")
        waitText("Owner dashboard")
    }

    // ---------- tests ----------

    /** Fresh install → setup → room → full admission → resident pays by UPI → complaint → notice → checkout. */
    @Test fun fullLifecycle() {
        waitText("Set up my PG / hostel")
        shot("01-welcome-new")
        click("Set up my PG / hostel")
        type("PG / Hostel name", "Sunrise Hostel")
        type("Address", "12 MG Road, Ulubari")
        type("City, State", "Guwahati, Assam")
        type("Contact phone", "9181022331")
        type("UPI ID for rent", "sunrise@okaxis")
        type("Owner PIN", "4321")
        clickTag("addphotos")
        rule.waitUntil(8000) { rule.onAllNodesWithContentDescription("Remove photo").fetchSemanticsNodes().isNotEmpty() }
        shot("02-setup")
        click("Save and continue")
        waitText("Owner dashboard")
        assertEquals(1, store.data.value.property!!.photos.size)
        shot("03-owner-empty")

        // Add a room
        clickTag("tab:Rooms")
        clickTag("fab")
        type("Room number", "G1")
        type("Floor", "Ground")
        type("Rent per bed / month", "6500")
        type("Deposit", "6500")
        click("Wi-Fi"); click("Meals")
        shot("04-add-room")
        click("Save room")
        waitText("0 of 2 occupied")

        // Admission, step by step
        clickTag("tab:Home")
        clickTag("fab")
        type("Full name", "Rahul Verma")
        type("Phone no", "9876512345")
        type("Father / Guardian name", "Suresh Verma")
        type("Permanent address", "45 Park Street")
        type("City", "Shillong")
        type("State", "Meghalaya")
        type("PIN code", "793001")
        shot("05-admission-personal")
        clickTag("next")
        type("College / Institute name", "IIT Guwahati")
        type("Course", "M.Tech")
        type("ID number", "234567890123")
        type("Emergency contact name", "Suresh Verma")
        click("Father")
        type("Emergency phone", "9876500999")
        shot("06-admission-occupation")
        clickTag("next")
        pickPhoto("Resident photo")
        pickPhoto("Aadhaar — front")
        shot("07-admission-documents")
        clickTag("next")
        clickTag("room:G1")
        shot("08-admission-room")
        clickTag("next")
        shot("09-admission-agreement")
        rule.onNode(isToggleable() and hasAnyAncestor(hasTestTag("agree"))).tryScroll().performClick()
        sign("Resident signature")
        sign("Owner / Manager signature")
        shot("10-admission-signed")
        clickTag("next")
        waitText("Rahul Verma is admitted")
        shot("11-admission-done")

        val admitted = store.data.value.residents.single()
        assertEquals("PG-", admitted.regNo.take(3))
        assertNotNull(admitted.photo); assertNotNull(admitted.idFront); assertNotNull(admitted.residentSignature)
        val pdf = Pdfs.admission(ctx, store.data.value, admitted)
        pdf.copyTo(File(shots, "admission-form.pdf"), overwrite = true)

        click("View resident")
        waitText("Amount due")
        shot("12-owner-resident-detail")
        click("Documents")
        shot("13-owner-resident-documents")
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitForIdle()

        // Resident signs in and pays rent by UPI
        rule.onNodeWithContentDescription("Sign out").performClick()
        waitText("Continue as")
        shot("14-welcome-roles")
        click("Resident")
        type("Mobile number", "9876512345")
        click("Continue")
        waitText("Hi, Rahul")
        shot("15-resident-home")
        clickTag("payrent")
        clickTag("payqr")   // personal UPI ID → scan & pay is offered first
        shot("16-resident-pay")
        click("Try one-tap payment (your bank may block it)")
        clickTag("upipay")
        waitText("You're all paid up")
        shot("17-resident-paid")
        val paid = store.data.value.ledger.filter { it.kind == EntryKind.PAYMENT }
        assertEquals(1, paid.size)
        assertEquals(PayStatus.CONFIRMED, paid[0].status)
        assertEquals("633412345678", paid[0].reference)
        clickTag("tab:Payments")
        shot("18-resident-ledger")

        // Complaint
        clickTag("tab:Complaints")
        clickTag("fab")
        click("Electricity / Water")
        type("Short title", "Geyser not working")
        type("Describe the problem", "No hot water in the bathroom since this morning.")
        click("High")
        shot("19-resident-new-complaint")
        click("Submit complaint")
        waitText("Geyser not working")
        shot("20-resident-complaints")

        // Notice to vacate
        clickTag("tab:Profile")
        lazyTo("Give notice to vacate")
        click("Give notice to vacate")
        shot("21-resident-notice-dialog")
        click("Save")
        lazyTo("Notice given on")
        shot("22-resident-on-notice")
        assertEquals(ResidentStatus.NOTICE, store.data.value.residents.single().status)

        // Owner resolves the complaint
        rule.onNodeWithContentDescription("Sign out").performClick()
        ownerSignIn("4321")
        shot("23-owner-dashboard")
        clickTag("tab:Issues")
        click("Geyser not working")
        click("Resolved")
        type("Reply to resident", "Fixed the geyser — the heating element was replaced.")
        rule.onNodeWithContentDescription("Send").performClick()
        waitText("heating element was replaced")
        shot("24-owner-complaint-resolved")
        assertEquals(GrievanceStatus.RESOLVED, store.data.value.grievances.single().status)
        rule.onNodeWithContentDescription("Back").performClick()

        clickTag("tab:Money")
        shot("25-owner-money")

        // Checkout
        clickTag("tab:Residents")
        click("Rahul Verma")
        click("Start checkout")
        waitText("Final settlement", 8000)
        shot("26-checkout-top")
        clickTag("checkall")
        type("Deduction", "Room deep cleaning")
        type("Amount", "500")
        click("Add")
        rule.onNodeWithTag("refund").tryScroll()
        shot("27-checkout-forfeit")
        // Notice was given today and lock-in isn't over, so the rules forfeit the deposit; the owner waives it.
        clickTag("waive")
        rule.waitUntil(5000) { rule.onAllNodes(hasTestTag("refund") and hasText("₹6,000")).fetchSemanticsNodes().isNotEmpty() }
        shot("28-checkout-waived")
        sign("Resident signature")
        sign("Owner / Representative signature")
        shot("29-checkout-signed")
        click("Complete checkout")
        waitText("Checked out")
        shot("30-owner-checked-out")

        val d = store.data.value
        val r = d.residents.single()
        assertEquals(ResidentStatus.CHECKED_OUT, r.status)
        val bal = Billing.balance(d.ledgerOf(r.id))
        assertEquals(0, bal.depositHeld)
        assertEquals(0, bal.dues)
        assertEquals(6000, d.ledger.single { it.kind == EntryKind.DEPOSIT_REFUND }.amount)
        assertEquals(2, d.freeBeds(d.rooms.single()))
        Pdfs.checkout(ctx, d, r, d.checkouts.single()).copyTo(File(shots, "checkout-record.pdf"), overwrite = true)
    }

    /** Demo property: owner screens, booking approval, payment confirmation, room seeker flow. */
    @Test fun demoTour() {
        click("Explore with demo data")
        waitText("Continue as")
        shot("40-demo-welcome")
        ownerSignIn("1234")
        shot("41-demo-dashboard")
        clickTag("tab:Residents")
        shot("42-demo-residents")
        click("Karan Mehta")
        waitText("Amount due")
        shot("43-demo-resident-dues")
        rule.onNodeWithContentDescription("Back").performClick()
        // Add a PG photo in Settings and a photo to room 102, so room seekers see them.
        rule.onNodeWithContentDescription("Settings").performClick()
        clickTag("addphotos")
        rule.waitUntil(8000) { rule.onAllNodesWithContentDescription("Remove photo").fetchSemanticsNodes().isNotEmpty() }
        shot("43b-demo-settings-photos")
        click("Save changes")
        clickTag("tab:Rooms")
        click("102")
        waitText("Room photos")
        rule.onAllNodesWithText("Save room").onFirst().performScrollTo()   // brings the photo row fully on screen
        clickTag("addphotos")
        rule.waitUntil(8000) { rule.onAllNodesWithContentDescription("Remove photo").fetchSemanticsNodes().isNotEmpty() }
        shot("43c-room-photo-added")
        click("Save room")
        waitText("Beds free")
        assertEquals(1, store.data.value.property!!.photos.size)
        assertEquals(1, store.data.value.rooms.first { it.number == "102" }.photos.size)
        shot("44-demo-rooms")
        clickTag("tab:Money")
        shot("45-demo-money")
        click("Confirm received")
        rule.waitUntil(5000) { store.data.value.ledger.none { it.status == PayStatus.PENDING } }
        clickTag("tab:Issues")
        shot("46-demo-issues")
        click("AC not cooling")
        shot("47-demo-issue-detail")
        rule.onNodeWithContentDescription("Back").performClick()

        // Booking request → approve → start admission
        clickTag("tab:Home")
        click("1 new booking request")
        shot("48-demo-booking-request")
        click("Approve")
        click("Approved")
        waitText("Start admission")
        shot("49-demo-booking-approved")
        click("Start admission")
        waitText("Admission for Neha Gupta")
        clickTag("autofill")
        shot("50-demo-admission-prefilled")
        clickTag("next")
        clickTag("next")
        waitText("Step 3 of 5")   // sample details passed validation for steps 1 and 2
        rule.onNodeWithContentDescription("Back").performClick()   // step 3 → 2
        rule.onNodeWithContentDescription("Back").performClick()   // step 2 → 1
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNodeWithContentDescription("Sign out").performClick()

        // Someone looking for a room
        click("Looking for a room")
        waitText("Rooms available")
        rule.waitUntil(5000) { rule.onAllNodes(hasTestTag("gallery")).fetchSemanticsNodes().isNotEmpty() }
        shot("51-seeker-vacancies")
        click("Triple")
        click("Double")
        waitText("Double • 2 beds")
        rule.onAllNodesWithText("Double • 2 beds", substring = true).onFirst().performClick()
        waitText("Request to book")
        shot("52-seeker-room-detail")
        click("Request to book")
        type("Your full name", "Arjun Nath")
        type("Mobile number", "9876577777")
        type("Message to the owner (optional)", "Can I visit on Saturday?")
        shot("53-seeker-book-form")
        click("Send booking request")
        waitText("Waiting for the owner")
        shot("54-seeker-my-bookings")
        assertTrue(store.data.value.bookings.any { it.name == "Arjun Nath" && it.phone == "9876577777" })
    }
}
