package com.pgmanager.app

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.pgmanager.app.ui.tour.Tour
import com.pgmanager.app.ui.tour.TourKey
import com.pgmanager.app.ui.tour.TourStep

/** Plays the guided tour like a person would: read the step, tap whatever is highlighted (or the bar's button). */
class TourDriver(private val rule: ComposeTestRule, private val readMs: Long = 0) {
    private val tour get() = Tour.current ?: error("Tour not created")

    fun start() {
        rule.waitUntil(10000) { rule.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.TestTag)).fetchSemanticsNodes().isNotEmpty() }
        rule.waitUntil(10000) { rule.onAllNodes(androidx.compose.ui.test.hasTestTag("tour:start")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("tour:start").performClick()
        rule.waitUntil(5000) { tour.active }
    }

    /** Runs every step; [onStep] is called once per step before it's acted on (e.g. for screenshots). */
    fun run(onStep: (Int, TourStep) -> Unit = { _, _ -> }) {
        var guard = 0
        while (tour.active && guard++ < 80) {
            val i = tour.index
            val s = tour.step
            rule.waitForIdle()
            if (s.fill != null) {                         // wait until the screen has filled itself in
                try { rule.waitUntil(10000) { tour.filledIndex == i } }
                catch (e: Throwable) { throw AssertionError("Step ${i + 1} \"${s.title}\": the screen didn't fill in '${s.fill}'", e) }
                rule.waitForIdle()
            }
            onStep(i, s)
            if (readMs > 0) Thread.sleep(readMs)
            if (tour.isLast) { rule.onNodeWithTag("tour:action").performClick(); rule.waitUntil(5000) { !tour.active }; break }
            if (s.target != null) {
                val m = SemanticsMatcher.expectValue(TourKey, s.target)
                try {
                    rule.waitUntil(10000) { rule.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() }
                } catch (e: Throwable) { throw AssertionError("Step ${i + 1} \"${s.title}\": target '${s.target}' not on screen", e) }
                val node = rule.onAllNodes(m).onFirst()
                try { node.performScrollTo() } catch (e: Throwable) { }
                rule.waitForIdle()
                node.performClick()
            } else {
                rule.onNodeWithTag("tour:action").performClick()
            }
            try {
                rule.waitUntil(12000) { tour.index != i || !tour.active }
            } catch (e: Throwable) { throw AssertionError("Step ${i + 1} \"${s.title}\" didn't move on (at='${tour.at}')", e) }
        }
    }
}
