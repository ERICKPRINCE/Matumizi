@file:OptIn(ExperimentalMaterial3Api::class)

package app.matumizi.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.matumizi.DayGroup
import app.matumizi.HomeState
import app.matumizi.MainViewModel
import app.matumizi.PermState
import app.matumizi.core.Arrivals
import app.matumizi.core.DayIndex
import app.matumizi.core.DayKeys
import app.matumizi.core.DayMilestone
import app.matumizi.core.Entrance
import app.matumizi.core.Flip
import app.matumizi.core.Kind
import app.matumizi.core.Money
import app.matumizi.core.Period
import app.matumizi.core.Pull
import app.matumizi.core.RingCollapse
import app.matumizi.core.RowBounds
import app.matumizi.core.SafeToSpend
import app.matumizi.core.Scrub
import app.matumizi.core.ScrollSpy
import app.matumizi.core.WhyAmount
import app.matumizi.data.TxEntity
import app.matumizi.data.needsReason
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** The key of the ring's place in the list, which the pinned bar watches to know how far the ring has gone. */
private const val RING_KEY = "ring"

/** How far the list follows a pull at most, before it stops giving way. */
private val PULL_TRAVEL = 72.dp

/** The gap between the list's edges and its rows, which the editor needs to know to grow out of a row exactly. */
private val LIST_SIDE_PADDING = 16.dp

/** The big ring's outer size and how thick it is. The glow and the wavy ring are drawn to match them. */
private val RING_SIZE = 208.dp
private val RING_STROKE = 14.dp

/**
 * How wide the band the ring turns in can be. The ring sits in the middle of it, and the card with the sum on the
 * ring's back fills all of it, so on a wide screen it stops here instead of stretching the whole way.
 */
private val RING_BAND_MAX_WIDTH = 360.dp

/** How far the glow's light spreads past the ring's edge. */
private val RING_GLOW_REACH = 22.dp

/** Holds where the list is on screen. Nothing reads it while composing, so a plain holder is enough. */
private class ListPlace {
    var coordinates: LayoutCoordinates? = null
}

/**
 * One thing in Home's list, in the order it appears. Listing them first, instead of declaring items as the list is
 * drawn, lets the screen know where each one sits, so a tap on a day of the week can scroll to that day's heading.
 */
private sealed interface Entry {
    val key: Any

    object Setup : Entry { override val key: Any = "setup" }
    object Ring : Entry { override val key: Any = RING_KEY }
    object Status : Entry { override val key: Any = "status" }
    object Week : Entry { override val key: Any = "week" }
    object Controls : Entry { override val key: Any = "controls" }
    object Missing : Entry { override val key: Any = "missing" }
    object Backup : Entry { override val key: Any = "backup" }
    object Filter : Entry { override val key: Any = "filter" }
    object Search : Entry { override val key: Any = "search" }
    object Results : Entry { override val key: Any = "results" }
    object Empty : Entry { override val key: Any = "empty" }

    /** The heading that starts a day. */
    class Heading(val group: DayGroup) : Entry { override val key: Any = DayKeys.header(group.date) }

    /** One payment. Its key is its id, so a row keeps its identity as the list around it changes. */
    class Payment(val tx: TxEntity) : Entry { override val key: Any = tx.id }
}

private fun buildEntries(state: HomeState, permissionsReady: Boolean, onlyMissing: Boolean): List<Entry> = buildList {
    if (!permissionsReady) add(Entry.Setup)
    add(Entry.Ring)
    add(Entry.Status)
    add(Entry.Week)
    add(Entry.Controls)
    if (state.missing > 0 && !onlyMissing) add(Entry.Missing)
    if (state.backupDue && !onlyMissing && !state.searching) add(Entry.Backup)
    if (onlyMissing) add(Entry.Filter)
    if (state.totalRows > 0) add(Entry.Search)
    if (state.searching && state.groups.isNotEmpty()) add(Entry.Results)
    if (state.loaded && state.groups.isEmpty()) add(Entry.Empty)
    for (group in state.groups) {
        add(Entry.Heading(group))
        for (tx in group.items) add(Entry.Payment(tx))
    }
}

/** How full the ring's arc is: what is left of today's share, or all of it in the warning colour once over. */
private fun ringTarget(safe: SafeToSpend.Result?): Float = when {
    safe == null -> 0f
    safe.status == SafeToSpend.Status.OVER_TODAY || safe.status == SafeToSpend.Status.OVER_MONTH -> 1f
    safe.status == SafeToSpend.Status.NO_BUDGET -> 0f
    else -> safe.fractionLeft
}

@Composable
fun HomeScreen(
    vm: MainViewModel,
    onAskPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onBackup: () -> Unit,
    origins: EditorOrigins,
    modifier: Modifier = Modifier
) {
    val state by vm.home.collectAsStateWithLifecycle()
    val period by vm.period.collectAsStateWithLifecycle()
    val onlyMissing by vm.onlyMissing.collectAsStateWithLifecycle()
    val perms by vm.perms.collectAsStateWithLifecycle()
    // The typed text lives here so typing is never held up; the view model gets it a moment after you pause.
    var searchText by remember { mutableStateOf(vm.query.value) }
    LaunchedEffect(searchText) {
        delay(200)
        vm.setQuery(searchText)
    }

    val looking by vm.looking.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val pullState = rememberPullToRefreshState()
    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current
    val dockPx = remember(density) { with(density) { HomeDock.Height.roundToPx() } }

    val entries = remember(state, perms.ready, onlyMissing) { buildEntries(state, perms.ready, onlyMissing) }
    val ringIndex = entries.indexOfFirst { it.key == RING_KEY }

    // How far the big ring has scrolled away under the pinned bar, from 0 to 1. It changes with every frame of a
    // scroll, so nothing below reads it while composing: only draw blocks do, and a scroll recomposes nothing.
    val collapse = remember(listState, dockPx, ringIndex) {
        derivedStateOf {
            val info = listState.layoutInfo
            val shown = info.visibleItemsInfo
            val ring = shown.firstOrNull { it.key == RING_KEY }
            RingCollapse.progress(
                ringTop = ring?.offset,
                ringHeight = ring?.size ?: 0,
                // Item positions are counted from the start of the content, which sits below the list's padding
                // (viewportStartOffset is minus that padding), so the bar's lower edge is this far down.
                edge = info.viewportStartOffset + dockPx,
                scrolledPast = (shown.firstOrNull()?.index ?: 0) > ringIndex
            )
        }
    }
    val barSpoken by remember(collapse) { derivedStateOf { RingCollapse.barSpoken(collapse.value) } }

    // Which day the list is showing under the pinned bar. It changes only when a day heading passes the bar.
    val dayIndex = remember(state.groups) { DayIndex(state.groups.map { g -> g.date to g.items.map { it.id } }) }
    val currentDay = remember(listState, dockPx, dayIndex) {
        derivedStateOf {
            val info = listState.layoutInfo
            val seen = info.visibleItemsInfo.map { ScrollSpy.Visible(it.key, it.offset) }
            ScrollSpy.dayAt(seen, info.viewportStartOffset + dockPx, dayIndex::dayOf)
        }
    }

    // One animated value for the ring's arc, shared by the big ring and the small one in the pinned bar.
    val ringFraction = animateFloatAsState(
        targetValue = ringTarget(state.safe),
        animationSpec = Motion.soft(),
        label = "ring"
    )

    // The bars of the week grow up from nothing, one after another, the first time Home shows in an app session.
    val entrance = remember { !Motion.firstOpenPlayed }
    LaunchedEffect(state.loaded) {
        if (state.loaded) Motion.firstOpenPlayed = true
    }
    val weekMotion = rememberWeekMotion(state, entrance = entrance && !reducedMotion)

    // On that same first open everything else on Home settles in too, from the top down, on one clock that runs for
    // about half a second. Until it is over each piece of the list is drawn through the clock; after it, pieces move
    // and fade by themselves as the list changes (see the items below).
    val entranceClock = rememberEntranceClock(
        enabled = entrance && !reducedMotion,
        ready = state.loaded,
        listState = listState
    )
    val entranceActive by remember(entranceClock) {
        derivedStateOf { entranceClock.value < Entrance.TOTAL_MS.toFloat() }
    }

    // A small tap in the hand the moment the pull is long enough that letting go will look for payments.
    val lookingNow by rememberUpdatedState(looking)
    LaunchedEffect(pullState) {
        snapshotFlow { Pull.armed(pullState.distanceFraction) }.collect { armed ->
            if (armed && !lookingNow) haptics.pullArmed()
        }
    }

    // A payment that arrives while Home is open: its row drops in with a tint that fades, and the hand feels one
    // light tap (a clearer one if it carried today's spending over three quarters of today's share, a firm one for
    // all of it).
    var arrived by remember { mutableStateOf(emptySet<Long>()) }
    var knownIds by remember { mutableStateOf<Set<Long>?>(null) }
    var lastTodaySpent by remember { mutableStateOf<Long?>(null) }
    // Only a payment that is both new to the list and from the last couple of minutes counts (see [Arrivals]), so
    // opening the app, switching period or restoring a backup never looks like something arriving.
    LaunchedEffect(state.groups) {
        if (!state.loaded) return@LaunchedEffect
        val rows = state.groups.flatMap { group -> group.items.map { Arrivals.Row(it.id, it.time) } }
        val fresh = Arrivals.fresh(knownIds, rows, System.currentTimeMillis())
        knownIds = Arrivals.ids(rows)
        val spentBefore = lastTodaySpent
        lastTodaySpent = state.todaySpent
        if (fresh.isEmpty()) return@LaunchedEffect
        val level = if (spentBefore == null) {
            DayMilestone.Level.NONE
        } else {
            DayMilestone.crossed(state.safe?.allowanceToday ?: 0L, spentBefore, state.todaySpent)
        }
        if (level == DayMilestone.Level.NONE) haptics.arrival() else haptics.milestone(level)
        arrived = arrived + fresh
        // Cleared by the screen's own scope, so a change to the list in the meantime cannot leave a row tinted.
        scope.launch {
            delay(Motion.HIGHLIGHT_MS)
            arrived = arrived - fresh.toSet()
        }
    }

    // A tap or a drag on the week: scroll the list so that day's heading sits just under the pinned bar.
    val pickDay: (LocalDate) -> Unit = { day ->
        val index = entries.indexOfFirst { it.key == DayKeys.header(day) }
        if (index >= 0) {
            haptics.segment()
            scope.launch {
                val line = listState.layoutInfo.viewportStartOffset + dockPx
                listState.animateScrollToItem(index, Scrub.landingOffset(0, line))
            }
        }
    }

    // Where each payment's row is on screen, asked for only when the editor opens or closes, so it can grow out of
    // the row that was tapped and shrink back onto it.
    val listPlace = remember { ListPlace() }
    val sidePaddingPx = remember(density) { with(density) { LIST_SIDE_PADDING.toPx() } }
    DisposableEffect(origins, listState, dockPx, sidePaddingPx) {
        origins.rowBounds = rowBounds@{ id ->
            val place = listPlace.coordinates
            val info = listState.layoutInfo
            val row = info.visibleItemsInfo.firstOrNull { it.key == id }
            if (place == null || !place.isAttached || row == null) return@rowBounds null
            val at = place.positionInRoot()
            RowBounds.of(
                listLeft = at.x,
                listTop = at.y,
                listWidth = place.size.width.toFloat(),
                listHeight = place.size.height.toFloat(),
                sidePadding = sidePaddingPx,
                hiddenTop = dockPx.toFloat(),
                itemOffset = row.offset,
                itemSize = row.size,
                viewportStartOffset = info.viewportStartOffset
            )
        }
        onDispose { origins.rowBounds = null }
    }

    // Rows blur as they slide up under the pinned bar (Android 13 and later). Only once the list has moved at all: at
    // the top nothing is under the bar, so the list is drawn plainly, without the extra pass.
    val scrolledUnder by remember(listState) { derivedStateOf { listState.canScrollBackward } }

    PullToRefreshBox(
        isRefreshing = looking,
        onRefresh = {
            haptics.pullReleased()
            vm.pullToCatchUp()
        },
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .onGloballyPositioned { listPlace.coordinates = it },
        state = pullState,
        // The pull has no spinner of its own: the list follows the finger, a hint appears in the gap, and the ring
        // itself shows that it is looking.
        indicator = {
            PullHint(
                fraction = { pullState.distanceFraction },
                looking = looking,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (Frost.supported && scrolledUnder) {
                        Modifier.blurredAboveLine(clearFrom = HomeDock.Height + 4.dp, maxRadius = Frost.MAX_BLUR)
                    } else {
                        Modifier
                    }
                )
                .graphicsLayer {
                    // The whole list gives way to the pull like a rubber band, and stays part-way down while looking.
                    translationY = Pull.stretch(pullState.distanceFraction) * PULL_TRAVEL.toPx()
                },
            contentPadding = PaddingValues(
                start = LIST_SIDE_PADDING,
                top = HomeDock.Height + 4.dp,
                end = LIST_SIDE_PADDING,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(entries, key = { _, entry -> entry.key }, contentType = { _, entry -> entry::class }) { index, entry ->
                // Every piece of the list has one wrapper, which is what moves. During the first-open entrance that is
                // the clock's fade and rise, with its turn set by how far down the piece is. Afterwards it is the
                // list's own movement: a banner that appears or goes makes room by sliding what is around it, and a
                // new payment drops in, instead of everything jumping.
                val motion = if (entranceActive) {
                    Modifier.entering(entranceClock, Entrance.turn(index, ringIndex))
                } else {
                    Modifier.animateItem()
                }
                Box(motion) {
                    when (entry) {
                        Entry.Setup -> SetupCard(perms, onAskPermissions)
                        Entry.Ring -> SafeRing(
                            state = state,
                            fraction = ringFraction,
                            collapse = collapse,
                            spokenHere = !barSpoken,
                            looking = looking,
                            onLook = vm::pullToCatchUp
                        )
                        Entry.Status -> StatusPill(state, onOpenSettings)
                        Entry.Week -> WeekCard(state, weekMotion, currentDay, dayIndex.days, pickDay)
                        Entry.Controls -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            PeriodChips(period, vm::setPeriod)
                            Text(
                                periodLine(state, period),
                                modifier = Modifier.padding(horizontal = 4.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Entry.Missing -> MissingBanner(state.missing) { vm.toggleMissingOnly() }
                        Entry.Backup -> BackupBanner(onBackup = onBackup, onLater = vm::snoozeBackupNudge)
                        Entry.Filter -> FilterChip(
                            selected = true,
                            onClick = { vm.toggleMissingOnly() },
                            label = { Text("Showing only payments that need a reason") }
                        )
                        Entry.Search -> SearchBox(searchText) { searchText = it }
                        Entry.Results -> ResultsLine(state.matchCount, state.matchSpent)
                        Entry.Empty -> EmptyState(onlyMissing, state.totalRows == 0, state.searching)
                        is Entry.Heading -> DayHeader(entry.group)
                        is Entry.Payment -> TxRow(
                            tx = entry.tx,
                            // The tint is there to catch the eye, and it fades; with "Remove animations" it is left out.
                            highlighted = entry.tx.id in arrived && !reducedMotion,
                            onClick = { vm.openEditor(entry.tx.id) }
                        )
                    }
                }
            }
        }
        HomeDock(
            state = state,
            collapse = collapse,
            ringFraction = ringFraction,
            barSpoken = barSpoken,
            litDay = currentDay,
            weekMotion = weekMotion,
            listedDays = dayIndex.days,
            onPickDay = pickDay,
            onLook = vm::pullToCatchUp,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

/**
 * Whole shillings with thousands separators and no "Ksh", for the numbers in the ring and on its back. Money still to
 * spend rounds down and money already spent or overspent rounds up, so the ring never flatters you.
 */
internal fun shillings(cents: Long, roundUp: Boolean = false): String =
    Money.format(Money.whole(cents, roundUp)).removePrefix("Ksh ")

/** The three lines inside the ring: a small label, the big amount, and a note under it. */
private fun ringText(state: HomeState, safe: SafeToSpend.Result): Triple<String, String, String> =
    when (safe.status) {
        SafeToSpend.Status.ON_TRACK -> Triple(
            "SAFE TO SPEND",
            shillings(safe.leftToday),
            "of " + shillings(safe.allowanceToday) + " · " + shillings(state.todaySpent, roundUp = true) + " spent"
        )
        SafeToSpend.Status.OVER_TODAY -> Triple(
            "OVER TODAY BY",
            shillings(-safe.leftToday, roundUp = true),
            "today's share was " + shillings(safe.allowanceToday)
        )
        SafeToSpend.Status.OVER_MONTH -> Triple(
            "OVER BUDGET BY",
            shillings(-safe.monthLeft, roundUp = true),
            "for this month"
        )
        SafeToSpend.Status.NO_BUDGET -> Triple(
            "SPENT TODAY",
            shillings(state.todaySpent, roundUp = true),
            "No monthly budget set"
        )
    }

/**
 * The words that appear in the gap a pull opens above the ring: what pulling does, then that letting go will look,
 * then that it is looking. They fade in once the gap is big enough to hold them.
 *
 * @param fraction how far the pull has gone, where 1 is far enough to look; only read while drawing
 */
@Composable
private fun PullHint(fraction: () -> Float, looking: Boolean, modifier: Modifier = Modifier) {
    val hint by remember(looking) { derivedStateOf { Pull.hint(fraction(), looking) } }
    Text(
        Pull.text(hint),
        modifier = modifier
            .padding(top = HomeDock.Height + 8.dp)
            .graphicsLayer {
                alpha = if (looking) 1f else RingCollapse.smoothStep(0.33f, 0.5f, Pull.stretch(fraction()))
            },
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** A short pale arc that circles the ring for as long as the app is looking for missed payments. */
@Composable
private fun RingSweep(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "look")
    val angle = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(1_100, easing = LinearEasing)),
        label = "sweep"
    )
    Canvas(modifier) {
        val stroke = 14.dp.toPx()
        drawArc(
            color = color,
            startAngle = -90f + angle.value,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = Size(size.width - stroke, size.height - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

/**
 * What is safe to spend today, as one number inside a ring that shows how much of today's share is left.
 * When today or the month is over, the ring fills completely in the warning colour and the words say so,
 * so the meaning never rests on colour alone.
 *
 * Tapping the ring turns it over, about its vertical middle, to a card with the sum behind the number, and tapping
 * again turns it back. Which side is drawn, and the angle itself, are only read while drawing, so the turn recomposes
 * nothing. The card has the same height as the ring, so nothing around it moves.
 *
 * As the list scrolls the ring shrinks and fades while the pinned bar takes over, so it is drawn through
 * [collapse], which is only ever read inside the layer block below.
 *
 * @param fraction how full the arc is, animated; read only while drawing
 * @param spokenHere false once the pinned bar has taken over, so the same amount is not read out twice
 * @param looking true while a pull is reading the inbox; the ring then shows a pale arc circling it
 * @param onLook what a screen reader's "Look for new payments" action does, for anyone who cannot pull
 */
@Composable
private fun SafeRing(
    state: HomeState,
    fraction: State<Float>,
    collapse: State<Float>,
    spokenHere: Boolean,
    looking: Boolean,
    onLook: () -> Unit
) {
    val safe = state.safe ?: return
    val over = safe.status == SafeToSpend.Status.OVER_TODAY || safe.status == SafeToSpend.Status.OVER_MONTH
    val track = MaterialTheme.colorScheme.surfaceVariant
    val arc = if (over) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val (label, amount, note) = ringText(state, safe)
    // Over today's share the ring turns wavy for a few seconds and then stands still. Under "Remove animations" it
    // stays a plain ring.
    val wavy = over && !LocalReducedMotion.current
    val waveClock = rememberWaveClock(active = wavy, day = state.today)

    // The sum behind the number. With no monthly budget there is none, so there is nothing to turn the ring over to.
    val why = remember(safe, state.monthSpent, state.todaySpent) {
        WhyAmount.lines(safe, state.monthSpent, state.todaySpent)
    }
    var showingWhy by remember { mutableStateOf(false) }
    // If the budget goes while the card is showing, the ring turns back by itself.
    LaunchedEffect(why.isEmpty()) {
        if (why.isEmpty()) showingWhy = false
    }
    val flip = rememberFlip(showingWhy)
    val haptics = rememberHaptics()
    val noRipple = remember { MutableInteractionSource() }

    Box(
        Modifier
            .fillMaxWidth()
            // The glow spreads about 22 dp past the ring's edge. Extra room above lets it fade out before it reaches the
            // pinned bar, which would otherwise cut it off in a hard line.
            .padding(top = 14.dp, bottom = 4.dp)
            .graphicsLayer {
                // The ring tucks upwards into the pinned bar: smaller, fading out as the bar fades in.
                val progress = collapse.value
                val scale = RingCollapse.ringScale(progress)
                scaleX = scale
                scaleY = scale
                alpha = RingCollapse.ringAlpha(progress)
                transformOrigin = TransformOrigin(0.5f, 0f)
                // The glow spreads past the ring's own box. Fading each part on its own, instead of through an
                // off-screen copy that is cut off at the box, lets the glow fade with the ring instead of being clipped.
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
        contentAlignment = Alignment.Center
    ) {
        // The band the ring turns in: the one thing here that rotates. Its two sides take turns being drawn, and the
        // band is also what is tapped and what a screen reader reads, so both sides share one set of semantics.
        Box(
            modifier = Modifier
                .widthIn(max = RING_BAND_MAX_WIDTH)
                .fillMaxWidth()
                .height(RING_SIZE)
                .graphicsLayer { rotationY = flip.value }
                .then(
                    // A tap needs a sum to turn over to, and the ring to be the thing being read out (see spokenHere).
                    if (why.isNotEmpty() && spokenHere) {
                        Modifier.clickable(
                            interactionSource = noRipple,
                            indication = null,
                            onClickLabel = if (showingWhy) "Show the ring again" else "Show how this adds up",
                            role = Role.Button,
                            onClick = {
                                showingWhy = !showingWhy
                                haptics.flip(toBack = showingWhy)
                            }
                        )
                    } else {
                        Modifier
                    }
                )
                // This comes after the tap, not before it, so that the tap is kept along with what is read out.
                .clearAndSetSemantics {
                    if (spokenHere) {
                        contentDescription = if (showingWhy) whySpoken(why) else "$label Ksh $amount. $note"
                        customActions = listOf(CustomAccessibilityAction("Look for new payments") { onLook(); true })
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // The front: the ring and what it says. It is drawn until the turn passes the edge-on moment.
            Box(
                modifier = Modifier
                    .size(RING_SIZE)
                    .graphicsLayer { alpha = if (Flip.frontShows(flip.value)) 1f else 0f },
                contentAlignment = Alignment.Center
            ) {
                RingGlow(
                    fraction = fraction,
                    color = arc,
                    ringSize = RING_SIZE,
                    stroke = RING_STROKE,
                    reach = RING_GLOW_REACH
                )
                if (wavy) {
                    WavyRing(
                        fraction = fraction,
                        clock = waveClock,
                        arc = arc,
                        track = track,
                        ringSize = RING_SIZE,
                        stroke = RING_STROKE
                    )
                } else {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRing(track = track, arc = arc, fraction = fraction.value, stroke = RING_STROKE.toPx())
                    }
                }
                // Under "Remove animations" the hint words alone say that it is looking.
                if (looking && !LocalReducedMotion.current) {
                    RingSweep(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f), Modifier.fillMaxSize())
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "Ksh",
                            modifier = Modifier.padding(end = 4.dp, bottom = 6.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        RollingText(
                            text = amount,
                            value = amount.filter { it.isDigit() }.toLongOrNull() ?: 0L,
                            style = MaterialTheme.typography.displaySmall.merge(TabularFigures),
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        note,
                        modifier = Modifier.widthIn(max = 150.dp),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // The back: the sum, set down on a card that fills the band. It starts turned half a turn, so that when the
            // band has turned that far the card faces the right way round; it is drawn only once the turn has passed
            // the edge-on moment.
            if (why.isNotEmpty()) {
                WhyFace(
                    lines = why,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationY = Flip.BACK
                            alpha = if (Flip.backShows(flip.value)) 1f else 0f
                        }
                )
            }
        }
    }
}

/** One line under the ring saying whether today is on track, and what to do about it if it is not. */
@Composable
private fun StatusPill(state: HomeState, onOpenSettings: () -> Unit) {
    val safe = state.safe ?: return
    val scheme = MaterialTheme.colorScheme
    val noBudget = safe.status == SafeToSpend.Status.NO_BUDGET
    val good = safe.status == SafeToSpend.Status.ON_TRACK && safe.allowanceToday > 0L
    val text = when (safe.status) {
        SafeToSpend.Status.NO_BUDGET -> "Set a monthly budget to see what is safe to spend"
        SafeToSpend.Status.ON_TRACK ->
            if (safe.allowanceToday > 0L) {
                "On track: " + Money.format(safe.allowanceToday) + " a day reaches the end of the month"
            } else {
                "This month's budget is used up"
            }
        SafeToSpend.Status.OVER_TODAY ->
            "Over today's share. " + Money.format(safe.perDayAfterToday) +
                " a day from tomorrow keeps you inside the month"
        SafeToSpend.Status.OVER_MONTH -> "Budget used up: " + Money.format(state.monthSpent) + " spent this month"
    }
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!noBudget) {
                Icon(
                    imageVector = if (good) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = if (good) scheme.primary else scheme.tertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (noBudget) {
                Text("Set", color = scheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
    val shape = RoundedCornerShape(24.dp)
    if (noBudget) {
        Surface(
            onClick = onOpenSettings,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = shape,
            color = scheme.surfaceContainer
        ) { content() }
    } else {
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = shape,
            color = scheme.surfaceContainer
        ) { content() }
    }
}

internal fun monthLine(state: HomeState): String {
    val safe = state.safe
    return when {
        safe == null || safe.status == SafeToSpend.Status.NO_BUDGET -> Money.format(state.monthSpent) + " this month"
        safe.monthLeft >= 0L -> Money.format(safe.monthLeft) + " left this month"
        else -> Money.format(-safe.monthLeft) + " over this month"
    }
}

/** What the chosen period came to, in one line under the period chips. */
private fun periodLine(state: HomeState, period: Period): String {
    if (state.count == 0 && state.spent == 0L && state.moneyIn == 0L) return "Nothing spent in this period"
    val parts = mutableListOf(Money.format(state.spent) + " spent")
    parts.add(if (state.count == 1) "1 payment" else state.count.toString() + " payments")
    if (period != Period.TODAY && state.perDay > 0L) parts.add(Money.format(state.perDay) + " a day")
    if (state.moneyIn > 0L) parts.add(Money.format(state.moneyIn) + " in")
    return parts.joinToString(" · ")
}

@Composable
private fun SetupCard(perms: PermState, onAllow: () -> Unit) {
    val missing = buildList {
        if (!perms.sms) add("read your M-Pesa texts")
        if (!perms.notifications) add("show the reason pop-up")
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Turn on real-time tracking", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "Allow Matumizi to " + missing.joinToString(" and ") +
                    ", so it can ask what each payment was for the moment it happens.",
                style = MaterialTheme.typography.bodyMedium
            )
            Button(onClick = onAllow) { Text("Allow access") }
        }
    }
}

@Composable
private fun MissingBanner(count: Int, onShow: () -> Unit) {
    Card(
        onClick = onShow,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (count == 1) "1 payment needs a reason" else "$count payments need a reason",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Text("Show", color = MaterialTheme.colorScheme.onTertiaryContainer, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Suggests a backup once there are enough typed reasons to be worth losing and there is no recent backup.
 * "Not now" hides it for a week; it comes back by itself only while the backup is missing or old.
 */
@Composable
private fun BackupBanner(onBackup: () -> Unit, onLater: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSecondaryContainer
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Keep your reasons safe",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = ink
            )
            Text(
                "They live only on this phone. A backup file brings them back if it is lost, reset or replaced.",
                style = MaterialTheme.typography.bodyMedium,
                color = ink
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onLater) { Text("Not now", color = ink) }
                Button(onClick = onBackup) { Text("Back up") }
            }
        }
    }
}

/** Finds payments by payee, reason, category, receipt code or amount, within the chosen period. */
@Composable
private fun SearchBox(text: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = text,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Search payments") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (text.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() })
    )
}

/** How many payments the search found and what they came to. */
@Composable
private fun ResultsLine(count: Int, spent: Long) {
    Text(
        text = (if (count == 1) "1 result" else "$count results") + " · " + Money.format(spent) + " spent",
        modifier = Modifier.padding(horizontal = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun EmptyState(onlyMissing: Boolean, noPaymentsAtAll: Boolean, searching: Boolean) {
    val text = when {
        searching -> "Nothing matches your search in this period. Try All time."
        onlyMissing -> "All caught up. Every payment in this period has a reason."
        noPaymentsAtAll ->
            "Nothing here yet. Each M-Pesa payment will appear as its message arrives. " +
                "To bring in older ones, open Settings and use Import."
        else -> "No payments in this period."
    }
    Text(
        text,
        modifier = Modifier.padding(vertical = 24.dp, horizontal = 4.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * The day's name and what it came to, as one heading: a screen reader reads them together ("Today, Ksh 1,200") and can
 * jump from one day to the next by heading instead of passing every payment.
 */
@Composable
private fun DayHeader(group: DayGroup, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, start = 4.dp, end = 4.dp)
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(group.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (group.spent != 0L) {
            Text(
                Money.format(group.spent),
                style = MaterialTheme.typography.labelLarge.merge(TabularFigures),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * One payment. A payment that has just arrived is tinted, and the tint fades away over the next moments.
 *
 * @param highlighted true for the first couple of seconds after the payment arrived while Home was open
 */
@Composable
private fun TxRow(tx: TxEntity, highlighted: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val kind = Kind.fromName(tx.kind)
    val incoming = tx.direction > 0
    val needs = tx.needsReason()
    val hasReason = tx.reason.isNotBlank()
    val payee = tx.counterparty.ifBlank { kind.label }
    val title = if (hasReason) tx.reason else payee
    val time = Fmt.clock(tx.time)
    val subtitle = when {
        incoming -> kind.label + " · " + time
        needs -> "Add a reason ›"
        !tx.counted -> "Not counted · $time"
        hasReason -> "$payee · $time"
        else -> time
    }
    val amountColor = when {
        incoming -> MaterialTheme.colorScheme.primary
        !tx.counted -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }

    // Quick to appear, slow to fade. Read only while drawing, so the fade does not recompose the row.
    val tint = animateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        animationSpec = tween(durationMillis = if (highlighted) 160 else 900),
        label = "arrival"
    )
    val tintColor = MaterialTheme.colorScheme.primaryContainer

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .drawBehind { drawRect(color = tintColor, alpha = tint.value * 0.7f) }
            .clickable(onClickLabel = if (needs) "Add a reason" else "Edit payment", onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (needs) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (needs) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = (if (incoming) "+" else "") + Money.format(tx.amountCents),
                style = MaterialTheme.typography.bodyLarge.merge(TabularFigures),
                fontWeight = FontWeight.Bold,
                color = amountColor
            )
            if (!incoming && tx.feeCents > 0L) {
                Text(
                    "+ " + Money.format(tx.feeCents) + " fee",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
