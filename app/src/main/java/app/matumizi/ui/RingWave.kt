@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package app.matumizi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.matumizi.core.WaveRun
import java.time.LocalDate

/**
 * Milliseconds since the over-budget wave began, ticking up on its own and then stopping for good at
 * [WaveRun.TOTAL_MS]. It starts a new run when [active] turns true, but only the first time on any one [day] in this
 * app session: coming back to Home, or scrolling the ring back into view, finds the wave already at rest and does not
 * start it again. Anything else leaves it at the end, which is the resting state.
 *
 * The number changes every frame while it runs, so read it only inside draw blocks and lambdas.
 */
@Composable
fun rememberWaveClock(active: Boolean, day: LocalDate): State<Float> {
    val clock = remember { Animatable(WaveRun.TOTAL_MS) }
    LaunchedEffect(active, day) {
        if (active && Motion.claimWave(day)) {
            clock.snapTo(0f)
            clock.animateTo(WaveRun.TOTAL_MS, tween(WaveRun.TOTAL_MS.toInt(), easing = LinearEasing))
        } else {
            clock.snapTo(WaveRun.TOTAL_MS)
        }
    }
    return clock.asState()
}

/**
 * The ring when today is over its share: Material 3's wavy circular progress indicator. The wave rises when the ring
 * turns wavy, travels round for a few seconds, then eases to a gentle height and stands still ([WaveRun]).
 *
 * The component is designed for one size, [WavyProgressIndicatorDefaults.CircularContainerSize]. Rather than guess how
 * it would look at the ring's size, it is drawn at its own size and scaled up, so its waves keep the proportions it was
 * designed with; the stroke is made thinner by the same factor, so it comes out as thick as the plain ring's.
 *
 * @param fraction how full the arc is, animated; read only while drawing
 * @param clock how long the wave has been running, see [rememberWaveClock]; read only while drawing
 * @param ringSize the ring's outer size, the same as the plain ring's
 * @param stroke how thick the ring is, the same as the plain ring's
 */
@Composable
fun WavyRing(
    fraction: State<Float>,
    clock: State<Float>,
    arc: Color,
    track: Color,
    ringSize: Dp,
    stroke: Dp,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val scale = ringSize / WavyProgressIndicatorDefaults.CircularContainerSize
    val ringStroke = remember(density, scale, stroke) {
        Stroke(width = with(density) { (stroke / scale).toPx() }, cap = StrokeCap.Round)
    }
    // True until the wave has stopped. It changes once, at the end of the run, so nothing recomposes while it travels.
    val moving by remember(clock) { derivedStateOf { WaveRun.moving(clock.value) } }
    val wavelength = WavyProgressIndicatorDefaults.CircularWavelength
    Box(modifier.size(ringSize), contentAlignment = Alignment.Center) {
        CircularWavyProgressIndicator(
            progress = { fraction.value },
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
            color = arc,
            trackColor = track,
            stroke = ringStroke,
            trackStroke = ringStroke,
            gapSize = stroke / scale,
            amplitude = { WaveRun.amplitude(clock.value) },
            wavelength = wavelength,
            waveSpeed = if (moving) wavelength else 0.dp
        )
    }
}
