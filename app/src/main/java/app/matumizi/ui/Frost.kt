package app.matumizi.ui

import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurStop
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.matumizi.core.BarBlur

/**
 * The frosted look of the pinned bar. Rows blur progressively as they slide up under the bar, instead of being cut off
 * by it, and the bar lets a little of that blur show through.
 *
 * It is the rows that are blurred, not the bar: Compose's blur works on the content of whatever it is put on, so it
 * goes on the list, with the most blur at the very top and none from the bottom edge of the bar down. A row at rest
 * below the bar is never touched.
 */
object Frost {
    /**
     * Progressive blur needs Android 13. Compose draws the content unblurred on anything older, so there the bar
     * stays solid and the rows are simply hidden behind it, as before.
     */
    val supported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /** How solid the bar is while the blur is on. Solid enough that its words read over any row, blurred or not. */
    const val BAR_ALPHA = 0.78f

    /** How blurred a row is at the very top of the list, where it is furthest under the bar. */
    val MAX_BLUR: Dp = 16.dp
}

/**
 * Blurs this progressively: most at its top edge, fading to nothing [clearFrom] down from it. The blur is worked out
 * after layout, from the size the list has by then, so it never makes anything recompose.
 */
fun Modifier.blurredAboveLine(clearFrom: Dp, maxRadius: Dp): Modifier = blur {
    val end = BarBlur.fadeEnd(clearFrom.value, size.height.value)
    blurRadiusSpec = BlurRadiusSpec.verticalGradient(
        stops = listOf(
            BlurStop(fraction = 0f, radius = maxRadius),
            BlurStop(fraction = end, radius = 0.dp),
            BlurStop(fraction = 1f, radius = 0.dp)
        )
    )
}
