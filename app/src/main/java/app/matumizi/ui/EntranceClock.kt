package app.matumizi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.matumizi.core.Entrance
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * The one clock the first-open entrance runs on: it counts milliseconds from 0 up to [Entrance.TOTAL_MS], and every
 * piece of Home works out for itself how far along it should be (see [Entrance.progress]).
 *
 * It stays at 0 until the payments have been read ([ready]) so the screen is not played out empty and then filled in,
 * but never for longer than [Motion.FIRST_OPEN_WAIT_MS]. It runs straight through without stopping, and it is over in
 * [Entrance.TOTAL_MS]. A touch on the list that starts it scrolling ends it on the spot, with everything where it
 * belongs, so the entrance can never get in the way of someone who already knows where they are going.
 *
 * When it is not [enabled] (the phone has animations turned off, or Home has already been shown since the app was
 * opened) it is simply finished from the start and nothing plays.
 *
 * Nothing reads the clock while composing: pieces read it only while drawing (see [entering]), so a running entrance
 * recomposes nothing.
 */
@Composable
fun rememberEntranceClock(enabled: Boolean, ready: Boolean, listState: LazyListState): State<Float> {
    val end = Entrance.TOTAL_MS.toFloat()
    val clock = remember { Animatable(if (enabled) 0f else end) }
    LaunchedEffect(enabled, ready) {
        if (!enabled) {
            clock.snapTo(end)
            return@LaunchedEffect
        }
        if (!ready) delay(Motion.FIRST_OPEN_WAIT_MS)
        clock.animateTo(end, tween(Entrance.TOTAL_MS, easing = LinearEasing))
    }
    LaunchedEffect(enabled, listState) {
        if (!enabled) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }.first { it }
        clock.snapTo(end)
    }
    return clock.asState()
}

/**
 * Makes a piece of Home settle in when the first-open entrance reaches its [turn]: it fades in while rising a little
 * into place. Before its turn it is not drawn at all; once it has settled it is exactly where it would have been.
 *
 * The fade is applied to each thing drawn instead of to a copy of the whole piece, so that anything that glows or
 * casts light past its own edges, like the ring, is not cut off at them while it fades.
 */
fun Modifier.entering(clock: State<Float>, turn: Int): Modifier = graphicsLayer {
    val progress = Entrance.progress(clock.value, turn)
    alpha = progress
    translationY = Entrance.RISE_DP.dp.toPx() * Entrance.remaining(progress)
    compositingStrategy = CompositingStrategy.ModulateAlpha
}
