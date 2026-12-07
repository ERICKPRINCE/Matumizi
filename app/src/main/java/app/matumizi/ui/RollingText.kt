package app.matumizi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import app.matumizi.core.Roll
import kotlinx.coroutines.delay

/**
 * An amount whose digits roll like an odometer when it changes, so a payment landing visibly drains the number
 * instead of swapping it. The digits that change roll, right-most first; the ones that stay put do not move.
 * When the number went up the digits roll upwards, and when it went down they roll downwards.
 *
 * This only decorates. [text] is always the true amount and is what is on screen once the roll has finished
 * (half a second at most); whoever reads the screen aloud should read [text], not the digits in motion.
 *
 * @param text the amount as it should read, for example "1,323"
 * @param value the number behind [text], used only to tell which way it moved
 * @param style should use tabular figures, so every digit is the same width and nothing shifts sideways
 */
@Composable
fun RollingText(
    text: String,
    value: Long,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null
) {
    val reduced = LocalReducedMotion.current
    // The amount the last roll was heading for: the next roll starts from it.
    var settledText by remember { mutableStateOf(text) }
    var settledValue by remember { mutableStateOf(value) }
    var plan by remember { mutableStateOf<List<Roll.Column>?>(null) }
    var direction by remember { mutableStateOf(1) }
    var rollId by remember { mutableStateOf(0) }

    LaunchedEffect(text) {
        if (text == settledText) return@LaunchedEffect
        val before = settledText
        val moved = Roll.direction(settledValue, value)
        settledText = text
        settledValue = value
        if (reduced) {
            plan = null
            return@LaunchedEffect
        }
        val next = Roll.plan(before, text)
        direction = if (moved == 0) 1 else moved
        rollId += 1
        plan = next
        delay(Roll.totalMs(next).toLong())
        plan = null
    }

    val columns = plan ?: text.map { Roll.Column(it, it) }
    Row(modifier) {
        for ((index, column) in columns.withIndex()) {
            // A new roll starts every column afresh, even when the same column was already moving.
            key(rollId, index) {
                RollColumn(column, direction, style, color, fontWeight)
            }
        }
    }
}

/** One character of the amount. */
@Composable
private fun RollColumn(
    column: Roll.Column,
    direction: Int,
    style: TextStyle,
    color: Color,
    fontWeight: FontWeight?
) {
    val now = column.now ?: return // a column that has gone leaves no trace; the digits beside it close up at once
    if (column.change == Roll.Change.SAME) {
        Text(now.toString(), style = style, color = color, fontWeight = fontWeight)
        return
    }

    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(Roll.delayMs(column.rank).toLong())
        progress.animateTo(1f, tween(Roll.ROLL_MS))
    }
    val before = column.before
    Box(Modifier.clipToBounds()) {
        // The new character is the one that sets the column's size, so nothing around it moves.
        Text(
            now.toString(),
            modifier = Modifier.graphicsLayer {
                val p = progress.value
                alpha = p
                if (column.change == Roll.Change.ROLL) translationY = size.height * direction * (1f - p)
            },
            style = style,
            color = color,
            fontWeight = fontWeight
        )
        if (before != null) {
            Text(
                before.toString(),
                modifier = Modifier.graphicsLayer {
                    val p = progress.value
                    alpha = 1f - p
                    if (column.change == Roll.Change.ROLL) translationY = -size.height * direction * p
                },
                style = style,
                color = color,
                fontWeight = fontWeight
            )
        }
    }
}
