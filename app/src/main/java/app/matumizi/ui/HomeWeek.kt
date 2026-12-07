package app.matumizi.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.matumizi.HomeState
import app.matumizi.core.Money
import app.matumizi.core.Scrub
import app.matumizi.core.Stagger
import app.matumizi.core.Words
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt
import java.time.format.TextStyle as DayStyle

/** How bright a bar is while the list is showing a different day. */
private const val DIMMED = 0.4f

/** The last seven days of spending, oldest first, so the newest (today) is last. */
internal fun weekOf(state: HomeState): List<Pair<LocalDate, Long>> = state.days.takeLast(7)

/** What a full-height bar stands for: the biggest day, or the plan if that is bigger, and never zero. */
private fun weekBiggest(week: List<Pair<LocalDate, Long>>, plan: Long): Long =
    maxOf(week.maxOfOrNull { it.second } ?: 0L, plan, 1L)

private fun barFraction(cents: Long, biggest: Long): Float =
    (cents.coerceAtLeast(0L).toFloat() / biggest.toFloat()).coerceIn(0f, 1f)

/** A bar's height in pixels: its animated share of the full height, with a thin sliver for any day with spending. */
private fun barHeight(cents: Long, rise: Float, maxPx: Float, minPx: Float): Float =
    if (cents <= 0L) 0f else maxOf(maxPx * rise, minPx)

/**
 * What moves in the week's bars, shared by the big card and the small strip in the pinned bar so the two always
 * agree. Both numbers are read only inside draw and layout blocks, so a spring settling never recomposes anything.
 *
 * @param rise how tall each bar is right now, as a share of the full height; it springs to a new value when
 *   the spending behind it changes, and on the first open it grows up from nothing, one bar after another
 * @param planLine where the dashed plan line sits, as a share of the full height
 */
class WeekMotion(val rise: List<State<Float>>, val planLine: State<Float>)

@Composable
fun rememberWeekMotion(state: HomeState, entrance: Boolean): WeekMotion {
    val week = weekOf(state)
    val plan = state.planPerDay
    val biggest = weekBiggest(week, plan)
    val rise = week.mapIndexed { index, (_, cents) ->
        // On the first open each bar waits for its turn at 0, then springs up to its height. The turns start once the
        // payments have been read, at the same moment as the rest of Home's entrance, so the bars do not begin to rise
        // behind a card that has not yet appeared.
        var armed by remember { mutableStateOf(!entrance) }
        if (!armed && state.loaded) {
            LaunchedEffect(Unit) {
                delay(Stagger.delayMs(index, week.size, Motion.FIRST_OPEN_TOTAL_MS, Motion.FIRST_OPEN_ITEM_MS).toLong())
                armed = true
            }
        }
        animateFloatAsState(
            targetValue = if (armed) barFraction(cents, biggest) else 0f,
            animationSpec = Motion.lively(),
            label = "bar"
        )
    }
    val planLine = animateFloatAsState(
        targetValue = if (plan > 0L) plan.toFloat() / biggest.toFloat() else 0f,
        animationSpec = Motion.lively(),
        label = "plan"
    )
    return WeekMotion(rise, planLine)
}

/**
 * How bright each bar is: full for the day the list is showing, dimmer for the rest. When the list is showing no
 * day yet, or a day older than this week (there is no bar for it), nothing is dimmed.
 */
@Composable
private fun rememberShades(week: List<Pair<LocalDate, Long>>, lit: LocalDate?): List<State<Float>> {
    val dimOthers = lit != null && week.any { it.first == lit }
    return week.map { (date, _) ->
        animateFloatAsState(
            targetValue = if (!dimOthers || lit == date) 1f else DIMMED,
            animationSpec = tween(Motion.QUICK_MS),
            label = "shade"
        )
    }
}

/**
 * Lets a finger drag across a row of seven days to jump the list to each day it passes over, with a light tap
 * for every new day. A plain tap on a day jumps there too. Only a horizontal drag is taken, so a vertical swipe
 * still scrolls the list. A day with nothing to show (no payments, or outside the chosen period) is skipped.
 */
@Composable
private fun Modifier.weekScrub(
    days: List<LocalDate>,
    listed: Set<LocalDate>,
    enabled: Boolean,
    onDay: (LocalDate) -> Unit
): Modifier {
    val latest = rememberUpdatedState(onDay)
    if (!enabled) return this
    return this
        .pointerInput(days, listed) {
            detectTapGestures { offset ->
                val column = Scrub.columnAt(offset.x, size.width.toFloat(), days.size)
                val target = Scrub.targetDay(days, column, listed)
                if (target != null) latest.value(target)
            }
        }
        .pointerInput(days, listed) {
            var last: LocalDate? = null
            fun follow(x: Float) {
                val column = Scrub.columnAt(x, size.width.toFloat(), days.size)
                val target = Scrub.targetDay(days, column, listed)
                if (target != null && Scrub.tickDue(last, target)) {
                    last = target
                    latest.value(target)
                }
            }
            detectHorizontalDragGestures(
                onDragStart = { offset -> follow(offset.x) },
                onDragEnd = { last = null },
                onDragCancel = { last = null },
                onHorizontalDrag = { change, _ ->
                    change.consume()
                    follow(change.position.x)
                }
            )
        }
}

/**
 * One bar: rounded at the top and flat at the bottom. It is drawn as a rounded bar that reaches a little below
 * the baseline, and the canvas it is drawn on cuts it off there, which squares off the bottom.
 */
private fun DrawScope.drawBar(
    color: Color,
    alpha: Float,
    centerX: Float,
    baseline: Float,
    width: Float,
    height: Float,
    corner: Float
) {
    if (height <= 0f) return
    drawRoundRect(
        color = color,
        topLeft = Offset(centerX - width / 2f, baseline - height),
        size = Size(width, height + corner),
        cornerRadius = CornerRadius(corner),
        alpha = alpha
    )
}

/** Every bar of the week, sitting on the bottom edge of whatever it is drawn on. */
private fun DrawScope.drawWeekBars(
    week: List<Pair<LocalDate, Long>>,
    plan: Long,
    motion: WeekMotion,
    shade: List<State<Float>>,
    normal: Color,
    over: Color,
    gap: Float,
    barWidth: Float,
    maxPx: Float,
    minPx: Float,
    corner: Float
) {
    val columnWidth = (size.width - gap * (week.size - 1)) / week.size
    week.forEachIndexed { i, (_, cents) ->
        drawBar(
            color = if (plan > 0L && cents > plan) over else normal,
            alpha = shade[i].value,
            centerX = i * (columnWidth + gap) + columnWidth / 2f,
            baseline = size.height,
            width = barWidth,
            height = barHeight(cents, motion.rise[i].value, maxPx, minPx),
            corner = corner
        )
    }
}

/**
 * The last seven days as bars against the daily plan (the budget spread over the month). Days over the plan
 * get bold figures as well as the warning colour. A screen reader gets the same facts as one sentence.
 *
 * The bar for the day the list is showing stays bright while the others dim, and dragging a finger across the
 * bars jumps the list to those days.
 */
@Composable
fun WeekCard(
    state: HomeState,
    motion: WeekMotion,
    litDay: State<LocalDate?>,
    listed: Set<LocalDate>,
    onPickDay: (LocalDate) -> Unit
) {
    val week = weekOf(state)
    if (week.isEmpty()) return
    val plan = state.planPerDay
    val scheme = MaterialTheme.colorScheme
    val barMax = 64.dp
    val lineColor = scheme.onSurfaceVariant
    val summary = Fmt.daysSummary(week) + if (plan > 0L) " Daily plan " + Money.format(plan) + "." else ""
    val lit = litDay.value
    val days = week.map { it.first }
    val shade = rememberShades(week, lit)

    Card(modifier = Modifier.fillMaxWidth(), colors = plainCardColors()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text("This week", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    monthLine(state),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            Column(Modifier.clearAndSetSemantics { contentDescription = summary }) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(barMax + 22.dp)
                        .weekScrub(days, listed, enabled = true, onDay = onPickDay)
                ) {
                    // Two layers, bottom to top: the bars with the dashed plan line, then the figures. The figures
                    // sit on the card colour, so the line passes behind them instead of striking through them.
                    Canvas(Modifier.fillMaxSize().clipToBounds()) {
                        drawWeekBars(
                            week = week,
                            plan = plan,
                            motion = motion,
                            shade = shade,
                            normal = scheme.primary,
                            over = scheme.tertiary,
                            gap = 8.dp.toPx(),
                            barWidth = 22.dp.toPx(),
                            maxPx = barMax.toPx(),
                            minPx = 3.dp.toPx(),
                            corner = 6.dp.toPx()
                        )
                        if (plan > 0L) {
                            val y = size.height - barMax.toPx() * motion.planLine.value
                            drawLine(
                                color = lineColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        week.forEachIndexed { i, (_, cents) ->
                            val isOver = plan > 0L && cents > plan
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                if (cents > 0L) {
                                    Text(
                                        Words.compact(cents),
                                        modifier = Modifier
                                            // Rides on top of its bar, wherever the bar's spring has got to.
                                            .offset {
                                                val bar = barHeight(cents, motion.rise[i].value, barMax.toPx(), 3.dp.toPx())
                                                IntOffset(0, -(2.dp.roundToPx() + bar.roundToInt()))
                                            }
                                            .graphicsLayer { alpha = shade[i].value }
                                            .background(scheme.surfaceContainer)
                                            .padding(horizontal = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isOver) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (isOver) scheme.tertiary else scheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    week.forEach { (date, _) ->
                        val stands = date == state.today || date == lit
                        Text(
                            date.dayOfWeek.getDisplayName(DayStyle.NARROW, Locale.getDefault()),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (stands) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (stands) scheme.onSurface else scheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (plan > 0L) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Dashed line: your plan, " + Money.format(plan) + " a day. Bold figures went over it.",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * The week as seven small bars in the pinned bar, so the chart is still there after the big card has scrolled
 * away. It lights the day the list is showing and takes the same drag as the big card.
 *
 * @param enabled false while the bar is not showing, so a finger on the date cannot start a drag
 */
@Composable
fun WeekStrip(
    state: HomeState,
    motion: WeekMotion,
    litDay: State<LocalDate?>,
    listed: Set<LocalDate>,
    enabled: Boolean,
    onPickDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val week = weekOf(state)
    if (week.isEmpty()) return
    val plan = state.planPerDay
    val scheme = MaterialTheme.colorScheme
    val days = week.map { it.first }
    val shade = rememberShades(week, litDay.value)
    // The finger's area is taller than the bars, so it is easy to land on.
    Box(
        modifier = modifier
            .width(112.dp)
            .height(48.dp)
            .weekScrub(days, listed, enabled, onPickDay),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(Modifier.fillMaxWidth().height(32.dp).clipToBounds()) {
            drawWeekBars(
                week = week,
                plan = plan,
                motion = motion,
                shade = shade,
                normal = scheme.primary,
                over = scheme.tertiary,
                // No gap between columns: the columns are then exactly the seven equal slices a finger is measured in.
                gap = 0f,
                barWidth = 8.dp.toPx(),
                maxPx = 32.dp.toPx(),
                minPx = 2.dp.toPx(),
                corner = 3.dp.toPx()
            )
        }
    }
}
