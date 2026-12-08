package app.matumizi.ui

import android.content.Context
import android.os.PowerManager
import android.os.Vibrator
import android.provider.Settings
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import app.matumizi.core.DayMilestone
import app.matumizi.core.TouchFeel

/**
 * The small taps in the hand that go with the movement.
 *
 * Every tap is built from the two feedback types that were felt on the first phone this was tried on (a Samsung): the
 * pull to look for payments used [HapticFeedbackType.GestureThresholdActivate] when it was long enough and
 * [HapticFeedbackType.GestureEnd] on letting go. Stage 11 moved everything to the three classic view types (keyboard
 * tap, virtual key, long press) and the pull went quiet on that phone, so those are no longer used.
 *
 * Android still decides whether a tap is felt: it follows the phone's own touch-vibration setting and is held back
 * by battery saver. [readTouchFeel] reports what can be seen of that, for Settings.
 */
class Haptics(private val view: View, private val feedback: HapticFeedback) {
    /** The lightest tap: what the pull gives on letting go. */
    fun light() = feedback.performHapticFeedback(HapticFeedbackType.GestureEnd)

    /** A clearer tap: what the pull gives on reaching its threshold. */
    fun medium() = feedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)

    /** The firmest press there is: the clearer tap twice, a moment apart. */
    fun firm() {
        medium()
        view.postDelayed({ medium() }, FIRM_GAP_MS)
    }

    /** Moving from one day to the next while scrubbing the week. */
    fun segment() = light()

    /** A payment dropped into the list. Soft: it is news, not an alarm. */
    fun arrival() = light()

    /** The pull is long enough that letting go will look for payments. */
    fun pullArmed() = medium()

    /** The finger let go of the pull. */
    fun pullReleased() = light()

    /** Today's spending just passed a line: a clear tap at three quarters, a firm press at all of it. */
    fun milestone(level: DayMilestone.Level) {
        when (level) {
            DayMilestone.Level.NONE -> Unit
            DayMilestone.Level.THREE_QUARTERS -> medium()
            DayMilestone.Level.FULL -> firm()
        }
    }

    /** The ring turning over to the sum behind its number ([toBack]) and turning back. */
    fun flip(toBack: Boolean) {
        if (toBack) medium() else light()
    }

    private companion object {
        const val FIRM_GAP_MS = 90L
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    val feedback = LocalHapticFeedback.current
    return remember(view, feedback) { Haptics(view, feedback) }
}

/**
 * What can be seen from here of whether a tap will reach the hand: whether there is a motor, whether the phone's
 * touch-vibration switch is on, and whether battery saver is on. See [TouchFeel].
 */
fun readTouchFeel(context: Context): TouchFeel {
    val hasMotor = context.getSystemService(Vibrator::class.java)?.hasVibrator() == true
    val switchOn = Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0
    val batterySaver = context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    return TouchFeel.of(hasMotor = hasMotor, switchOn = switchOn, batterySaver = batterySaver)
}
