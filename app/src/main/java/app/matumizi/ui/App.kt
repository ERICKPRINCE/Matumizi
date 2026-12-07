package app.matumizi.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.matumizi.MainViewModel

/** The app's frame: three tabs, the add button and messages at the bottom, with the editor growing out over the top of it. */
@Composable
fun MatumiziApp(
    vm: MainViewModel,
    onAskPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onExport: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit
) {
    var tab by rememberSaveable { mutableStateOf(0) }
    val editing by vm.editing.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    // Where the editor grows from: the row that was tapped, or the add button.
    val origins = remember { EditorOrigins() }

    LaunchedEffect(vm) {
        vm.messages.collect { text -> snackbar.showSnackbar(text) }
    }
    // A deleted payment gets a longer message with an Undo button; tapping it puts the payment back.
    LaunchedEffect(vm) {
        vm.deleted.collect { gone ->
            val result = snackbar.showSnackbar(
                message = "Payment deleted",
                actionLabel = "Undo",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) vm.undoDelete(gone)
        }
    }

    EditorHost(vm = vm, editing = editing, origins = origins) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                        label = { Text("Home") }
                    )
                    NavigationBarItem(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        icon = { BarsIcon() },
                        label = { Text("Insights") }
                    )
                    NavigationBarItem(
                        selected = tab == 2,
                        onClick = { tab = 2 },
                        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        label = { Text("Settings") }
                    )
                }
            },
            floatingActionButton = {
                // The editor grows out of this button when it opens, and shrinks back into it. Its place is taken from
                // this frame around the button, which keeps the button's full size while the button itself pops in and
                // out, so the place is right whenever the button can be tapped.
                Box(
                    Modifier.onGloballyPositioned {
                        origins.addButton = if (it.size.width > 0 && it.size.height > 0) {
                            it.boundsInRoot().toBounds()
                        } else {
                            null
                        }
                    }
                ) {
                    // The button pops in on Home and shrinks away on the other tabs, instead of just appearing.
                    AnimatedVisibility(
                        visible = tab == 0,
                        enter = scaleIn() + fadeIn(),
                        exit = scaleOut() + fadeOut()
                    ) {
                        DisposableEffect(origins) { onDispose { origins.addButton = null } }
                        FloatingActionButton(onClick = { vm.openNew() }) {
                            Icon(Icons.Filled.Add, contentDescription = "Add cash spending")
                        }
                    }
                }
            }
        ) { inner ->
            val content = Modifier.padding(inner)
            val shift = with(LocalDensity.current) { Motion.TAB_SHIFT_DP.dp.roundToPx() }
            // Switching tabs fades one screen out and the next in, with a small drift towards the side the new tab
            // is on, so you can feel which way you went. It is brief, and the quick fade-out comes first so the two
            // screens are hardly ever on show together.
            AnimatedContent(
                targetState = tab,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val toward = if (targetState > initialState) 1 else -1
                    (fadeIn(tween(Motion.TAB_IN_MS, delayMillis = Motion.TAB_OUT_MS)) +
                        slideInHorizontally(tween(Motion.TAB_IN_MS + Motion.TAB_OUT_MS)) { toward * shift }) togetherWith
                        (fadeOut(tween(Motion.TAB_OUT_MS)) +
                            slideOutHorizontally(tween(Motion.TAB_OUT_MS)) { -toward * shift })
                },
                label = "tab"
            ) { shown ->
                when (shown) {
                    0 -> HomeScreen(
                        vm,
                        onAskPermissions,
                        onOpenSettings = { tab = 2 },
                        onBackup = onBackup,
                        origins = origins,
                        modifier = content
                    )
                    1 -> InsightsScreen(vm, content)
                    else -> SettingsScreen(
                        vm, onAskPermissions, onOpenAppSettings, onOpenBatterySettings, onExport, onBackup, onRestore, content
                    )
                }
            }
        }
    }
}

/** A small bar-chart icon, drawn here because the standard icon set has none. */
@Composable
private fun BarsIcon() {
    val color = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val barWidth = size.width * 0.2f
        val gap = size.width * 0.1f
        val left = (size.width - (3 * barWidth + 2 * gap)) / 2f
        val heights = listOf(0.45f, 0.8f, 0.62f)
        heights.forEachIndexed { index, fraction ->
            val barHeight = size.height * 0.75f * fraction
            drawRoundRect(
                color = color,
                topLeft = Offset(left + index * (barWidth + gap), size.height * 0.9f - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth * 0.25f)
            )
        }
    }
}
