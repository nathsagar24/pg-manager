package com.pgmanager.app.ui.tour

import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pgmanager.app.data.AppData
import com.pgmanager.app.logic.Ops
import com.pgmanager.app.ui.Nav
import com.pgmanager.app.ui.Session
import androidx.compose.runtime.withFrameNanos
import java.time.LocalDate

/** Who is "holding the phone" in a tour step. */
enum class Who(val label: String) { NARRATOR("RentNest guided demo"), ARJUN("Arjun's phone"), OWNER("Owner's phone") }

/** What a step can look at and do. */
class TourCtx(val data: AppData, val nav: Nav, val session: Session, val context: Context)

class TourStep(
    val who: Who,
    val title: String,
    val text: String,
    /** Key of the button to highlight (see [tourTarget]); null for narration-only steps. */
    val target: String? = null,
    /** Which screen should fill in its fields for this step (see [TourFill]). */
    val fill: String? = null,
    /** A button in the narration bar, e.g. switching to the other person's phone. */
    val actionLabel: String? = null,
    val action: ((TourCtx) -> Unit)? = null,
    /** When this returns true the tour moves on by itself. */
    val done: (TourCtx, Tour) -> Boolean = { _, _ -> false },
)

/**
 * The guided demo: one person's journey through the real screens, with narration, a highlighted button
 * for each step, and forms filled in automatically.
 */
class Tour {
    init { current = this }
    companion object {
        /** The app's tour (for tests). */
        @Volatile var current: Tour? = null
    }

    var active by mutableStateOf(false)
        private set
    var index by mutableIntStateOf(0)
        private set
    /** What the current screen reports about itself (e.g. "adm:2" = admission step 3). */
    var at by mutableStateOf("")
    /** Index of the last step whose screen has filled itself in. */
    var filledIndex by mutableIntStateOf(-1)
    val steps: List<TourStep> = GuidedJourney.steps
    val step get() = steps[index]
    val isLast get() = index == steps.lastIndex

    fun start(c: TourCtx) {
        c.session.local.update { Ops.demo(LocalDate.now()) }   // always the same starting point
        c.session.useLocal()
        at = ""; index = 0; filledIndex = -1; active = true
    }

    fun next() { if (index < steps.lastIndex) index++ }
    fun exit() { active = false; at = "" }

    fun isTarget(key: String) = active && step.target == key
    fun wantsFill(key: String) = active && step.fill == key

    /** Moves past every step whose goal has been reached. */
    fun advance(c: TourCtx) {
        var guard = 0
        while (active && !isLast && guard++ < 6 && runCatching { step.done(c, this) }.getOrDefault(false)) index++
    }
}

val LocalTour = staticCompositionLocalOf { Tour() }

/** Lets tests find tour targets. */
val TourKey = SemanticsPropertyKey<String>("TourKey")
var SemanticsPropertyReceiver.tourKey by TourKey

private val Pulse = Color(0xFFE8A33D)

/** Marks a button as a tour target: it pulses and scrolls into view when it's the one to press. */
fun Modifier.tourTarget(key: String): Modifier = composed {
    val tour = LocalTour.current
    val on = tour.isTarget(key)
    val req = remember { BringIntoViewRequester() }
    LaunchedEffect(on) { if (on) { repeat(3) { withFrameNanos { } }; runCatching { req.bringIntoView() } } }
    val base = this.semantics { tourKey = key }.bringIntoViewRequester(req)
    if (!on) base else {
        val t = rememberInfiniteTransition(label = "pulse")
        val a by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "a")
        base.border(BorderStroke(4.dp, Pulse.copy(alpha = a)), RoundedCornerShape(16.dp))
    }
}

/** Runs [fill] once when the current tour step asks this screen to fill itself in. */
@Composable
fun TourFill(key: String, fill: () -> Unit) {
    val tour = LocalTour.current
    LaunchedEffect(tour.active, tour.index) {
        if (tour.wantsFill(key) && tour.filledIndex != tour.index) {
            repeat(2) { withFrameNanos { } }   // let the screen settle first (frame-based, so tests can drive it)
            fill()
            tour.filledIndex = tour.index
        }
    }
}

/** Screens report where they are (e.g. which admission step), so the tour knows when to move on. */
@Composable
fun TourReport(value: String) {
    val tour = LocalTour.current
    LaunchedEffect(value, tour.active) { if (tour.active) tour.at = value }
}
