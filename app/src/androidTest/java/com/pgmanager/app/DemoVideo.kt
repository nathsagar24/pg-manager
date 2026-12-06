package com.pgmanager.app

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.isInternal
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pgmanager.app.data.Repo
import com.pgmanager.app.ui.tour.Who
import org.hamcrest.CoreMatchers.not
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Films the guided tour (Arjun's journey) at reading pace, one clip per "phone", into /sdcard/Download/rentnest-demo/.
 * scripts/e2e.sh pulls the clips and scripts/stitch.py captions and joins them into RentNest-demo.mp4.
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
        sh("rm -rf $dir"); sh("mkdir -p $dir")
        Intents.init()
        intending(not(isInternal())).respondWith(ActivityResult(Activity.RESULT_OK, null))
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

    private fun sh(cmd: String): String {
        val pfd = inst.uiAutomation.executeShellCommand(cmd)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes().toString(Charsets.UTF_8) }
    }

    private fun begin(title: String) {
        stop()
        sceneNo++
        val name = "%02d".format(sceneNo)
        scenes.append("$name|$title\n")
        rec = inst.uiAutomation.executeShellCommand("screenrecord --bit-rate 6000000 --time-limit 170 $dir/$name.mp4")
        Thread.sleep(1000)
    }

    private fun stop() {
        val r = rec ?: return
        Thread.sleep(1200)
        sh("pkill -INT screenrecord")
        Thread.sleep(2500)
        try { r.close() } catch (e: Exception) { }
        rec = null
    }

    @Test fun film() {
        val titles = listOf(
            "Meet Arjun",
            "Arjun finds a room and books it",
            "Owner approves and admits Arjun",
            "Arjun pays rent and reports an issue",
            "Owner confirms rent and fixes it",
            "Arjun gives notice",
            "Checkout and deposit refund",
            "The whole journey",
        )
        var run = 0
        var lastWho: Who? = null
        begin(titles[0])
        Thread.sleep(1500)
        try {
            val d = TourDriver(rule, readMs = 2300)
            d.start()
            d.run { i, s ->
                if (lastWho != null && s.who != lastWho) { run++; begin(titles.getOrElse(run) { s.title }) }
                lastWho = s.who
            }
            Thread.sleep(2000)
        } catch (e: Throwable) {
            val shot = inst.uiAutomation.takeScreenshot()
            File(ctx.getExternalFilesDir(null), "FAIL.png").outputStream().use { shot?.compress(Bitmap.CompressFormat.PNG, 100, it) }
            sh("cp ${ctx.getExternalFilesDir(null)}/FAIL.png $dir/FAIL.png")
            scenes.append("FAILED: ${e.message?.take(300)}\n")
            throw e
        }
    }
}
