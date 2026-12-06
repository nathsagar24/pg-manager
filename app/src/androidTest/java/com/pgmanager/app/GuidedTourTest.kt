package com.pgmanager.app

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.isInternal
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pgmanager.app.data.EntryKind
import com.pgmanager.app.data.GrievanceStatus
import com.pgmanager.app.data.PayStatus
import com.pgmanager.app.data.Repo
import com.pgmanager.app.data.ResidentStatus
import com.pgmanager.app.logic.Billing
import com.pgmanager.app.ui.tour.ARJUN_PHONE
import com.pgmanager.app.ui.tour.Tour
import org.hamcrest.CoreMatchers.not
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Plays the whole guided tour and checks the data it leaves behind. */
@RunWith(AndroidJUnit4::class)
class GuidedTourTest {
    @get:Rule val rule = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val shots get() = File(ctx.getExternalFilesDir(null), "shots").apply { mkdirs() }

    @Before fun setUp() {
        com.pgmanager.app.cloud.Cloud.forceLocal = true
        Repo.get(ctx).reset()
        Intents.init()
        intending(not(isInternal())).respondWith(ActivityResult(Activity.RESULT_OK, null))
        scenario = ActivityScenario.launch(MainActivity::class.java)
        rule.waitForIdle()
    }

    @After fun tearDown() { scenario.close(); Intents.release() }

    private fun shot(name: String) {
        rule.waitForIdle(); Thread.sleep(300)
        val bmp = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(shots, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun wholeJourney() {
        val d = TourDriver(rule)
        d.start()
        d.run { i, _ -> shot("tour-%02d".format(i + 1)) }
        assertFalse(Tour.current!!.active)

        val data = Repo.get(ctx).data.value
        val arjun = data.residents.single { it.phone == ARJUN_PHONE }
        assertEquals(ResidentStatus.CHECKED_OUT, arjun.status)
        assertNotNull(arjun.photo); assertNotNull(arjun.idFront); assertNotNull(arjun.residentSignature)
        val ledger = data.ledgerOf(arjun.id)
        assertTrue(ledger.any { it.kind == EntryKind.PAYMENT && it.status == PayStatus.CONFIRMED })
        assertEquals(arjun.deposit, ledger.filter { it.kind == EntryKind.DEPOSIT_REFUND }.sumOf { it.amount })
        assertEquals(0, Billing.balance(ledger).dues)
        assertEquals(GrievanceStatus.RESOLVED, data.grievances.first { it.residentId == arjun.id }.status)
    }
}
