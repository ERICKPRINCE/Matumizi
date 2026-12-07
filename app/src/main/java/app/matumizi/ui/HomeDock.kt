package app.matumizi.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.matumizi.HomeState
import app.matumizi.core.LeftToday
import app.matumizi.core.Money
import app.matumizi.core.RingCollapse
import app.matumizi.core.SafeToSpend
import java.time.LocalDate

/** The bar pinned to the top of Home. */
object HomeDock {
    /** Room for the date at rest, and for the ring, the day and the week strip once they take its place. */
    val Height = 64.dp
}

/**
 * The bar at the top of Home. At rest it is just the date. As the big ring scrolls away it turns into a slim
 * bar: a small ring, what is left today, the day the list is showing with its total, and the week as seven small
 * bars you can drag a finger across to jump to a day. Nothing here is a second source of numbers: it shows the
 * same figures as the ring and the day headings, so it can never disagree with them.
 *
 * @param collapse how far the ring has gone, 0 to 1. It changes with every frame of a scroll, so it is only ever
 *   read inside draw blocks, which keeps the scroll from recomposing anything
 * @param barSpoken true once the bar has taken over from the ring, so a screen reader announces the bar and the
 *   ring stays quiet instead of reading the same amount twice
 * @param litDay the day the list is showing at the top, or null before the first day heading has reached the bar
 * @param onLook what a screen reader's "Look for new payments" action does, for anyone who cannot pull the list down
 */
@Composable
fun HomeDock(
    state: HomeState,
    collapse: State<Float>,
    ringFraction: State<Float>,
    barSpoken: Boolean,
    litDay: State<LocalDate?>,
    weekMotion: WeekMotion,
    listedDays: Set<LocalDate>,
    onPickDay: (LocalDate) -> Unit,
    onLook: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val safe = state.safe
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(HomeDock.Height)
            // Where the rows under it are blurred (Android 13 and later) the bar lets a little of the blur show
            // through, like frosted glass; elsewhere it is solid and simply hides them.
            .background(if (Frost.supported) scheme.background.copy(alpha = Frost.BAR_ALPHA) else scheme.background)
            // The bar hides the rows that have scrolled under it, so a tap on it must not reach them.
            .pointerInput(Unit) { }
    ) {
        if (state.loaded) {
            DateHeader(
                date = state.today,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(horizontal = 20.dp)
                    .graphicsLayer { alpha = RingCollapse.ringAlpha(collapse.value) }
                    .then(if (barSpoken) Modifier.clearAndSetSemantics { } else Modifier)
            )
        }
        if (safe != null) {
            val pinned = LeftToday.pinned(safe, state.todaySpent)
            val day = litDay.value
            val group = if (day == null) null else state.groups.firstOrNull { it.date == day }
            val dayLine = when {
                group == null -> monthLine(state)
                group.spent != 0L -> group.label + " · " + Money.format(group.spent)
                else -> group.label
            }
            val over = safe.status == SafeToSpend.Status.OVER_TODAY || safe.status == SafeToSpend.Status.OVER_MONTH
            val spoken = pinned + ". " + dayLine.replace(" · ", ", ") + "."
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .graphicsLayer { alpha = RingCollapse.barAlpha(collapse.value) }
                    .then(
                        if (barSpoken) {
                            Modifier.clearAndSetSemantics {
                                contentDescription = spoken
                                customActions = listOf(CustomAccessibilityAction("Look for new payments") { onLook(); true })
                            }
                        } else {
                            Modifier.clearAndSetSemantics { }
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniRing(fraction = ringFraction, over = over)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        pinned,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        dayLine,
                        style = MaterialTheme.typography.labelMedium.merge(TabularFigures),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                WeekStrip(
                    state = state,
                    motion = weekMotion,
                    litDay = litDay,
                    listed = listedDays,
                    enabled = barSpoken,
                    onPickDay = onPickDay
                )
            }
        }
        // A hairline that appears with the bar, so rows sliding under it have an edge to slide under.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(1.dp)
                .graphicsLayer { alpha = RingCollapse.barAlpha(collapse.value) }
                .background(scheme.outlineVariant)
        )
    }
}

/** "Saturday" over "28 November". */
@Composable
fun DateHeader(date: LocalDate, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            Fmt.weekday(date),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            Fmt.dayMonth(date),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

/** The ring in miniature, for the pinned bar. It shares the big ring's animated value, so the two always match. */
@Composable
private fun MiniRing(fraction: State<Float>, over: Boolean) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val arc = if (over) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(28.dp)) {
        drawRing(track = track, arc = arc, fraction = fraction.value, stroke = 4.dp.toPx())
    }
}

/**
 * How the ring is drawn, big on Home and small in the pinned bar: a faint full circle with the arc laid over it,
 * starting at the top and sweeping clockwise.
 */
fun DrawScope.drawRing(track: Color, arc: Color, fraction: Float, stroke: Float) {
    val topLeft = Offset(stroke / 2f, stroke / 2f)
    val arcSize = Size(size.width - stroke, size.height - stroke)
    drawArc(
        color = track,
        startAngle = -90f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = stroke)
    )
    if (fraction > 0f) {
        drawArc(
            color = arc,
            startAngle = -90f,
            sweepAngle = 360f * fraction,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}
