@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.matumizi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.matumizi.MainViewModel
import app.matumizi.core.Categories
import app.matumizi.core.Categorizer
import app.matumizi.core.Describe
import app.matumizi.core.Kind
import app.matumizi.core.Money
import app.matumizi.data.TxEntity
import kotlinx.coroutines.delay

/**
 * The editor for one payment, filling the screen: type or tap a reason, change its category, switch counting off,
 * or delete it. With [id] = 0 it adds cash spending instead. It opens straight into the reason box when you tap
 * the notification.
 *
 * It does not draw its own card or background: [EditorHost] grows the card out of the row and draws it behind this.
 *
 * @param open false once the editor has been closed and the card is on its way back, so the keyboard can go first
 * @param opened true once the card has finished growing, which is when the cursor moves into the box
 * @param onClose leaves without saving
 */
@Composable
fun EditorForm(vm: MainViewModel, id: Long, open: Boolean, opened: Boolean, onClose: () -> Unit) {
    val isNew = id == 0L
    var tx by remember(id) { mutableStateOf<TxEntity?>(null) }
    var ready by remember(id) { mutableStateOf(isNew) }
    var reason by remember(id) { mutableStateOf("") }
    var category by remember(id) { mutableStateOf("") }
    var counted by remember(id) { mutableStateOf(true) }
    var amount by remember(id) { mutableStateOf("") }
    var payee by remember(id) { mutableStateOf("") }
    var amountError by remember(id) { mutableStateOf(false) }
    var suggestions by remember(id) { mutableStateOf<List<String>>(emptyList()) }
    val reasonFocus = remember { FocusRequester() }
    val amountFocus = remember { FocusRequester() }
    val focus = LocalFocusManager.current

    LaunchedEffect(id) {
        if (isNew) {
            suggestions = vm.suggestionsFor(null)
        } else {
            val loaded = vm.loadTx(id)
            if (loaded == null) {
                vm.closeEditor()
                return@LaunchedEffect
            }
            tx = loaded
            reason = loaded.reason
            category = loaded.category
            counted = loaded.counted
            suggestions = vm.suggestionsFor(loaded)
        }
        ready = true
    }

    // Put the cursor where typing starts, once the card has finished growing so the keyboard does not fight the
    // movement: on the amount for new cash spending, on the reason for a payment that already has its amount.
    LaunchedEffect(ready, opened, open) {
        if (ready && opened && open) {
            delay(60)
            try {
                if (isNew) amountFocus.requestFocus() else reasonFocus.requestFocus()
            } catch (e: Exception) {
                // The box was not on screen yet; the person can tap it.
            }
        }
    }

    // Let go of the keyboard the moment the editor starts to close, instead of leaving it up while the card shrinks.
    LaunchedEffect(open) {
        if (!open) focus.clearFocus()
    }

    if (!ready) return

    val current = tx
    val kind = if (current != null) Kind.fromName(current.kind) else Kind.MANUAL
    val title = when {
        isNew -> "Add cash spending"
        current != null -> Describe.title(kind, current.amountCents, current.counterparty)
        else -> ""
    }

    val save: () -> Unit = {
        if (isNew) {
            if (!vm.addManual(amount, payee, reason, category)) {
                // No usable amount yet: show the message and put the cursor back on that box.
                amountError = true
                try {
                    amountFocus.requestFocus()
                } catch (e: Exception) {
                    // The box was not on screen; the message under it still shows.
                }
            }
        } else {
            vm.saveEdit(id, reason, category, counted)
        }
    }

    // Everything sits inside the safe area, and shrinks above the keyboard when it comes up.
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Clear, contentDescription = "Close without saving")
            }
            Text(
                title,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Button(onClick = save) { Text("Save") }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (current != null) {
                Text(
                    details(current),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isNew) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = {
                        amount = it
                        amountError = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(amountFocus),
                    label = { Text("Amount") },
                    prefix = { Text("Ksh ") },
                    singleLine = true,
                    isError = amountError,
                    supportingText = if (amountError) {
                        { Text("Type an amount, for example 150") }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next)
                )
                OutlinedTextField(
                    value = payee,
                    onValueChange = { payee = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Paid to (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    )
                )
            }
            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(reasonFocus),
                label = { Text("What was it for?") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { save() })
            )
            if (suggestions.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    suggestions.forEach { text ->
                        SuggestionChip(onClick = { reason = text }, label = { Text(text) })
                    }
                }
            }

            Text("Category", style = MaterialTheme.typography.labelLarge)
            val guessed = Categorizer.resolve("", reason, current?.counterparty ?: payee, kind)
            // Wraps onto as many lines as it needs, so every category is visible without scrolling sideways.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = category.isEmpty(),
                    onClick = { category = "" },
                    label = { Text("Auto: $guessed") }
                )
                Categories.ALL.forEach { name ->
                    FilterChip(
                        selected = category == name,
                        onClick = { category = name },
                        label = { Text(name) }
                    )
                }
            }

            if (current == null || current.direction < 0) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Count in my spending",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(checked = counted, onCheckedChange = { counted = it })
                }
            }

            if (!isNew) {
                // Deletes at once; a message at the bottom offers Undo.
                TextButton(
                    onClick = { vm.deleteTx(id) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete this payment")
                }
            }
        }
    }
}

/** The small print under the title: when it happened, the fee, the balance afterwards, the receipt. */
private fun details(tx: TxEntity): String {
    val parts = mutableListOf<String>()
    parts.add(Fmt.longDate(tx.time))
    if (tx.feeCents > 0L) parts.add("Fee " + Money.format(tx.feeCents))
    tx.balanceCents?.let { parts.add("Balance " + Money.format(it)) }
    if (!tx.receipt.startsWith("MANUAL")) parts.add(tx.receipt)
    return parts.joinToString(" · ")
}
