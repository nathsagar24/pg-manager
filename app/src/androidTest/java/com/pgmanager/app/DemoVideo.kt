package com.pgmanager.app

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.swipeDown
import androidx.core.content.FileProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.isInternal
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pgmanager.app.data.Repo
import org.hamcrest.CoreMatchers.not
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Films a walkthrough of every flow on the demo PG, one clip per scene, into /sdcard/Download/rentnest-demo/.
 * scripts/e2e.sh pulls the clips; scripts/stitch.py captions and joins them into docs/RentNest-demo.mp4.
 * Not part of the pass/fail tests: it only runs when filming.
 */
@RunWith(AndroidJUnit4::class)
class DemoVideo {
    @get:Rule val rule = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val ctx get() = inst.targetContext
    private val dir = "/sdcard/Download/rentnest-demo"
    private var rec: ParcelFileDescriptor? = null
    private var sceneNo = 0
    private val scenes = StringBuilder()

    @Before fun setUp() {
        com.pgmanager.app.cloud.Cloud.forceLocal = true
        Repo.get(ctx).reset()
        ctx.getSharedPreferences("session", 0).edit().clear().commit()
        sh("rm -rf $dir"); sh("mkdir -p $dir")
        Intents.init()
        intending(not(isInternal())).respondWith(ActivityResult(Activity.RESULT_OK, null))
        intending(hasAction(Intent.ACTION_GET_CONTENT)).respondWith(ActivityResult(Activity.RESULT_OK, Intent().setData(photo())))
        scenario = ActivityScenario.launch(MainActivity::class.java)
        rule.waitForIdle()
    }

    @After fun tearDown() {
        stop()
        File(ctx.getExternalFilesDir(null), "scenes.txt").writeText(scenes.toString())
        sh("cp ${ctx.getExternalFilesDir(null)}/scenes.txt $dir/scenes.txt")
        scenario.close()
        Intents.release()
    }

    // ---------- recording ----------
    private fun sh(cmd: String): String {
        val pfd = inst.uiAutomation.executeShellCommand(cmd)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes().toString(Charsets.UTF_8) }
    }

    private fun scene(title: String, block: () -> Unit) {
        stop()
        sceneNo++
        val name = "%02d".format(sceneNo)
        scenes.append("$name|$title\n")
        rec = inst.uiAutomation.executeShellCommand("screenrecord --bit-rate 6000000 --time-limit 170 $dir/$name.mp4")
        pause(1200)
        try {
            block()
        } catch (e: Throwable) {
            // Keep what we have: note where it failed and what the screen looked like.
            val shot = inst.uiAutomation.takeScreenshot()
            File(ctx.getExternalFilesDir(null), "FAIL.png").outputStream().use { shot?.compress(Bitmap.CompressFormat.PNG, 100, it) }
            sh("cp ${ctx.getExternalFilesDir(null)}/FAIL.png $dir/FAIL.png")
            scenes.append("FAILED in scene $name ($title): ${e.javaClass.simpleName}: ${e.message?.take(300)}\n")
            throw e
        }
        pause(1500)
    }

    private fun stop() {
        val r = rec ?: return
        sh("pkill -INT screenrecord")
        pause(2500)
        try { r.close() } catch (e: Exception) { }
        rec = null
    }

    // ---------- driving the app at a watchable pace ----------
    private fun pause(ms: Long = 900) { rule.waitForIdle(); Thread.sleep(ms) }
    private fun SemanticsNodeInteraction.tryScroll() = apply { try { performScrollTo() } catch (e: Throwable) { } }
    private fun waitFor(text: String, timeout: Long = 10000) =
        rule.waitUntil(timeout) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    private fun tap(text: String, wait: Long = 1100) {
        rule.waitUntil(10000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText(text).onFirst().tryScroll().performClick(); pause(wait)
    }

    private fun tapTag(tag: String, wait: Long = 1100) {
        rule.waitUntil(10000) { rule.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag(tag).tryScroll().performClick(); pause(wait)
    }

    private fun tapDesc(desc: String, wait: Long = 1100) { rule.onNodeWithContentDescription(desc).performClick(); pause(wait) }

    private fun type(label: String, text: String) {
        repeat(3) { attempt ->
            try {
                rule.waitForIdle()
                val n = rule.onNodeWithTag("field:$label").tryScroll()
                n.performTextClearance(); n.performTextInput(text); pause(500)
                return
            } catch (e: AssertionError) {
                if (attempt == 2) throw e
                Thread.sleep(500)
            }
        }
    }

    private fun lazyTo(text: String) {
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text, substring = true)); pause(800)
    }

    /** Slowly scrolls the current screen down then back up, so viewers can read it. */
    private fun browse(times: Int = 2) {
        val list = rule.onAllNodes(hasScrollToNodeAction())
        if (list.fetchSemanticsNodes().isEmpty()) { pause(1500); return }
        repeat(times) { list.onFirst().performTouchInput { swipeUp(durationMillis = 900) }; pause(900) }
        repeat(times) { list.onFirst().performTouchInput { swipeDown(durationMillis = 700) }; pause(500) }
    }

    private fun sign(label: String) {
        rule.onNodeWithTag("sign:$label").tryScroll().performTouchInput {
            swipe(centerLeft.copy(x = centerLeft.x + 60f, y = centerLeft.y + 10f), center.copy(y = center.y - 25f), 350)
            swipe(center.copy(y = center.y - 25f), centerRight.copy(x = centerRight.x - 60f, y = centerRight.y + 15f), 350)
        }
        pause(500); tapTag("signsave:$label")
    }

    private fun addPhoto(tag: String = "addphotos") {
        val before = rule.onAllNodesWithContentDescription("Remove photo").fetchSemanticsNodes().size
        tapTag(tag)
        rule.waitUntil(8000) { rule.onAllNodesWithContentDescription("Remove photo").fetchSemanticsNodes().size > before }
        pause()
    }

    private fun pickDoc(slot: String) {
        val before = rule.onAllNodesWithContentDescription("Added").fetchSemanticsNodes().size
        tapTag("doc:$slot"); tap("Choose from gallery")
        rule.waitUntil(8000) { rule.onAllNodesWithContentDescription("Added").fetchSemanticsNodes().size > before }
        pause()
    }

    private fun photo(): Uri {
        val f = File(ctx.cacheDir, "demo-photo.jpg")
        val bmp = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(221, 232, 225))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(61, 107, 90); c.drawRect(380f, 200f, 820f, 660f, p)
        p.color = Color.rgb(243, 239, 228)
        for (r in 0 until 3) for (k in 0 until 3) c.drawRect(420f + k * 135, 240f + r * 120, 510f + k * 135, 320f + r * 120, p)
        p.color = Color.rgb(31, 42, 37); p.textSize = 64f; c.drawText("Sample photo", 400f, 760f, p)
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    }

    // ---------- the film ----------
    @Test fun film() {
        scene("Start the demo") {
            waitFor("Explore with demo data")
            pause(1500)
            tap("Explore with demo data", 1800)
        }
        scene("Owner dashboard") {
            tap("Owner / Manager"); type("PIN", "1234"); tap("Continue", 1800)
            browse(3)
        }
        scene("Residents and ledger") {
            tapTag("tab:Residents", 1500)
            tap("Karan Mehta", 1800)
            browse(1)
            tap("Details", 1200); browse(1)
            tap("Documents", 1200)
            tapDesc("Back")
        }
        scene("Confirm a payment") {
            tapTag("tab:Money", 1500)
            tap("Confirm received", 1500)
            browse(1)
        }
        scene("Rooms and photos") {
            tapTag("tab:Rooms", 1500)
            browse(1)
            tap("102", 1500)
            rule.onAllNodesWithText("Save room").onFirst().performScrollTo(); pause()
            addPhoto()
            tap("Save room", 1500)
        }
        scene("Booking → admission") {
            tapTag("tab:Home", 1200)
            tap("1 new booking request", 1500)
            tap("Approve", 1500)
            tap("Approved", 1200)
            tap("Start admission", 1800)
            type("Father / Guardian name", "Rakesh Gupta")
            type("Permanent address", "22 Lake Road")
            type("City", "Tezpur"); type("State", "Assam")
            tapTag("next", 1500)
            type("College / Institute name", "Gauhati University"); type("Course", "MBA")
            type("ID number", "345678901234")
            type("Emergency contact name", "Rakesh Gupta"); tap("Father", 600)
            type("Emergency phone", "9876511111")
            tapTag("next", 1500)
            pickDoc("Resident photo"); pickDoc("Aadhaar — front")
            tapTag("next", 1500)
            pause(1200)
            tapTag("next", 1500)
            browse(1)
            rule.onNode(isToggleable() and hasAnyAncestor(hasTestTag("agree"))).tryScroll().performClick(); pause()
            sign("Resident signature")
            sign("Owner / Manager signature")
            tapTag("next", 2200)
            waitFor("is admitted"); pause(1500)
            tap("View resident", 2000)
            tapDesc("Back")   // to booking requests
            tapDesc("Back")   // to the dashboard
        }
        scene("Complaints") {
            tapTag("tab:Issues", 1500)
            tap("AC not cooling", 1500)
            tap("In progress", 800)
            type("Reply to resident", "Technician is coming at 5 pm today.")
            tapDesc("Send", 1500)
            tapDesc("Back")
        }
        scene("Checkout and deposit") {
            tapTag("tab:Home", 1200)
            lazyTo("Priya")
            tap("Checkout", 1800)
            browse(1)
            tapTag("checkall", 1000)
            rule.onNodeWithTag("refund").tryScroll(); pause(1500)
            tapTag("waive", 1500)
            sign("Resident signature")
            sign("Owner / Representative signature")
            tap("Complete checkout", 2200)
            pause(1500)   // back on the dashboard
            tapDesc("Sign out")
        }
        scene("Resident pays by QR") {
            tap("Resident"); type("Mobile number", "9876500033"); tap("Continue", 1800)
            pause(1500)
            tapTag("payrent", 2500)
            tap("I've paid — enter UTR", 1200)
            type("UTR / reference number", "633412345678")
            tap("Submit", 2000)
            tapTag("tab:Payments", 1500); browse(1)
        }
        scene("Resident complaint") {
            tapTag("tab:Complaints", 1200)
            tapTag("fab", 1200)
            tap("Wi-Fi", 600)
            type("Short title", "Wi-Fi very slow")
            type("Describe the problem", "Speed drops below 1 Mbps every evening in room 201.")
            tap("Submit complaint", 1800)
            tapTag("tab:Profile", 1200)
            lazyTo("Give notice to vacate")
            pause(1200)
            tapDesc("Sign out")
        }
        scene("Find and book a room") {
            tap("Looking for a room", 1800)
            browse(1)
            tap("Double", 1200)
            waitFor("Double • 2 beds")
            rule.onAllNodesWithText("Double • 2 beds", substring = true).onFirst().performClick(); pause(1800)
            browse(1)
            tap("Request to book", 1500)
            type("Your full name", "Arjun Nath"); type("Mobile number", "9876577777")
            type("Message to the owner (optional)", "Can I visit on Saturday?")
            tap("Send booking request", 2200)
            pause(1500)
        }
    }
}
