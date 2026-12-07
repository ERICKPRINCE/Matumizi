package app.matumizi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.matumizi.core.Flip
import app.matumizi.core.WhyAmount

/**
 * The most the text on the back of the ring follows the phone's text-size setting. The sum has to fit a card of a fixed
 * height whatever the setting is, so beyond this size the words stop growing; screen readers read the whole of it
 * regardless (see [whySpoken]).
 */
private const val MAX_FONT_SCALE = 1.3f

/**
 * The angle the ring is turned to, in degrees: 0 with its front to you, 180 with its back to you. Tapping sets
 * [showBack] and the angle follows, in [Motion.FLIP_MS]. A tap that comes while it is still turning simply turns it
 * back from wherever it has got to. Under "Remove animations" it is there at once.
 *
 * Only ever read while drawing, so the turn recomposes nothing.
 */
@Composable
internal fun rememberFlip(showBack: Boolean): State<Float> {
    val reduced = LocalReducedMotion.current
    val angle = remember { Animatable(Flip.target(showBack)) }
    LaunchedEffect(showBack, reduced) {
        val target = Flip.target(showBack)
        if (reduced) {
            angle.snapTo(target)
        } else {
            angle.animateTo(target, tween(Motion.FLIP_MS, easing = FastOutSlowInEasing))
        }
    }
    return angle.asState()
}

/**
 * The back of the ring: a card with the sum behind the big number, one line to a step, ending on the answer. The lines
 * come from [WhyAmount], which takes the same steps as the ring does, so they add up to exactly what the ring said.
 *
 * It fills whatever size it is given, and keeps its lines in the middle of it.
 */
@Composable
internal fun WhyFace(lines: List<WhyAmount.Line>, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val capped = remember(density) { Density(density.density, density.fontScale.coerceAtMost(MAX_FONT_SCALE)) }
    CompositionLocalProvider(LocalDensity provides capped) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(28.dp))
                .background(scheme.surfaceVariant)
                .padding(horizontal = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            Text(
                WhyAmount.TITLE,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurfaceVariant
            )
            for (line in lines) {
                if (line.strong) {
                    // A thin rule above the answer, like the line under a column of figures.
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.outline))
                        WhyRow(line)
                    }
                } else {
                    WhyRow(line)
                }
            }
        }
    }
}

/** One step of the sum: what it is on the left, and its amount, lined up with the others, on the right. */
@Composable
private fun WhyRow(line: WhyAmount.Line) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            line.label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (line.strong) FontWeight.Bold else FontWeight.Normal,
            color = if (line.strong) scheme.onSurface else scheme.onSurfaceVariant
        )
        Text(
            (if (line.minus) "− " else "") + shownAmount(line),
            style = MaterialTheme.typography.bodyMedium.merge(TabularFigures),
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** A line's amount in whole shillings, rounded the way the ring rounds it, so the lines always add up on screen. */
private fun shownAmount(line: WhyAmount.Line): String =
    shillings(line.cents, roundUp = line.rounding == WhyAmount.Rounding.UP)

/** The sum as a screen reader says it, in full, with the minus said in words. */
internal fun whySpoken(lines: List<WhyAmount.Line>): String =
    "How it adds up. " + lines.joinToString(". ") { line ->
        line.label + (if (line.minus) ", minus Ksh " else ", Ksh ") + shownAmount(line)
    } + "."
