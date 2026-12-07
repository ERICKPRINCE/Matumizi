package app.matumizi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RingCollapseTest {
    private val delta = 0.0001f

    @Test
    fun theRingIsUntouchedWhileItIsBelowTheEdge() {
        assertEquals(0f, RingCollapse.progress(ringTop = 300, ringHeight = 600, edge = 0, scrolledPast = false), delta)
        assertEquals(0f, RingCollapse.progress(ringTop = 0, ringHeight = 600, edge = 0, scrolledPast = false), delta)
    }

    @Test
    fun halfGoneIsHalfWay() {
        assertEquals(0.5f, RingCollapse.progress(-300, 600, 0, false), delta)
        // The edge is where the pinned bar ends, not necessarily the top of the list.
        assertEquals(0.5f, RingCollapse.progress(-200, 600, 100, false), delta)
        assertEquals(0f, RingCollapse.progress(100, 600, 100, false), delta)
    }

    @Test
    fun aRingFullyAboveTheEdgeIsFullyCollapsed() {
        assertEquals(1f, RingCollapse.progress(-600, 600, 0, false), delta)
        assertEquals(1f, RingCollapse.progress(-900, 600, 0, false), delta)
    }

    @Test
    fun aRingThatIsNotOnScreenIsEitherGoneOrNotYetReached() {
        assertEquals(1f, RingCollapse.progress(null, 600, 0, scrolledPast = true), delta)
        assertEquals(0f, RingCollapse.progress(null, 600, 0, scrolledPast = false), delta)
    }

    @Test
    fun anUnmeasuredRingDoesNotCollapse() {
        assertEquals(0f, RingCollapse.progress(-50, 0, 0, false), delta)
    }

    @Test
    fun theRingShrinksFromFullSizeToTheEndScale() {
        assertEquals(1f, RingCollapse.ringScale(0f), delta)
        assertEquals(RingCollapse.END_SCALE, RingCollapse.ringScale(1f), delta)
        assertEquals((1f + RingCollapse.END_SCALE) / 2f, RingCollapse.ringScale(0.5f), delta)
        assertEquals(1f, RingCollapse.ringScale(-3f), delta)
        assertEquals(RingCollapse.END_SCALE, RingCollapse.ringScale(7f), delta)
    }

    @Test
    fun theBarAndTheRingAlwaysAddUpToOneSoTheAmountNeverFadesAway() {
        for (step in 0..40) {
            val progress = step / 40f
            assertEquals(1f, RingCollapse.barAlpha(progress) + RingCollapse.ringAlpha(progress), delta)
        }
    }

    @Test
    fun theRingStartsWholeAndTheBarEndsSolid() {
        assertEquals(1f, RingCollapse.ringAlpha(0f), delta)
        assertEquals(0f, RingCollapse.barAlpha(0f), delta)
        assertEquals(0f, RingCollapse.ringAlpha(1f), delta)
        assertEquals(1f, RingCollapse.barAlpha(1f), delta)
    }

    @Test
    fun theBarDoesNotShowBeforeTheFadeStartsAndIsSolidWhenItEnds() {
        assertEquals(0f, RingCollapse.barAlpha(RingCollapse.FADE_FROM), delta)
        assertEquals(0f, RingCollapse.barAlpha(RingCollapse.FADE_FROM - 0.1f), delta)
        assertEquals(1f, RingCollapse.barAlpha(RingCollapse.FADE_TO), delta)
    }

    @Test
    fun theBarOnlyEverGrowsAsTheRingLeaves() {
        var previous = -1f
        for (step in 0..100) {
            val alpha = RingCollapse.barAlpha(step / 100f)
            assertTrue(alpha >= previous)
            previous = alpha
        }
    }

    @Test
    fun screenReadersSwitchFromTheRingToTheBarExactlyOnce() {
        assertFalse(RingCollapse.barSpoken(0f))
        assertTrue(RingCollapse.barSpoken(1f))
        var flips = 0
        var previous = RingCollapse.barSpoken(0f)
        for (step in 1..100) {
            val now = RingCollapse.barSpoken(step / 100f)
            if (now != previous) flips++
            previous = now
        }
        assertEquals(1, flips)
    }

    @Test
    fun smoothStepRampsBetweenItsEnds() {
        assertEquals(0f, RingCollapse.smoothStep(2f, 4f, 1f), delta)
        assertEquals(1f, RingCollapse.smoothStep(2f, 4f, 5f), delta)
        assertEquals(0.5f, RingCollapse.smoothStep(2f, 4f, 3f), delta)
        // An empty range is a plain step instead of a division by zero.
        assertEquals(0f, RingCollapse.smoothStep(4f, 4f, 3f), delta)
        assertEquals(1f, RingCollapse.smoothStep(4f, 4f, 4f), delta)
    }
}

class DayScrollTest {
    private val d28 = LocalDate.of(2026, 11, 28)
    private val d27 = LocalDate.of(2026, 11, 27)
    private val index = DayIndex(listOf(d28 to listOf(11L, 12L), d27 to listOf(7L)))

    private fun item(key: Any?, top: Int) = ScrollSpy.Visible(key, top)

    // The list as it looks part-way down: the ring and week card have gone above the line, the period chips are
    // just under it, then the headings and rows of two days.
    private val screen = listOf(
        item("ring", -300),
        item("week", -100),
        item("controls", 20),
        item(DayKeys.header(d28), 80),
        item(11L, 120),
        item(12L, 190),
        item(DayKeys.header(d27), 300),
        item(7L, 340)
    )

    @Test
    fun aHeadingKeyRoundTripsToItsDay() {
        assertEquals(d28, DayKeys.dateOf(DayKeys.header(d28)))
        assertNotEquals(DayKeys.header(d28), DayKeys.header(d27))
    }

    @Test
    fun otherKeysAreNotDays() {
        assertNull(DayKeys.dateOf("ring"))
        assertNull(DayKeys.dateOf(42L))
        assertNull(DayKeys.dateOf(null))
        assertNull(DayKeys.dateOf("day-soon"))
        assertNull(DayKeys.dateOf("day-"))
    }

    @Test
    fun rowsAndHeadingsBothKnowTheirDay() {
        assertEquals(d28, index.dayOf(11L))
        assertEquals(d27, index.dayOf(7L))
        assertEquals(d27, index.dayOf(DayKeys.header(d27)))
        assertNull(index.dayOf(99L))
        assertNull(index.dayOf("week"))
        assertEquals(setOf(d28, d27), index.days)
    }

    @Test
    fun thereIsNoDayYetAboveTheFirstHeading() {
        assertNull(ScrollSpy.dayAt(screen, 60, index::dayOf))
    }

    @Test
    fun aHeadingTakesOverTheMomentItReachesTheLine() {
        assertNull(ScrollSpy.dayAt(screen, 79, index::dayOf))
        assertEquals(d28, ScrollSpy.dayAt(screen, 80, index::dayOf))
        assertEquals(d27, ScrollSpy.dayAt(screen, 300, index::dayOf))
        assertEquals(d28, ScrollSpy.dayAt(screen, 299, index::dayOf))
    }

    @Test
    fun aRowBelongsToItsDay() {
        assertEquals(d28, ScrollSpy.dayAt(screen, 150, index::dayOf))
        assertEquals(d27, ScrollSpy.dayAt(screen, 345, index::dayOf))
    }

    @Test
    fun aLineInTheGapBetweenItemsBelongsToTheItemAboveIt() {
        assertEquals(d27, ScrollSpy.dayAt(screen, 330, index::dayOf))
    }

    @Test
    fun thePastTheEndOfTheListStillBelongsToTheLastDay() {
        assertEquals(d27, ScrollSpy.dayAt(screen, 1000, index::dayOf))
    }

    @Test
    fun nothingAtOrAboveTheLineMeansNoDay() {
        assertNull(ScrollSpy.dayAt(listOf(item(11L, 200)), 100, index::dayOf))
        assertNull(ScrollSpy.dayAt(emptyList(), 0, index::dayOf))
    }
}

class ScrubTest {
    private val week = (22..28).map { LocalDate.of(2026, 11, it) }

    @Test
    fun findsTheColumnUnderTheFinger() {
        assertEquals(0, Scrub.columnAt(0f, 700f, 7))
        assertEquals(0, Scrub.columnAt(99f, 700f, 7))
        assertEquals(1, Scrub.columnAt(101f, 700f, 7))
        assertEquals(3, Scrub.columnAt(350f, 700f, 7))
        assertEquals(6, Scrub.columnAt(699f, 700f, 7))
    }

    @Test
    fun aFingerPastEitherEndStaysOnTheEndColumn() {
        assertEquals(0, Scrub.columnAt(-40f, 700f, 7))
        assertEquals(6, Scrub.columnAt(700f, 700f, 7))
        assertEquals(6, Scrub.columnAt(900f, 700f, 7))
    }

    @Test
    fun thereIsNothingToBeOverWithoutColumnsOrWidth() {
        assertEquals(-1, Scrub.columnAt(10f, 700f, 0))
        assertEquals(-1, Scrub.columnAt(10f, 0f, 7))
    }

    @Test
    fun aSingleColumnIsAlwaysTheOneUnderTheFinger() {
        assertEquals(0, Scrub.columnAt(50f, 100f, 1))
    }

    @Test
    fun onlyJumpsToDaysTheListHas() {
        val listed = setOf(week[6], week[5])
        assertEquals(week[6], Scrub.targetDay(week, 6, listed))
        assertEquals(week[5], Scrub.targetDay(week, 5, listed))
        assertNull(Scrub.targetDay(week, 0, listed))
        assertNull(Scrub.targetDay(week, 9, listed))
        assertNull(Scrub.targetDay(week, -1, listed))
    }

    @Test
    fun aTickIsDueOnlyWhenTheFingerArrivesOnANewDay() {
        assertTrue(Scrub.tickDue(null, week[3]))
        assertFalse(Scrub.tickDue(week[3], week[3]))
        assertTrue(Scrub.tickDue(week[3], week[4]))
        assertFalse(Scrub.tickDue(week[3], null))
    }

    @Test
    fun aHeadingLandsAtTheLineAndNeverLowerThanTheContentStart() {
        assertEquals(60, Scrub.landingOffset(contentTop = 180, line = 120))
        assertEquals(0, Scrub.landingOffset(contentTop = 120, line = 120))
        assertEquals(0, Scrub.landingOffset(contentTop = 100, line = 120))
    }
}

class RollTest {
    private fun changes(plan: List<Roll.Column>) = plan.map { it.change }
    private fun ranks(plan: List<Roll.Column>) = plan.map { it.rank }

    @Test
    fun anUnchangedNumberStaysStill() {
        val plan = Roll.plan("1,323", "1,323")
        assertEquals(5, plan.size)
        assertTrue(plan.all { it.change == Roll.Change.SAME })
        assertEquals(0, Roll.totalMs(plan))
    }

    @Test
    fun onlyTheDigitsThatChangedRoll() {
        val plan = Roll.plan("1,323", "1,280")
        assertEquals(
            listOf(Roll.Change.SAME, Roll.Change.SAME, Roll.Change.ROLL, Roll.Change.ROLL, Roll.Change.ROLL),
            changes(plan)
        )
        // The ones digit leads, then the tens, then the hundreds.
        assertEquals(listOf(0, 0, 2, 1, 0), ranks(plan))
        assertEquals('3', plan[2].before)
        assertEquals('2', plan[2].now)
    }

    @Test
    fun aLongerNumberGrowsNewColumnsOnTheLeft() {
        val plan = Roll.plan("999", "1,000")
        assertEquals(
            listOf(Roll.Change.ENTER, Roll.Change.ENTER, Roll.Change.ROLL, Roll.Change.ROLL, Roll.Change.ROLL),
            changes(plan)
        )
        assertNull(plan[0].before)
        assertEquals('1', plan[0].now)
        assertEquals(',', plan[1].now)
        assertEquals(listOf(4, 3, 2, 1, 0), ranks(plan))
    }

    @Test
    fun aShorterNumberLosesColumnsOnTheLeft() {
        val plan = Roll.plan("1,000", "999")
        assertEquals(
            listOf(Roll.Change.LEAVE, Roll.Change.LEAVE, Roll.Change.ROLL, Roll.Change.ROLL, Roll.Change.ROLL),
            changes(plan)
        )
        assertEquals('1', plan[0].before)
        assertNull(plan[0].now)
    }

    @Test
    fun aDecimalPointAndCentsAppearWithoutShovingTheWholePartSideways() {
        val plan = Roll.plan("1,234", "1,234.50")
        assertEquals(
            List(5) { Roll.Change.SAME } + List(3) { Roll.Change.ENTER },
            changes(plan)
        )
        assertEquals(listOf(0, 0, 0, 0, 0, 2, 1, 0), ranks(plan))
        assertEquals('.', plan[5].now)
        assertEquals('5', plan[6].now)
        assertEquals('0', plan[7].now)
    }

    @Test
    fun centsLineUpOnTheirLeftEndAndTheWholePartOnItsRightEnd() {
        val plan = Roll.plan("12.50", "112.5")
        assertEquals(
            listOf(
                Roll.Change.ENTER, Roll.Change.SAME, Roll.Change.SAME,
                Roll.Change.SAME, Roll.Change.SAME, Roll.Change.LEAVE
            ),
            changes(plan)
        )
        assertEquals(listOf(1, 0, 0, 0, 0, 0), ranks(plan))
    }

    @Test
    fun aTrailingPointIsNotTreatedAsCents() {
        val plan = Roll.plan("12.", "12.")
        assertEquals(3, plan.size)
        assertTrue(plan.all { it.change == Roll.Change.SAME })
    }

    @Test
    fun startingFromNothingEverythingEntersAndGoingToNothingEverythingLeaves() {
        assertTrue(Roll.plan("", "250").all { it.change == Roll.Change.ENTER })
        assertTrue(Roll.plan("250", "").all { it.change == Roll.Change.LEAVE })
        assertTrue(Roll.plan("", "").isEmpty())
    }

    @Test
    fun aChangeThatIsNotTwoDigitsCrossFades() {
        assertEquals(listOf(Roll.Change.FADE), changes(Roll.plan("5", "-")))
    }

    @Test
    fun directionFollowsTheAmount() {
        assertEquals(1, Roll.direction(100L, 200L))
        assertEquals(-1, Roll.direction(200L, 100L))
        assertEquals(0, Roll.direction(200L, 200L))
        assertEquals(-1, Roll.direction(5L, -5L))
    }

    @Test
    fun theRightHandDigitLeadsAndTheStaggerIsCapped() {
        assertEquals(0, Roll.delayMs(0))
        assertEquals(Roll.STEP_MS, Roll.delayMs(1))
        assertEquals(Roll.MAX_DELAY_MS, Roll.delayMs(100))
        assertEquals(0, Roll.delayMs(-3))
    }

    @Test
    fun theWholeRollEndsWhenTheLastColumnSettles() {
        assertEquals(Roll.ROLL_MS, Roll.totalMs(Roll.plan("5", "6")))
        assertEquals(Roll.delayMs(4) + Roll.ROLL_MS, Roll.totalMs(Roll.plan("999", "1,000")))
        assertEquals(0, Roll.totalMs(emptyList()))
    }

    @Test
    fun noNumberTakesLongerThanTheRollPlusTheCap() {
        assertEquals(
            Roll.ROLL_MS + Roll.MAX_DELAY_MS,
            Roll.totalMs(Roll.plan("111111111111", "222222222222"))
        )
    }
}

class ArrivalsTest {
    private val now = 1_800_000_000_000L
    private fun row(id: Long, agoMs: Long) = Arrivals.Row(id, now - agoMs)

    @Test
    fun loadingTheListNeverCountsAsAnArrival() {
        assertTrue(Arrivals.fresh(null, listOf(row(1L, 1_000L)), now).isEmpty())
    }

    @Test
    fun aNewRecentPaymentArrives() {
        val rows = listOf(row(2L, 5_000L), row(1L, 10_000L))
        assertEquals(listOf(2L), Arrivals.fresh(setOf(1L), rows, now))
    }

    @Test
    fun paymentsTheListAlreadyHadDoNotArriveAgain() {
        val rows = listOf(row(2L, 5_000L), row(1L, 10_000L))
        assertTrue(Arrivals.fresh(setOf(1L, 2L), rows, now).isEmpty())
    }

    @Test
    fun oldPaymentsAppearingLaterAreHistoryNotArrivals() {
        // A catch-up scan or a restored backup adds payments from yesterday.
        val rows = listOf(row(2L, 24L * 60 * 60 * 1000), row(1L, 10_000L))
        assertTrue(Arrivals.fresh(setOf(1L), rows, now).isEmpty())
    }

    @Test
    fun theRecentWindowHasAnExactEdge() {
        assertEquals(listOf(2L), Arrivals.fresh(emptySet(), listOf(row(2L, Arrivals.RECENT_MS)), now))
        assertTrue(Arrivals.fresh(emptySet(), listOf(row(2L, Arrivals.RECENT_MS + 1)), now).isEmpty())
    }

    @Test
    fun aClockSlightlyAheadStillCountsButNotFarAhead() {
        assertEquals(listOf(3L), Arrivals.fresh(emptySet(), listOf(row(3L, -Arrivals.CLOCK_SLACK_MS)), now))
        assertTrue(Arrivals.fresh(emptySet(), listOf(row(3L, -Arrivals.CLOCK_SLACK_MS - 1)), now).isEmpty())
    }

    @Test
    fun aBurstThatIsTooBigIsAnImportNotPaymentsArriving() {
        val few = (1L..4L).map { row(it, 1_000L) }
        assertEquals(listOf(1L, 2L, 3L, 4L), Arrivals.fresh(emptySet(), few, now))
        val many = (1L..5L).map { row(it, 1_000L) }
        assertTrue(Arrivals.fresh(emptySet(), many, now).isEmpty())
    }

    @Test
    fun collectsEveryIdForTheNextLook() {
        assertEquals(setOf(1L, 2L), Arrivals.ids(listOf(row(1L, 0L), row(2L, 0L))))
    }
}

class DayMilestoneTest {
    private val allowance = 10_000L

    @Test
    fun withoutAShareThereAreNoLines() {
        assertEquals(DayMilestone.Level.NONE, DayMilestone.crossed(0L, 0L, 5_000L))
        assertEquals(DayMilestone.Level.NONE, DayMilestone.crossed(-5L, 0L, 100L))
    }

    @Test
    fun spendingThatDoesNotGoUpNeverCrossesAnything() {
        assertEquals(DayMilestone.Level.NONE, DayMilestone.crossed(allowance, 8_000L, 8_000L))
        assertEquals(DayMilestone.Level.NONE, DayMilestone.crossed(allowance, 8_000L, 7_000L))
    }

    @Test
    fun crossingThreeQuartersGivesTheFirstBuzz() {
        assertEquals(DayMilestone.Level.THREE_QUARTERS, DayMilestone.crossed(allowance, 7_000L, 7_600L))
        assertEquals(DayMilestone.Level.THREE_QUARTERS, DayMilestone.crossed(allowance, 0L, 7_500L))
        // Exactly 75% counts as reached, one cent short does not.
        assertEquals(DayMilestone.Level.THREE_QUARTERS, DayMilestone.crossed(allowance, 7_499L, 7_500L))
        assertEquals(DayMilestone.Level.NONE, DayMilestone.crossed(allowance, 7_000L, 7_499L))
    }

    @Test
    fun aLineIsOnlyCrossedOnce() {
        assertEquals(DayMilestone.Level.NONE, DayMilestone.crossed(allowance, 7_500L, 7_600L))
        assertEquals(DayMilestone.Level.NONE, DayMilestone.crossed(allowance, 9_000L, 9_900L))
    }

    @Test
    fun usingUpAllOfTodaysShareGivesTheFirmerBuzz() {
        assertEquals(DayMilestone.Level.FULL, DayMilestone.crossed(allowance, 9_000L, 10_000L))
        assertEquals(DayMilestone.Level.FULL, DayMilestone.crossed(allowance, 9_999L, 10_000L))
    }

    @Test
    fun jumpingPastBothLinesGivesTheStrongerOne() {
        assertEquals(DayMilestone.Level.FULL, DayMilestone.crossed(allowance, 5_000L, 13_000L))
    }

    @Test
    fun beingAlreadyOverStaysQuiet() {
        assertEquals(DayMilestone.Level.NONE, DayMilestone.crossed(allowance, 10_000L, 12_000L))
        assertEquals(DayMilestone.Level.NONE, DayMilestone.crossed(allowance, 12_000L, 15_000L))
    }
}

class PullTest {
    @Test
    fun noPullMeansNoStretch() {
        assertEquals(0f, Pull.stretch(0f), 0f)
        assertEquals(0f, Pull.stretch(-1f), 0f)
        assertEquals(0f, Pull.stretch(Float.NaN), 0f)
    }

    @Test
    fun aFullPullStretchesThreeQuartersOfTheWay() {
        assertEquals(0.75f, Pull.stretch(1f), 0.001f)
    }

    @Test
    fun theStretchGrowsButNeverReachesTheLimit() {
        var previous = 0f
        for (step in 1..100) {
            val stretch = Pull.stretch(step / 10f)
            assertTrue(stretch > previous)
            assertTrue(stretch < 1f)
            previous = stretch
        }
    }

    @Test
    fun releasingSearchesOnlyFromAFullPull() {
        assertFalse(Pull.armed(0f))
        assertFalse(Pull.armed(0.99f))
        assertTrue(Pull.armed(1f))
        assertTrue(Pull.armed(1.7f))
    }

    @Test
    fun theHintFollowsThePull() {
        assertEquals(Pull.Hint.PULL, Pull.hint(0.2f, looking = false))
        assertEquals(Pull.Hint.LET_GO, Pull.hint(1.2f, looking = false))
        assertEquals(Pull.Hint.LOOKING, Pull.hint(0f, looking = true))
        assertEquals(Pull.Hint.LOOKING, Pull.hint(1.5f, looking = true))
    }

    @Test
    fun everyHintHasWords() {
        assertTrue(Pull.Hint.entries.all { Pull.text(it).isNotBlank() })
    }
}

class StaggerTest {
    @Test
    fun theFirstStartsAtOnceAndTheLastInTimeToFinish() {
        assertEquals(0, Stagger.delayMs(0, 7, 600, 300))
        assertEquals(300, Stagger.delayMs(6, 7, 600, 300))
    }

    @Test
    fun theRestAreSpacedEvenly() {
        assertEquals(listOf(0, 50, 100, 150, 200, 250, 300), (0..6).map { Stagger.delayMs(it, 7, 600, 300) })
    }

    @Test
    fun nothingRunsPastTheTotalTime() {
        for (count in 1..30) {
            for (index in 0 until count) {
                assertTrue(Stagger.delayMs(index, count, 600, 320) + 320 <= 600)
            }
        }
    }

    @Test
    fun aSingleItemOrNoRoomMeansNoDelay() {
        assertEquals(0, Stagger.delayMs(0, 1, 600, 300))
        assertEquals(0, Stagger.delayMs(3, 7, 300, 300))
        assertEquals(0, Stagger.delayMs(3, 7, 200, 300))
    }

    @Test
    fun anIndexOutOfRangeIsHeldToTheEnds() {
        assertEquals(0, Stagger.delayMs(-2, 7, 600, 300))
        assertEquals(300, Stagger.delayMs(99, 7, 600, 300))
    }
}

class BoundsTest {
    private val delta = 0.0001f

    @Test
    fun sizeComesFromTheEdges() {
        val b = Bounds(10f, 20f, 110f, 70f)
        assertEquals(100f, b.width, delta)
        assertEquals(50f, b.height, delta)
    }

    @Test
    fun withinKeepsWhatIsInsideAndTrimsWhatIsNot() {
        val screen = Bounds(0f, 0f, 1000f, 2000f)
        assertEquals(Bounds(100f, 200f, 300f, 400f), Bounds(100f, 200f, 300f, 400f).within(screen))
        assertEquals(Bounds(0f, 1900f, 500f, 2000f), Bounds(-50f, 1900f, 500f, 2100f).within(screen))
    }

    @Test
    fun withinIsNullWhenNothingIsInside() {
        val screen = Bounds(0f, 0f, 1000f, 2000f)
        assertNull(Bounds(0f, 2100f, 500f, 2200f).within(screen))
        // Touching along an edge is not inside: there is no area to show.
        assertNull(Bounds(0f, 2000f, 500f, 2100f).within(screen))
        assertNull(Bounds(Float.NaN, 0f, 500f, 100f).within(screen))
    }

    @Test
    fun betweenMovesEveryEdgeTheSameFractionOfTheWay() {
        val from = Bounds(0f, 100f, 200f, 200f)
        val to = Bounds(100f, 300f, 300f, 700f)
        assertEquals(from, Bounds.between(from, to, 0f))
        assertEquals(to, Bounds.between(from, to, 1f))
        assertEquals(Bounds(50f, 200f, 250f, 450f), Bounds.between(from, to, 0.5f))
    }

    @Test
    fun scalingAboutTheCentreKeepsTheCentre() {
        val b = Bounds(0f, 0f, 1000f, 2000f).scaledAboutCentre(0.9f)
        assertEquals(50f, b.left, delta)
        assertEquals(100f, b.top, delta)
        assertEquals(950f, b.right, delta)
        assertEquals(1900f, b.bottom, delta)
    }
}

class ContainerMorphTest {
    private val delta = 0.0001f
    private val whole = Bounds(0f, 0f, 1080f, 2400f)
    private val row = Bounds(48f, 900f, 1032f, 1050f)

    @Test
    fun theCardStartsOnItsOriginAndEndsOnTheScreen() {
        assertEquals(row, ContainerMorph.bounds(row, whole, 0f))
        assertEquals(whole, ContainerMorph.bounds(row, whole, 1f))
    }

    @Test
    fun aProgressOutsideZeroToOneIsHeldToTheEnds() {
        assertEquals(row, ContainerMorph.bounds(row, whole, -0.5f))
        assertEquals(whole, ContainerMorph.bounds(row, whole, 1.5f))
        assertEquals(row, ContainerMorph.bounds(row, whole, Float.NaN))
    }

    @Test
    fun theCardNeverLeavesTheSpaceBetweenItsOriginAndTheScreen() {
        var p = 0f
        while (p <= 1f) {
            val b = ContainerMorph.bounds(row, whole, p)
            assertTrue(b.left in 0f..row.left)
            assertTrue(b.top in 0f..row.top)
            assertTrue(b.right in row.right..whole.right)
            assertTrue(b.bottom in row.bottom..whole.bottom)
            p += 0.01f
        }
    }

    @Test
    fun theCardOnlyEverGrowsAsItOpens() {
        var before = ContainerMorph.bounds(row, whole, 0f)
        var p = 0.01f
        while (p <= 1f) {
            val now = ContainerMorph.bounds(row, whole, p)
            assertTrue(now.width >= before.width - delta)
            assertTrue(now.height >= before.height - delta)
            before = now
            p += 0.01f
        }
    }

    @Test
    fun aReportedPlaceOnScreenIsWhereTheCardStarts() {
        assertEquals(row, ContainerMorph.originFor(row, whole))
    }

    @Test
    fun aPlacePartlyOffScreenIsTrimmedToWhatShows() {
        val half = Bounds(48f, 2350f, 1032f, 2500f)
        assertEquals(Bounds(48f, 2350f, 1032f, 2400f), ContainerMorph.originFor(half, whole))
    }

    @Test
    fun noPlaceOrOneThatIsOffScreenStartsFromTheMiddleOfTheScreen() {
        val middle = whole.scaledAboutCentre(ContainerMorph.FALLBACK_SCALE)
        assertEquals(middle, ContainerMorph.originFor(null, whole))
        assertEquals(middle, ContainerMorph.originFor(Bounds(0f, 2500f, 500f, 2600f), whole))
    }

    @Test
    fun cornersStartRoundAndEndSquare() {
        assertEquals(28f, ContainerMorph.cornerRadius(28f, 0f), delta)
        assertEquals(0f, ContainerMorph.cornerRadius(28f, 1f), delta)
    }

    @Test
    fun cornersOnlyEverSquareOffAndNeverGoNegative() {
        var before = ContainerMorph.cornerRadius(28f, 0f)
        var p = 0.01f
        while (p <= 1.2f) {
            val now = ContainerMorph.cornerRadius(28f, p)
            assertTrue(now <= before + delta)
            assertTrue(now >= 0f)
            before = now
            p += 0.01f
        }
        assertEquals(28f, ContainerMorph.cornerRadius(28f, Float.NaN), delta)
    }

    @Test
    fun aCardPulledBackALittleIsVisiblyRounded() {
        // At the far end of the back swipe the corners should be well over a quarter of the largest radius.
        val atFarEnd = ContainerMorph.cornerRadius(28f, BackScrub.at(1f))
        assertTrue(atFarEnd > 28f * 0.25f)
    }

    @Test
    fun theFillIsSolidBeforeTheCardHasGrownFar() {
        assertEquals(0f, ContainerMorph.fill(0f), delta)
        assertEquals(1f, ContainerMorph.fill(0.25f), delta)
        assertEquals(1f, ContainerMorph.fill(1f), delta)
    }

    @Test
    fun theContentsAppearLateAndLeaveFirst() {
        assertEquals(0f, ContainerMorph.content(0f), delta)
        assertEquals(0f, ContainerMorph.content(0.3f), delta)
        assertEquals(1f, ContainerMorph.content(0.8f), delta)
        assertEquals(1f, ContainerMorph.content(1f), delta)
        assertTrue(ContainerMorph.content(0.5f) > 0f && ContainerMorph.content(0.5f) < 1f)
    }

    @Test
    fun theScrimDeepensAsTheCardGrows() {
        assertEquals(0f, ContainerMorph.scrim(0f), delta)
        assertEquals(ContainerMorph.MAX_SCRIM, ContainerMorph.scrim(0.5f), delta)
        assertEquals(ContainerMorph.MAX_SCRIM, ContainerMorph.scrim(1f), delta)
        assertTrue(ContainerMorph.scrim(0.25f) > 0f && ContainerMorph.scrim(0.25f) < ContainerMorph.MAX_SCRIM)
    }

    @Test
    fun fillContentAndScrimAreAlwaysBetweenNothingAndAll() {
        var p = -0.2f
        while (p <= 1.2f) {
            for (v in listOf(ContainerMorph.fill(p), ContainerMorph.content(p), ContainerMorph.scrim(p) / ContainerMorph.MAX_SCRIM)) {
                assertTrue(v >= 0f && v <= 1f)
            }
            p += 0.01f
        }
    }
}

class BackScrubTest {
    private val delta = 0.0001f

    @Test
    fun aSwipeThatHasNotMovedLeavesTheCardOpen() {
        assertEquals(1f, BackScrub.at(0f), delta)
    }

    @Test
    fun aFullSwipeTakesTheCardOnlyPartOfTheWayHome() {
        assertEquals(1f - BackScrub.TRAVEL, BackScrub.at(1f), delta)
    }

    @Test
    fun theFurtherTheSwipeTheCloserToTheOrigin() {
        var before = BackScrub.at(0f)
        var progress = 0.05f
        while (progress <= 1f) {
            val now = BackScrub.at(progress)
            assertTrue(now <= before)
            before = now
            progress += 0.05f
        }
    }

    @Test
    fun aSwipeOutsideZeroToOneOrNotANumberIsHeldToTheEnds() {
        assertEquals(1f, BackScrub.at(-1f), delta)
        assertEquals(1f, BackScrub.at(Float.NaN), delta)
        assertEquals(1f - BackScrub.TRAVEL, BackScrub.at(3f), delta)
    }

    @Test
    fun theContentsStayFullyVisibleAndTheFillSolidWhileDragging() {
        // The screen should look like it is being pulled back, not like it is fading out under the finger.
        val atFarEnd = BackScrub.at(1f)
        assertEquals(1f, ContainerMorph.content(atFarEnd), 0.0001f)
        assertEquals(1f, ContainerMorph.fill(atFarEnd), 0.0001f)
    }
}

class RowBoundsTest {
    // A list 1000 wide and 1800 tall with its top edge 100 down the screen, 48 of padding down each side,
    // and 204 of padding above its first row (so the list reports its own top edge as -204).
    private fun row(offset: Int, size: Int = 150, hiddenTop: Float = 204f) = RowBounds.of(
        listLeft = 0f, listTop = 100f, listWidth = 1000f, listHeight = 1800f,
        sidePadding = 48f, hiddenTop = hiddenTop,
        itemOffset = offset, itemSize = size, viewportStartOffset = -204
    )

    @Test
    fun theFirstRowSitsBelowTheTopPadding() {
        assertEquals(Bounds(48f, 304f, 952f, 454f), row(offset = 0))
    }

    @Test
    fun scrollingMovesTheRowUpByTheSameAmount() {
        assertEquals(Bounds(48f, 504f, 952f, 654f), row(offset = 200))
        // With nothing covering the top of the list, a row that has scrolled up a little shows whole.
        assertEquals(Bounds(48f, 254f, 952f, 404f), row(offset = -50, hiddenTop = 0f))
    }

    @Test
    fun aRowPartlyUnderThePinnedBarCountsOnlyForWhatShows() {
        // The bar covers the top 204 of the list, which is down to 304 on screen.
        assertEquals(Bounds(48f, 304f, 952f, 354f), row(offset = -150, size = 200))
    }

    @Test
    fun aRowWhollyUnderThePinnedBarIsNotShowing() {
        assertNull(row(offset = -400, size = 150))
    }

    @Test
    fun aRowBelowTheBottomOfTheListIsNotShowing() {
        assertNull(row(offset = 1800, size = 150))
    }

    @Test
    fun aRowAtTheBottomEdgeIsTrimmed() {
        // The list ends at 1900 on screen, so a row starting at 1850 shows for 50.
        assertEquals(Bounds(48f, 1850f, 952f, 1900f), row(offset = 1546, size = 150))
    }
}

class WaveRunTest {
    private val delta = 0.0001f

    @Test
    fun theRingStartsFlatAndRisesToFullHeight() {
        assertEquals(0f, WaveRun.amplitude(0f), delta)
        assertTrue(WaveRun.amplitude(WaveRun.RISE_MS / 2f) in 0.01f..0.99f)
        assertEquals(1f, WaveRun.amplitude(WaveRun.RISE_MS), delta)
    }

    @Test
    fun itStaysAtFullHeightUntilTheRunIsOver() {
        assertEquals(1f, WaveRun.amplitude(2_000f), delta)
        assertEquals(1f, WaveRun.amplitude(WaveRun.RUN_MS), delta)
    }

    @Test
    fun thenItSettlesToTheRestingHeightAndStaysThere() {
        assertEquals(WaveRun.REST, WaveRun.amplitude(WaveRun.TOTAL_MS), delta)
        assertEquals(WaveRun.REST, WaveRun.amplitude(WaveRun.TOTAL_MS + 60_000f), delta)
        var last = 1f
        var t = WaveRun.RUN_MS
        while (t <= WaveRun.TOTAL_MS) {
            val now = WaveRun.amplitude(t)
            assertTrue("the wave only comes down while it settles", now <= last + delta)
            last = now
            t += 50f
        }
    }

    @Test
    fun theRestingWaveIsGentleButNotFlat() {
        assertTrue(WaveRun.REST > 0f)
        assertTrue(WaveRun.REST < 1f)
    }

    @Test
    fun itStopsMovingExactlyWhenTheRunIsOver() {
        assertTrue(WaveRun.moving(0f))
        assertTrue(WaveRun.moving(WaveRun.RUN_MS))
        assertTrue(WaveRun.moving(WaveRun.TOTAL_MS - 1f))
        assertFalse(WaveRun.moving(WaveRun.TOTAL_MS))
        assertFalse(WaveRun.moving(WaveRun.TOTAL_MS + 1_000f))
    }

    @Test
    fun theWholeRunIsOverInAFewSeconds() {
        assertTrue(WaveRun.TOTAL_MS <= 6_000f)
    }

    @Test
    fun aBrokenTimeReadsAsAtRestAndNeverAsMoving() {
        assertEquals(WaveRun.REST, WaveRun.amplitude(Float.NaN), delta)
        assertFalse(WaveRun.moving(Float.NaN))
        assertEquals(0f, WaveRun.amplitude(-500f), delta)
    }
}

class BarBlurTest {
    private val delta = 0.0001f

    @Test
    fun theBlurEndsWhereTheBarEnds() {
        assertEquals(0.085f, BarBlur.fadeEnd(clearFrom = 68f, listHeight = 800f), delta)
        assertEquals(0.17f, BarBlur.fadeEnd(clearFrom = 68f, listHeight = 400f), delta)
    }

    @Test
    fun itNeverTouchesTheEdgesOfTheList() {
        assertEquals(BarBlur.MIN_END, BarBlur.fadeEnd(clearFrom = 0f, listHeight = 800f), delta)
        assertEquals(BarBlur.MIN_END, BarBlur.fadeEnd(clearFrom = -20f, listHeight = 800f), delta)
        assertEquals(BarBlur.MAX_END, BarBlur.fadeEnd(clearFrom = 700f, listHeight = 800f), delta)
        assertEquals(BarBlur.MAX_END, BarBlur.fadeEnd(clearFrom = 68f, listHeight = 50f), delta)
    }

    @Test
    fun aListThatHasNotBeenMeasuredFallsBackToASafeValue() {
        assertEquals(BarBlur.FALLBACK_END, BarBlur.fadeEnd(68f, 0f), delta)
        assertEquals(BarBlur.FALLBACK_END, BarBlur.fadeEnd(68f, -5f), delta)
        assertEquals(BarBlur.FALLBACK_END, BarBlur.fadeEnd(68f, Float.NaN), delta)
        assertEquals(BarBlur.FALLBACK_END, BarBlur.fadeEnd(Float.NaN, 800f), delta)
    }

    @Test
    fun theFallbackAndTheLimitsAreInOrder() {
        assertTrue(BarBlur.MIN_END < BarBlur.FALLBACK_END)
        assertTrue(BarBlur.FALLBACK_END < BarBlur.MAX_END)
        assertTrue(BarBlur.MAX_END < 1f)
    }
}

class GlowTest {
    private val delta = 0.0001f

    @Test
    fun anEmptyRingHasNoGlowAndNoArc() {
        assertEquals(0f, Glow.strength(0f), delta)
        assertEquals(0f, Glow.sweepRadians(0f), delta)
    }

    @Test
    fun aFullRingGlowsAllTheWayRound() {
        assertEquals(Glow.STRENGTH, Glow.strength(1f), delta)
        assertEquals(Glow.FULL_TURN, Glow.sweepRadians(1f), delta)
        assertEquals(6.2831855f, Glow.FULL_TURN, delta)
    }

    @Test
    fun halfTheRingIsHalfTheCircle() {
        assertEquals(Glow.FULL_TURN / 2f, Glow.sweepRadians(0.5f), delta)
        assertEquals(Glow.STRENGTH, Glow.strength(0.5f), delta)
    }

    @Test
    fun theGlowGrowsInWithTheFirstBitOfTheArc() {
        assertTrue(Glow.strength(0.03f) in 0.01f..(Glow.STRENGTH - 0.01f))
        assertEquals(Glow.STRENGTH, Glow.strength(0.06f), delta)
    }

    @Test
    fun outOfRangeAndBrokenValuesStaySane() {
        assertEquals(0f, Glow.strength(Float.NaN), delta)
        assertEquals(0f, Glow.sweepRadians(Float.NaN), delta)
        assertEquals(Glow.FULL_TURN, Glow.sweepRadians(3f), delta)
        assertEquals(0f, Glow.sweepRadians(-1f), delta)
        assertEquals(Glow.STRENGTH, Glow.strength(7f), delta)
        assertEquals(0f, Glow.strength(-1f), delta)
    }
}

class EntranceTest {
    private val delta = 0.0001f
    private val end = Entrance.TOTAL_MS.toFloat()

    @Test
    fun theFirstTurnStartsAtOnceAndTheLastOneEndsOnTime() {
        assertEquals(0f, Entrance.startMs(0), delta)
        assertEquals((Entrance.TOTAL_MS - Entrance.ITEM_MS).toFloat(), Entrance.startMs(Entrance.TURNS - 1), delta)
    }

    @Test
    fun turnsStartInOrderAndNoneFinishesAfterTheTotal() {
        var previous = -1f
        for (turn in 0 until Entrance.TURNS) {
            val start = Entrance.startMs(turn)
            assertTrue("turn $turn starts after the one before", start >= previous)
            assertTrue("turn $turn is over in time", start + Entrance.ITEM_MS <= end + delta)
            previous = start
        }
    }

    @Test
    fun nothingHasStartedWhenTheClockIsAtZero() {
        for (turn in 0 until Entrance.TURNS) assertEquals(0f, Entrance.progress(0f, turn), delta)
    }

    @Test
    fun everythingIsInPlaceOnceTheClockReachesTheTotal() {
        for (turn in 0 until Entrance.TURNS) {
            assertEquals(1f, Entrance.progress(end, turn), delta)
            assertEquals(1f, Entrance.progress(end + 5_000f, turn), delta)
        }
    }

    @Test
    fun aPieceOnlyEverMovesForwardAsTheClockRuns() {
        for (turn in 0 until Entrance.TURNS) {
            var last = 0f
            var t = 0f
            while (t <= end) {
                val p = Entrance.progress(t, turn)
                assertTrue("turn $turn went backwards at $t", p >= last - delta)
                assertTrue(p in 0f..1f)
                last = p
                t += 10f
            }
        }
    }

    @Test
    fun earlierTurnsAreAlwaysFurtherAlongThanLaterOnes() {
        var t = 0f
        while (t <= end) {
            for (turn in 1 until Entrance.TURNS) {
                assertTrue(Entrance.progress(t, turn - 1) >= Entrance.progress(t, turn) - delta)
            }
            t += 20f
        }
    }

    @Test
    fun theTurnCountsFromTheRingAndStaysInRange() {
        assertEquals(0, Entrance.turn(position = 0, ringPosition = 0))
        assertEquals(3, Entrance.turn(position = 5, ringPosition = 2))
        // The card above the ring goes with the ring.
        assertEquals(0, Entrance.turn(position = 0, ringPosition = 1))
        assertEquals(Entrance.TURNS - 1, Entrance.turn(position = 400, ringPosition = 1))
        assertEquals(Entrance.TURNS - 1, Entrance.turn(position = Int.MAX_VALUE, ringPosition = 0))
    }

    @Test
    fun anOutOfRangeTurnIsTreatedAsTheNearestOne() {
        assertEquals(Entrance.startMs(0), Entrance.startMs(-4), delta)
        assertEquals(Entrance.startMs(Entrance.TURNS - 1), Entrance.startMs(99), delta)
    }

    @Test
    fun aBrokenClockLeavesEverythingInPlaceAndNeverHidden() {
        assertEquals(1f, Entrance.progress(Float.NaN, 0), delta)
        assertEquals(1f, Entrance.progress(Float.NaN, Entrance.TURNS - 1), delta)
        assertEquals(0f, Entrance.progress(-50f, 0), delta)
    }

    @Test
    fun theRiseLeftToGoIsTheOppositeOfTheProgress() {
        assertEquals(1f, Entrance.remaining(0f), delta)
        assertEquals(0f, Entrance.remaining(1f), delta)
        assertEquals(0.75f, Entrance.remaining(0.25f), delta)
        assertEquals(0f, Entrance.remaining(2f), delta)
        assertEquals(1f, Entrance.remaining(-1f), delta)
    }

    @Test
    fun theWeekBarsAndTheListShareTheSameTimeLimit() {
        // Both are spread out by [Stagger] inside the same total, so the whole entrance is one movement.
        val lastBar = Stagger.delayMs(6, 7, Entrance.TOTAL_MS, Entrance.ITEM_MS)
        assertEquals(Entrance.TOTAL_MS - Entrance.ITEM_MS, lastBar)
    }
}

class WhyAmountTest {
    private val days = listOf(
        LocalDate.of(2026, 12, 1),
        LocalDate.of(2026, 12, 3),
        LocalDate.of(2026, 12, 16),
        LocalDate.of(2026, 12, 30),
        LocalDate.of(2026, 12, 31),
        LocalDate.of(2028, 2, 29)
    )
    private val budgets = listOf(300_000L, 3_000_000L, 1_234_500L)

    private fun safeFor(budget: Long, monthSpent: Long, todaySpent: Long, day: LocalDate) =
        SafeToSpend.compute(budget, monthSpent, todaySpent, day)

    /** Every combination worth trying: spent before today and spent today, in awkward amounts with cents. */
    private fun everyCase(check: (SafeToSpend.Result, Long, Long, List<WhyAmount.Line>) -> Unit) {
        val amountsBefore = listOf(0L, 1L, 4_750L, 99_999L, 250_001L, 1_636_750L, 2_999_999L, 3_000_000L, 3_500_050L)
        val amountsToday = listOf(0L, 1L, 4_750L, 12_345L, 60_000L, 199_999L, 400_000L)
        for (day in days) for (budget in budgets) for (before in amountsBefore) for (today in amountsToday) {
            val monthSpent = before + today
            val safe = safeFor(budget, monthSpent, today, day)
            check(safe, monthSpent, today, WhyAmount.lines(safe, monthSpent, today))
        }
    }

    private fun shown(line: WhyAmount.Line): Long =
        Money.whole(line.cents, roundUp = line.rounding == WhyAmount.Rounding.UP)

    @Test
    fun withNoBudgetThereIsNoSum() {
        val safe = safeFor(0L, 50_000L, 10_000L, days[1])
        assertTrue(WhyAmount.lines(safe, 50_000L, 10_000L).isEmpty())
    }

    @Test
    fun anOnTrackSumFollowsLineByLine() {
        val budget = 3_000_000L
        val before = 1_636_750L
        val today = 4_750L
        val safe = safeFor(budget, before + today, today, days[1])
        val lines = WhyAmount.lines(safe, before + today, today)
        assertEquals(4, lines.size)
        // What was left of the budget when today began.
        assertEquals(budget - before, lines[0].cents)
        // That, shared over the days left (29 on 3 Dec) and rounded down to a whole shilling.
        assertEquals(29, safe.daysLeft)
        assertEquals(lines[0].cents / 29 / 100 * 100, lines[1].cents)
        assertEquals("Shared over 29 days", lines[1].label)
        // Then today's spending comes off, and what is left is exactly the ring's number.
        assertEquals(today, lines[2].cents)
        assertTrue(lines[2].minus)
        assertEquals(lines[1].cents - lines[2].cents, lines[3].cents)
        assertEquals(safe.leftToday, lines[3].cents)
        assertTrue(lines[3].strong)
        assertEquals(1, lines.count { it.strong })
    }

    @Test
    fun anOnTrackSumAddsUpOnScreenToo() {
        var checked = 0
        everyCase { safe, _, _, lines ->
            if (safe.status != SafeToSpend.Status.ON_TRACK) return@everyCase
            checked++
            // The shown figures, rounded as the ring rounds them, follow from one another exactly.
            assertEquals(shown(lines[0]) / safe.daysLeft / 100 * 100, shown(lines[1]))
            assertEquals(shown(lines[1]) - shown(lines[2]), shown(lines[3]))
            assertEquals(Money.whole(safe.leftToday), shown(lines[3]))
        }
        assertTrue("no on-track case was tried", checked > 100)
    }

    @Test
    fun aDayThatWentOverShowsTheShareTheSpendingAndTheGap() {
        var checked = 0
        everyCase { safe, _, today, lines ->
            if (safe.status != SafeToSpend.Status.OVER_TODAY) return@everyCase
            checked++
            assertEquals(4, lines.size)
            assertEquals(safe.allowanceToday, lines[0].cents)
            assertEquals(today, lines[1].cents)
            assertTrue(lines[1].minus)
            assertEquals(-safe.leftToday, lines[2].cents)
            assertTrue(lines[2].strong)
            assertEquals(safe.monthLeft, lines[3].cents)
            // On screen the spending minus the share is the gap, to the shilling.
            assertEquals(shown(lines[1]) - shown(lines[0]), shown(lines[2]))
        }
        assertTrue("no over-today case was tried", checked > 20)
    }

    @Test
    fun aMonthThatWentOverShowsTheBudgetTheSpendingAndTheGap() {
        var checked = 0
        everyCase { safe, monthSpent, _, lines ->
            if (safe.status != SafeToSpend.Status.OVER_MONTH) return@everyCase
            checked++
            assertEquals(3, lines.size)
            assertEquals(safe.monthLeft + monthSpent, lines[0].cents)
            assertEquals(monthSpent, lines[1].cents)
            assertTrue(lines[1].minus)
            assertEquals(-safe.monthLeft, lines[2].cents)
            assertTrue(lines[2].strong)
            // Budgets are whole shillings, so on screen the spending minus the budget is the gap, to the shilling.
            if (lines[0].cents % 100L == 0L) assertEquals(shown(lines[1]) - shown(lines[0]), shown(lines[2]))
        }
        assertTrue("no over-month case was tried", checked > 20)
    }

    @Test
    fun theLastLineOfAnOnTrackSumIsAlwaysWhatTheRingSays() {
        everyCase { safe, _, _, lines ->
            if (safe.status == SafeToSpend.Status.ON_TRACK) assertEquals(safe.leftToday, lines.last().cents)
        }
    }

    @Test
    fun noLineIsEverNegative() {
        everyCase { _, _, _, lines -> for (line in lines) assertTrue("${line.label} is negative", line.cents >= 0L) }
    }

    @Test
    fun theLastDayOfTheMonthSaysDaySingular() {
        assertEquals("Shared over 1 day", WhyAmount.sharedOver(1))
        assertEquals("Shared over 2 days", WhyAmount.sharedOver(2))
        assertEquals("Shared over 31 days", WhyAmount.sharedOver(31))
    }

    @Test
    fun theSumHasAHeading() {
        assertTrue(WhyAmount.TITLE.isNotBlank())
    }
}

class FlipTest {
    @Test
    fun theFrontFacesYouAtZeroAndTheBackAtHalfATurn() {
        assertTrue(Flip.frontShows(Flip.FRONT))
        assertFalse(Flip.backShows(Flip.FRONT))
        assertTrue(Flip.backShows(Flip.BACK))
        assertFalse(Flip.frontShows(Flip.BACK))
    }

    @Test
    fun theTargetFollowsTheChoice() {
        assertEquals(Flip.BACK, Flip.target(true), 0f)
        assertEquals(Flip.FRONT, Flip.target(false), 0f)
    }

    @Test
    fun exactlyOneSideIsEverDrawn() {
        val angles = mutableListOf(
            Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY,
            -720f, -180f, -0.001f, 0f, 89.999f, 90f, 90.001f, 180f, 270f, 360f, 1e9f
        )
        var a = -10f
        while (a <= 190f) {
            angles.add(a)
            a += 0.5f
        }
        for (angle in angles) {
            assertTrue("at $angle neither side or both sides are drawn", Flip.frontShows(angle) != Flip.backShows(angle))
        }
    }

    @Test
    fun turningFromFrontToBackChangesSidesOnceAndAfterTheQuarterTurn() {
        var changes = 0
        var before = Flip.frontShows(Flip.FRONT)
        var angle = 0f
        while (angle <= 180f) {
            val now = Flip.frontShows(angle)
            if (now != before) {
                changes++
                assertTrue("the sides changed over at $angle", angle > 90f)
            }
            before = now
            angle += 0.25f
        }
        assertEquals(1, changes)
    }

    @Test
    fun turningFromBackToFrontChangesSidesOnceToo() {
        var changes = 0
        var before = Flip.frontShows(Flip.BACK)
        var angle = 180f
        while (angle >= 0f) {
            val now = Flip.frontShows(angle)
            if (now != before) changes++
            before = now
            angle -= 0.25f
        }
        assertEquals(1, changes)
    }

    @Test
    fun anAngleThatIsNotANumberLeavesTheFrontInPlace() {
        assertTrue(Flip.frontShows(Float.NaN))
        assertFalse(Flip.backShows(Float.NaN))
    }
}
