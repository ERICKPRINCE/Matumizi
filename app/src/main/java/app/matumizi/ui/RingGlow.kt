package app.matumizi.ui

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import app.matumizi.core.Glow
import kotlin.math.pow

/**
 * A soft light round the ring's arc, coloured like the arc, drawn behind the ring. It is a still picture: it changes
 * only as the arc itself grows or shrinks, and costs nothing at all while the ring is off screen or standing still.
 *
 * On Android 13 and later the light is worked out by a small shader, which makes it perfectly smooth. Before that, or
 * if a phone's graphics refuse the shader, the same light is built from a few wider, fainter copies of the arc.
 * Either way it is only decoration: it has no meaning of its own, and screen readers never see it.
 *
 * It is drawn in a square bigger than the ring, so the light has room to spread past the ring's edge.
 *
 * @param fraction how full the arc is, animated; read only while drawing
 * @param color the glow's colour, the same as the arc's
 * @param ringSize the ring's outer size
 * @param stroke how thick the ring is
 * @param reach how far past the ring's edge the light spreads
 */
@Composable
fun RingGlow(
    fraction: State<Float>,
    color: Color,
    ringSize: Dp,
    stroke: Dp,
    reach: Dp,
    modifier: Modifier = Modifier
) {
    val drawing = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Modifier.shaderGlow(fraction, color, ringSize, stroke, reach)
    } else {
        Modifier.softGlow(fraction, color, ringSize, stroke, reach)
    }
    Spacer(modifier.requiredSize(ringSize + reach * 2).then(drawing))
}

/**
 * The glow, as a shader. For every pixel it measures how far the pixel is from the arc, along the ring and across it,
 * and turns that into light that falls away smoothly. The angle is counted clockwise from the top, which is where
 * the arc starts, so the light has rounded ends where the arc has.
 */
private const val GLOW_AGSL = """
    uniform float2 center;
    uniform float radius;
    uniform float halfStroke;
    uniform float reach;
    uniform float sweep;
    uniform float strength;
    layout(color) uniform half4 color;

    half4 main(float2 fragCoord) {
        float2 p = fragCoord - center;
        float r = length(p);
        float radial = max(abs(r - radius) - halfStroke, 0.0);
        float a = atan(p.x, -p.y);
        if (a < 0.0) {
            a += 6.2831853;
        }
        float past = 0.0;
        if (a > sweep) {
            past = min(a - sweep, 6.2831853 - a);
        }
        float along = past * radius;
        float d2 = radial * radial + along * along;
        float g = exp(-d2 / (0.5 * reach * reach)) * strength;
        return half4(color.rgb * half(g), half(g));
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.shaderGlow(
    fraction: State<Float>,
    color: Color,
    ringSize: Dp,
    stroke: Dp,
    reach: Dp
): Modifier = drawWithCache {
    val ringPx = ringSize.toPx()
    val strokePx = stroke.toPx()
    val reachPx = reach.toPx()
    // Building the shader and giving it its fixed numbers are both inside the try: if the phone's graphics refuse any
    // of it, the same light is built the plain way instead of the screen failing.
    val shader = try {
        RuntimeShader(GLOW_AGSL).also {
            it.setFloatUniform("center", size.width / 2f, size.height / 2f)
            it.setFloatUniform("radius", (ringPx - strokePx) / 2f)
            it.setFloatUniform("halfStroke", strokePx / 2f)
            it.setFloatUniform("reach", reachPx)
            it.setColorUniform("color", color.toArgb())
            it.setFloatUniform("sweep", 0f)
            it.setFloatUniform("strength", 0f)
        }
    } catch (e: Exception) {
        null
    }
    if (shader == null) {
        onDrawBehind { drawSoftGlow(color, fraction.value, ringPx, strokePx, reachPx) }
    } else {
        val brush = ShaderBrush(shader)
        onDrawBehind {
            val now = fraction.value
            shader.setFloatUniform("sweep", Glow.sweepRadians(now))
            shader.setFloatUniform("strength", Glow.strength(now))
            drawRect(brush)
        }
    }
}

private fun Modifier.softGlow(
    fraction: State<Float>,
    color: Color,
    ringSize: Dp,
    stroke: Dp,
    reach: Dp
): Modifier = drawWithCache {
    val ringPx = ringSize.toPx()
    val strokePx = stroke.toPx()
    val reachPx = reach.toPx()
    onDrawBehind { drawSoftGlow(color, fraction.value, ringPx, strokePx, reachPx) }
}

/**
 * The glow without a shader: the arc drawn again and again, each copy wider and fainter than the last. Where the copies
 * overlap the light is stronger, so it fades smoothly away from the arc's edge. The arc itself is drawn over the top.
 */
private fun DrawScope.drawSoftGlow(color: Color, fraction: Float, ringPx: Float, strokePx: Float, reachPx: Float) {
    val strength = Glow.strength(fraction)
    if (strength <= 0f || fraction <= 0f) return
    val diameter = ringPx - strokePx
    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
    val arcSize = Size(diameter, diameter)
    val steps = 8
    // Each copy's opacity is chosen so that all of them together, laid over each other, add up to [strength].
    val each = 1f - (1.0 - strength.toDouble()).pow(1.0 / steps).toFloat()
    for (i in steps downTo 1) {
        val widest = i / steps.toFloat()
        drawArc(
            color = color.copy(alpha = each),
            startAngle = -90f,
            sweepAngle = 360f * fraction.coerceAtMost(1f),
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx + 2f * reachPx * widest, cap = StrokeCap.Round)
        )
    }
}
