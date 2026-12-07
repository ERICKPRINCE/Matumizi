@file:OptIn(ExperimentalMaterial3Api::class)

package app.matumizi.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.matumizi.MainViewModel
import app.matumizi.core.TouchFeel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    vm: MainViewModel,
    onAskPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onExport: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val perms by vm.perms.collectAsStateWithLifecycle()
    val importing by vm.importing.collectAsStateWithLifecycle()
    var budgetText by remember(settings.budgetCents) {
        mutableStateOf(if (settings.budgetCents > 0L) Fmt.plain(settings.budgetCents) else "")
    }
    var sendersText by remember(settings.senders) { mutableStateOf(settings.senders) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmEverything by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)

        SettingsCard("Real-time tracking") {
            StatusLine("Read new M-Pesa texts", perms.sms)
            StatusLine("Show the reason pop-up", perms.notifications)
            StatusLine("Read old texts (for import)", perms.readSms)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAskPermissions) { Text("Allow access") }
                OutlinedButton(onClick = onOpenAppSettings) { Text("App settings") }
            }
            Note(
                "If Android says the setting is restricted: open App settings, tap the three dots at the " +
                    "top right, choose Allow restricted settings, then allow SMS again."
            )
            OutlinedButton(onClick = onOpenBatterySettings) { Text("Battery settings") }
            Note(
                "Set Matumizi to Unrestricted. On Samsung, also turn off Put unused apps to sleep for it, " +
                    "or the phone may stop it from hearing new texts."
            )
        }

        SettingsCard("The pop-up") {
            SwitchRow(
                title = "Fill in repeated reasons",
                note = "After you give the same reason twice in a row for a payee, later payments to them are filled in for you.",
                checked = settings.autoFill,
                onChange = { vm.setAutoFill(it) }
            )
            SwitchRow(
                title = "Also ask about money I receive",
                note = "Off by default. Received money is saved either way.",
                checked = settings.askIncoming,
                onChange = { vm.setAskIncoming(it) }
            )
            SwitchRow(
                title = "Show what's left today",
                note = "Adds a line such as \"Ksh 136 left today\" under each payment you make. Needs a monthly budget.",
                checked = settings.showLeftToday,
                onChange = { vm.setShowLeftToday(it) }
            )
            OutlinedButton(onClick = { vm.sendTest() }) { Text("Send a test payment") }
            Note("Shows the pop-up for a made-up Ksh 150 payment, so you can try the reply box. It is never counted.")
        }

        SettingsCard("Look") {
            SwitchRow(
                title = "Use my wallpaper colours",
                note = "Off by default, so Matumizi keeps its own green. Needs Android 12 or newer.",
                checked = settings.dynamicColor,
                onChange = { vm.setDynamicColor(it) }
            )
        }

        SettingsCard("Vibration") {
            VibrationSection()
        }

        SettingsCard("Monthly budget") {
            OutlinedTextField(
                value = budgetText,
                onValueChange = { budgetText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Budget") },
                prefix = { Text("Ksh ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { vm.setBudget(budgetText) })
            )
            TextButton(onClick = { vm.setBudget(budgetText) }) { Text("Save budget") }
            Note("Leave it empty for no budget.")
        }

        SettingsCard("Messages") {
            OutlinedTextField(
                value = sendersText,
                onValueChange = { sendersText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Listen to these senders") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { vm.setSenders(sendersText) })
            )
            TextButton(onClick = { vm.setSenders(sendersText) }) { Text("Save senders") }
            Note("Separate names with commas. Texts from anyone else are ignored and never stored.")

            Text("Import older M-Pesa texts from your inbox", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(onClick = { vm.importInbox(7) }, label = { Text("Last 7 days") }, enabled = !importing)
                AssistChip(onClick = { vm.importInbox(30) }, label = { Text("30 days") }, enabled = !importing)
                AssistChip(onClick = { vm.importInbox(90) }, label = { Text("90 days") }, enabled = !importing)
                // "Everything" reads the whole inbox, so it asks first.
                AssistChip(onClick = { confirmEverything = true }, label = { Text("Everything") }, enabled = !importing)
            }
            if (importing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Note("Reading your texts. This can take a few seconds.")
            }
            Note("Imported payments are not asked about. Open them from Home to add a reason.")
        }

        SettingsCard("Backup") {
            val saved = if (settings.lastBackupAt == 0L) {
                "No backup yet. Your reasons exist only on this phone."
            } else {
                val n = settings.lastBackupCount
                val noun = if (n == 1) "payment" else "payments"
                "Last backup: " + Fmt.longDate(settings.lastBackupAt) + " · " + n + " " + noun
            }
            Text(saved, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onBackup) { Text("Back up now") }
                OutlinedButton(onClick = onRestore) { Text("Restore") }
            }
            Note(
                "Saves your payments, reasons, budget and the text of each M-Pesa message to one file. " +
                    "Keep it in Drive or send it to yourself, so a lost or reset phone does not take your reasons with it."
            )
            Note(
                "The file is plain text and anyone who opens it can read it, so keep it private. " +
                    "Restore only adds what is missing. It never overwrites anything you have changed on this phone."
            )
        }

        SettingsCard("Your data") {
            Button(onClick = onExport) { Text("Export to CSV") }
            Note("Opens a spreadsheet file you can keep or open in Excel or Sheets.")
            TextButton(
                onClick = { confirmClear = true },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) { Text("Delete all saved payments") }
            Note("Everything is stored only on this phone. Nothing is sent anywhere.")
        }

        SettingsCard("Last text Matumizi saw") {
            val seen = if (settings.lastSmsAt == 0L) {
                "None yet. Try Send a test payment, or wait for your next M-Pesa message."
            } else {
                Fmt.longDate(settings.lastSmsAt) + " from " + settings.lastSmsSender.ifEmpty { "an unknown sender" } +
                    "\n" + settings.lastSmsOutcome
            }
            Text(seen, style = MaterialTheme.typography.bodyMedium)
            Note("If your M-Pesa messages show up here as ignored because of the sender, add that sender name above.")
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Delete everything?") },
            text = {
                Text(
                    "This removes every payment and reason saved in Matumizi on this phone. " +
                        "Your M-Pesa messages are not touched. If you may want your reasons back, press Cancel and use Back up now first."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.clearAll()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }

    if (confirmEverything) {
        AlertDialog(
            onDismissRequest = { confirmEverything = false },
            title = { Text("Import every M-Pesa text?") },
            text = {
                Text(
                    "Matumizi will read all the M-Pesa texts in your inbox, which can take a few seconds. " +
                        "Payments that are already saved are skipped, and imported ones are not asked about."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmEverything = false
                    vm.importInbox(null)
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { confirmEverything = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), colors = plainCardColors()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun StatusLine(label: String, ok: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(
            if (ok) "On" else "Off",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        )
    }
}

@Composable
private fun SwitchRow(title: String, note: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** How long each tap of "Try the taps" is left to be felt before the next one, so the three can be told apart. */
private const val TRY_GAP_MS = 700L

/**
 * Whether Matumizi's small taps can be felt on this phone, and a way to try them. Whether a tap is felt is up to the
 * phone, so when nothing is felt this says what the phone reports and opens its sound settings.
 */
@Composable
private fun VibrationSection() {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var feel by remember { mutableStateOf(readTouchFeel(context)) }
    // The phone's settings are changed on another screen, so look again each time Matumizi comes back to the front.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { feel = readTouchFeel(context) }
    // The tap that is being played right now, named so it can be matched to what the hand felt. Null when none is.
    var playing by remember { mutableStateOf<String?>(null) }

    StatusLine("Touch vibration", feel == TouchFeel.ON)
    Note(
        when (feel) {
            TouchFeel.ON ->
                "Your phone allows touch vibration, so Matumizi's small taps (a payment arriving, the ring turning " +
                    "over) can be felt. How strong they are is up to your phone."
            TouchFeel.SWITCHED_OFF ->
                "Your phone has touch vibration switched off, so it blocks every tap. Open Sound settings and " +
                    "switch on Touch interactions or Vibration feedback."
            TouchFeel.BATTERY_SAVER ->
                "Battery saver is on, and many phones switch touch vibration off while it is. Turn battery saver " +
                    "off to feel the taps."
            TouchFeel.NO_MOTOR ->
                "This device does not report a vibration motor, so there is nothing to feel the taps with."
        }
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = {
                scope.launch {
                    playing = "Light tap"
                    haptics.light()
                    delay(TRY_GAP_MS)
                    playing = "Medium tap"
                    haptics.medium()
                    delay(TRY_GAP_MS)
                    playing = "Firm press"
                    haptics.firm()
                    delay(TRY_GAP_MS)
                    playing = null
                }
            },
            enabled = playing == null
        ) { Text("Try the taps") }
        OutlinedButton(
            onClick = {
                try {
                    context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS))
                } catch (e: ActivityNotFoundException) {
                    // A phone with no sound settings screen has nothing to open; the note above says what to look for.
                }
            }
        ) { Text("Sound settings") }
    }
    Note(
        playing
            ?: ("Plays three taps in turn: light, medium, then firm. If you feel none, raise the vibration " +
                "intensity for touches in Sound settings.")
    )
}
