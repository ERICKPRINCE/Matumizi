package app.matumizi.ui

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate

/**
 * The timings and springs the whole of Home shares, so every movement feels like it belongs to the same app.
 * The rules behind them are in docs/MOTION_PLAN.md: brief, purposeful, never endless, and quiet for anyone who
 * has turned animations off.
 */
object Motion {
    /** Small changes of state: a chip, a label swapping, a bar tucking away. */
    const val QUICK_MS = 140

    /** Most things that appear or move. */
    const val STANDARD_MS = 260

    /** How long a payment that just arrived stays tinted before it settles into the list. */
    const val HIGHLIGHT_MS = 1_800L

    /** The editor growing out of the row or button that opened it, until it fills the screen. */
    const val EDITOR_OPEN_MS = 340

    /** The editor shrinking back onto where it came from. Leaving is quicker than arriving. */
    const val EDITOR_CLOSE_MS = 260

    /** The whole first-open entrance (bars rising, rows settling) has to be over within this time. */
    const val FIRST_OPEN_TOTAL_MS = 600

    /** One piece of the first-open entrance. */
    const val FIRST_OPEN_ITEM_MS = 320

    /**
     * How long the first-open entrance waits for the payments to be read before it starts, at the most. Normally they
     * are there within a moment and it starts at once; this only keeps a slow start from leaving a blank screen.
     */
    const val FIRST_OPEN_WAIT_MS = 1_000L

    /** The ring turning over to show how its number adds up, and turning back. */
    const val FLIP_MS = 400

    /** Switching tabs: the old screen fades out quickly... */
    const val TAB_OUT_MS = 90

    /** ...and the new one fades in after it, drifting in from the side the tab is on. */
    const val TAB_IN_MS = 210

    /** How far the screens drift sideways while the tabs switch, in dp. Small: it only shows which way you went. */
    const val TAB_SHIFT_DP = 24

    /** Money moving: soft, with no overshoot, so an amount never swings past the number it ends on. */
    fun <T> soft(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)

    /** Things that settle with a little life in them, like the bars of the week. */
    fun <T> lively(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)

    /** True once the phone's own "Remove animations" is on, which sets the animation scale to zero. */
    fun systemReduced(context: Context): Boolean =
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    /** Set once the entrance has played, so it runs once each time the app is opened and never on a tab switch. */
    var firstOpenPlayed: Boolean = false

    /** The day the over-budget wave last ran. See [claimWave]. */
    private var waveDay: LocalDate? = null

    /**
     * True the first time it is asked on any one [day] in this app session, false after that. The over-budget ring waves
     * for a few seconds the first time you see it over today's share, and is then simply still, so coming back to Home
     * or scrolling the ring back into view never starts it again. How long it waves is in [app.matumizi.core.WaveRun].
     */
    fun claimWave(day: LocalDate): Boolean {
        if (waveDay == day) return false
        waveDay = day
        return true
    }
}

/**
 * Whether the phone is set to remove animations. Compose's own animations (springs, tweens, AnimatedContent)
 * already skip straight to the end when it is; anything timed by hand checks this instead, and any motion that
 * only decorates, like the waving ring, falls back to a still picture.
 */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Watches the phone's animation setting and hands it to everything below, live, without needing a restart. */
@Composable
fun ProvideMotion(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val reduced = remember { mutableStateOf(Motion.systemReduced(context)) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced.value = Motion.systemReduced(context)
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer
        )
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    CompositionLocalProvider(LocalReducedMotion provides reduced.value, content = content)
}
