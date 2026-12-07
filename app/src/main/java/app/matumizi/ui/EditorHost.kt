package app.matumizi.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.matumizi.MainViewModel
import app.matumizi.core.BackScrub
import app.matumizi.core.Bounds
import app.matumizi.core.ContainerMorph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Where the editor grows from. Home reports where each payment's row is, and the add button reports where it is, so
 * the editor can grow out of the row that was tapped and shrink back onto it. The places are only asked for at the
 * moment the editor opens or closes, so nothing here is watched while the list scrolls.
 */
class EditorOrigins {
    /** Set by Home: where the row for a payment is on screen right now, or null if it is not showing. */
    var rowBounds: ((Long) -> Bounds?)? = null

    /** Set by the add button: where it is on screen, or null while it is not there. */
    var addButton: Bounds? = null

    /** Where to grow from for [id]: the add button for 0 (new cash spending), otherwise that payment's row. */
    fun originOf(id: Long): Bounds? = if (id == 0L) addButton else rowBounds?.invoke(id)
}

/** A Compose rectangle as the plain one the movement maths uses. */
fun Rect.toBounds(): Bounds = Bounds(left, top, right, bottom)

/**
 * The app, with the editor on top of it. Opening the editor grows a card out of the row (or the add button) that
 * was tapped until it fills the screen, and closing shrinks it back. The back gesture scrubs the same movement: the
 * card follows the swipe, and letting go either carries it home or springs it back.
 *
 * The card is part of the app's own layout, not a separate window, so it can start exactly on the row. While it is
 * up the app behind it is hidden from screen readers and cannot be touched, as it would be behind a dialog.
 *
 * One number, [progress], drives all of it: 0 is the card sitting on its origin and 1 is the card filling the
 * screen. It is only ever read while drawing, so the movement recomposes nothing.
 *
 * @param editing what the view model says is open: null for nothing, 0 for new cash spending, or a payment's id
 * @param content the app itself
 */
@Composable
fun EditorHost(
    vm: MainViewModel,
    editing: Long?,
    origins: EditorOrigins,
    content: @Composable () -> Unit
) {
    val reduced = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    // Starts open when the editor is already open as the app comes up (a tap on the notification, or the phone was
    // turned), so nothing animates over a screen that is only just appearing.
    val progress = remember { Animatable(if (editing != null) 1f else 0f) }
    // What the card is showing. It stays set while the card shrinks away, after the editor itself has been closed.
    var shown by remember { mutableStateOf(editing) }
    // Where the card grows from and shrinks back to.
    var origin by remember { mutableStateOf<Bounds?>(null) }

    LaunchedEffect(editing) {
        if (editing != null) {
            shown = editing
            origin = origins.originOf(editing)
            if (reduced) {
                progress.snapTo(1f)
            } else {
                progress.animateTo(1f, tween(Motion.EDITOR_OPEN_MS, easing = FastOutSlowInEasing))
            }
        } else {
            val last = shown
            if (last != null) {
                // The row may have moved since the card opened (a payment arrived, say), so look again. If it has
                // gone altogether (the payment was deleted) the card heads for where it last was.
                origins.originOf(last)?.let { origin = it }
                if (reduced) {
                    progress.snapTo(0f)
                } else {
                    progress.animateTo(0f, tween(Motion.EDITOR_CLOSE_MS, easing = FastOutSlowInEasing))
                }
            }
            shown = null
        }
    }

    val surface = MaterialTheme.colorScheme.surface
    val maxRadius = with(LocalDensity.current) { 28.dp.toPx() }
    val cardPath = remember { Path() }
    val grown by remember { derivedStateOf { progress.value >= 1f } }

    Box(Modifier.fillMaxSize()) {
        // While the card is up, what is behind it is out of reach of screen readers as well as of fingers.
        Box(
            Modifier
                .fillMaxSize()
                .then(if (shown != null) Modifier.clearAndSetSemantics { } else Modifier)
        ) {
            content()
        }

        val id = shown
        if (id != null) {
            PredictiveBackHandler(enabled = editing != null) { events: Flow<BackEventCompat> ->
                try {
                    // The finger is down: the card follows it, part of the way home.
                    events.collect { event -> progress.snapTo(BackScrub.at(event.progress)) }
                    // Let go past the point of no return: close, and the card carries on from where it is.
                    vm.closeEditor()
                } catch (e: CancellationException) {
                    // Let go the other way: the card springs back open.
                    scope.launch {
                        progress.animateTo(1f, tween(Motion.EDITOR_OPEN_MS, easing = FastOutSlowInEasing))
                    }
                    throw e
                }
            }

            Box(
                Modifier
                    .fillMaxSize()
                    .semantics { paneTitle = if (id == 0L) "Add cash spending" else "Edit payment" }
                    // Nothing reaches the app behind the card, even while it is still small.
                    .pointerInput(Unit) { }
                    .drawWithContent {
                        val p = progress.value
                        val whole = Bounds(0f, 0f, size.width, size.height)
                        val card = ContainerMorph.bounds(ContainerMorph.originFor(origin, whole), whole, p)
                        val radius = ContainerMorph.cornerRadius(maxRadius, p)
                        val scrim = ContainerMorph.scrim(p)
                        if (scrim > 0f) drawRect(Color.Black, alpha = scrim)
                        cardPath.reset()
                        cardPath.addRoundRect(RoundRect(card.left, card.top, card.right, card.bottom, radius, radius))
                        val fill = ContainerMorph.fill(p)
                        if (fill > 0f) drawPath(cardPath, surface, alpha = fill)
                        // The contents are laid out once, at full size, and only revealed by the growing card.
                        clipPath(cardPath) { this@drawWithContent.drawContent() }
                    }
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = ContainerMorph.content(progress.value) }
                ) {
                    EditorForm(
                        vm = vm,
                        id = id,
                        open = editing != null,
                        opened = grown,
                        onClose = vm::closeEditor
                    )
                }
                if (!grown) {
                    // The form is laid out at full size from the first frame and only revealed by the growing card,
                    // so until the card has finished growing (and again from the moment it starts to shrink) it is
                    // covered. Otherwise a quick second tap could land on a Save or Delete button nobody can see yet.
                    Box(Modifier.fillMaxSize().pointerInput(Unit) { })
                }
            }
        }
    }
}
