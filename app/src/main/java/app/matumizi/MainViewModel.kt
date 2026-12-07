package app.matumizi

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import app.matumizi.core.Backup
import app.matumizi.core.BackupNudge
import app.matumizi.core.CatchUp
import app.matumizi.core.Csv
import app.matumizi.core.Kind
import app.matumizi.core.Money
import app.matumizi.core.MpesaParser
import app.matumizi.core.Period
import app.matumizi.core.Restore
import app.matumizi.core.SafeToSpend
import app.matumizi.core.Search
import app.matumizi.core.Stats
import app.matumizi.data.AppDb
import app.matumizi.data.Capture
import app.matumizi.data.InboxImporter
import app.matumizi.data.Prefs
import app.matumizi.data.SettingsState
import app.matumizi.data.TxEntity
import app.matumizi.data.toBackupMemory
import app.matumizi.data.toBackupRow
import app.matumizi.data.toEntity
import app.matumizi.notify.Notifier
import app.matumizi.ui.Fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** A payment that was just deleted, kept briefly so Undo can put it back. */
data class DeletedPayment(val row: TxEntity)

/** The payments of one calendar day, with that day's spending. */
data class DayGroup(val date: LocalDate, val label: String, val spent: Long, val items: List<TxEntity>)

/** Everything the Home and Insights screens show for the chosen period. */
data class HomeState(
    val loaded: Boolean = false,
    val groups: List<DayGroup> = emptyList(),
    val spent: Long = 0L,
    val moneyIn: Long = 0L,
    val perDay: Long = 0L,
    val count: Int = 0,
    val missing: Int = 0,
    val monthSpent: Long = 0L,
    /** Today's date and spending, whatever period is chosen: the ring on Home is always about today. */
    val today: LocalDate = LocalDate.of(1970, 1, 1),
    val todaySpent: Long = 0L,
    /** What is safe to spend today; null until the first load. */
    val safe: SafeToSpend.Result? = null,
    /** Monthly budget spread evenly over the days of the month; 0 when no budget is set. */
    val planPerDay: Long = 0L,
    val days: List<Pair<LocalDate, Long>> = emptyList(),
    val categories: List<Pair<String, Long>> = emptyList(),
    val labels: List<Triple<String, Long, Int>> = emptyList(),
    /** What the person said it was for (top reasons by spend) and the spend that still has no reason. */
    val reasons: List<Triple<String, Long, Int>> = emptyList(),
    val unexplained: Long = 0L,
    val totalRows: Int = 0,
    /** Home suggests a backup: there are typed reasons worth keeping and no recent backup. */
    val backupDue: Boolean = false,
    /** True while something is typed in the search box; [matchCount] and [matchSpent] describe the list shown. */
    val searching: Boolean = false,
    val matchCount: Int = 0,
    val matchSpent: Long = 0L
)

data class PermState(
    val sms: Boolean = false,
    val readSms: Boolean = false,
    val notifications: Boolean = false
) {
    /** Real-time capture needs both: reading new texts and showing the pop-up. */
    val ready: Boolean get() = sms && notifications
}

/** The two ways Home narrows its list, besides the period. */
private data class Filters(val onlyMissing: Boolean, val query: String)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val context: Context = application.applicationContext
    private val db = AppDb.get(context)
    private val prefs = Prefs(context)
    private val zone: ZoneId = ZoneId.systemDefault()

    private val _period = MutableStateFlow(Period.MONTH)
    val period: StateFlow<Period> = _period.asStateFlow()

    private val _onlyMissing = MutableStateFlow(false)
    val onlyMissing: StateFlow<Boolean> = _onlyMissing.asStateFlow()

    /** What is typed in Home's search box; blank means no search. */
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val filters = combine(_onlyMissing, _query) { missing, text -> Filters(missing, text) }

    /** True while old texts are being imported, so Settings can show it and ignore a second tap. */
    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    private val _settings = MutableStateFlow(prefs.read())
    val settings: StateFlow<SettingsState> = _settings.asStateFlow()

    private val _perms = MutableStateFlow(PermState())
    val perms: StateFlow<PermState> = _perms.asStateFlow()

    /** null = no editor open, 0 = adding cash spending, anything else = editing that payment. */
    private val _editing = MutableStateFlow<Long?>(null)
    val editing: StateFlow<Long?> = _editing.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** Payments just deleted; the screen shows "Payment deleted" with an Undo button for each. */
    private val _deleted = MutableSharedFlow<DeletedPayment>(extraBufferCapacity = 4)
    val deleted: SharedFlow<DeletedPayment> = _deleted.asSharedFlow()

    private val tick = MutableStateFlow(System.currentTimeMillis())

    val home: StateFlow<HomeState> =
        combine(db.tx().observeAll(), _period, filters, tick, _settings) { list, period, filter, now, settings ->
            val typedReasons = list.count { it.source != "test" && it.reasonSource == "user" }
            buildHome(list, period, filter.onlyMissing, filter.query, now, settings.budgetCents).copy(
                backupDue = BackupNudge.due(typedReasons, settings.lastBackupAt, settings.backupSnoozeUntil, now)
            )
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    // Settings also change from the SMS receiver (the "last message seen" line), so listen for it.
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _settings.value = prefs.read()
    }

    init {
        prefs.raw.registerOnSharedPreferenceChangeListener(prefsListener)
        refreshPermissions()
    }

    override fun onCleared() {
        prefs.raw.unregisterOnSharedPreferenceChangeListener(prefsListener)
    }

    // ---- what the screens show ----

    private fun buildHome(
        all: List<TxEntity>,
        period: Period,
        missingOnly: Boolean,
        query: String,
        now: Long,
        budgetCents: Long
    ): HomeState {
        val (from, to) = Stats.rangeMillis(period, now, zone)
        val inPeriod = Stats.inRange(all, from, to)
        val words = query.trim()
        val searching = words.isNotEmpty()
        val matched = if (searching) inPeriod.filter { Search.matches(words, searchFields(it)) } else inPeriod
        val shown = if (missingOnly) matched.filter { Stats.needsReason(it) } else matched
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val groups = Stats.groupByDay(shown, zone).map { (date, items) ->
            DayGroup(date, Fmt.dayLabel(date, today), Stats.total(items), items)
        }
        val spent = Stats.total(inPeriod)
        val dayCount = Stats.dayCount(period, now, zone, all.minOfOrNull { it.time })
        val (monthFrom, monthTo) = Stats.rangeMillis(Period.MONTH, now, zone)
        val (todayFrom, todayTo) = Stats.rangeMillis(Period.TODAY, now, zone)
        val monthSpent = Stats.total(Stats.inRange(all, monthFrom, monthTo))
        val todaySpent = Stats.total(Stats.inRange(all, todayFrom, todayTo))
        return HomeState(
            loaded = true,
            groups = groups,
            spent = spent,
            moneyIn = Stats.totalIn(inPeriod),
            perDay = if (dayCount > 0) spent / dayCount else 0L,
            count = inPeriod.count { Stats.spentCents(it) != 0L },
            missing = inPeriod.count { Stats.needsReason(it) },
            monthSpent = monthSpent,
            today = today,
            todaySpent = todaySpent,
            safe = SafeToSpend.compute(budgetCents, monthSpent, todaySpent, today),
            planPerDay = if (budgetCents > 0L) budgetCents / today.lengthOfMonth() else 0L,
            days = Stats.lastDays(all, 14, now, zone),
            categories = Stats.byCategory(inPeriod),
            labels = Stats.byLabel(inPeriod).take(8),
            reasons = Stats.byReason(inPeriod).take(6),
            unexplained = Stats.unexplained(inPeriod),
            totalRows = all.size,
            searching = searching,
            matchCount = shown.size,
            matchSpent = Stats.total(shown)
        )
    }

    /** The text of a payment that the search box looks through. */
    private fun searchFields(t: TxEntity): List<String> = listOf(
        t.counterparty,
        t.reason,
        Stats.categoryOf(t),
        t.account,
        t.receipt,
        Kind.fromName(t.kind).label,
        Money.format(t.amountCents),
        Money.plain(t.amountCents)
    )

    fun setPeriod(period: Period) {
        _period.value = period
    }

    fun toggleMissingOnly() {
        _onlyMissing.value = !_onlyMissing.value
    }

    fun setQuery(text: String) {
        _query.value = text
    }

    // ---- editing a payment ----

    fun openEditor(id: Long) {
        _editing.value = id
    }

    fun openNew() {
        _editing.value = 0L
    }

    fun closeEditor() {
        _editing.value = null
    }

    suspend fun loadTx(id: Long): TxEntity? = withContext(Dispatchers.IO) { db.tx().get(id) }

    suspend fun suggestionsFor(tx: TxEntity?): List<String> =
        withContext(Dispatchers.IO) { Capture.suggestionsFor(context, tx) }

    fun saveEdit(id: Long, reason: String, category: String, counted: Boolean) {
        _editing.value = null
        viewModelScope.launch(Dispatchers.IO) {
            Capture.saveReason(context, id, reason, category, counted)
        }
    }

    /** Returns false (and keeps the editor open) when the amount is not a positive number. */
    fun addManual(amountText: String, payee: String, reason: String, category: String): Boolean {
        val cents = Money.parseCents(amountText)
        if (cents == null || cents <= 0L) return false
        _editing.value = null
        viewModelScope.launch(Dispatchers.IO) {
            Capture.addManual(context, cents, payee, reason, category)
        }
        return true
    }

    /** Deletes at once and offers Undo, instead of asking "are you sure?" first. */
    fun deleteTx(id: Long) {
        _editing.value = null
        viewModelScope.launch(Dispatchers.IO) {
            val row = db.tx().get(id)
            db.tx().delete(id)
            Notifier.cancel(context, id)
            if (row != null) _deleted.tryEmit(DeletedPayment(row))
        }
    }

    /** Puts a just-deleted payment back, with the reason and category it had. */
    fun undoDelete(payment: DeletedPayment) {
        viewModelScope.launch(Dispatchers.IO) {
            db.tx().insert(payment.row)
        }
    }

    // ---- settings ----

    fun setAutoFill(on: Boolean) {
        prefs.autoFill = on
        _settings.value = prefs.read()
    }

    fun setAskIncoming(on: Boolean) {
        prefs.askIncoming = on
        _settings.value = prefs.read()
    }

    fun setDynamicColor(on: Boolean) {
        prefs.dynamicColor = on
        _settings.value = prefs.read()
    }

    fun setShowLeftToday(on: Boolean) {
        prefs.showLeftToday = on
        _settings.value = prefs.read()
    }

    /** "Not now" on Home's backup suggestion hides it for a week. */
    fun snoozeBackupNudge() {
        prefs.backupSnoozeUntil = System.currentTimeMillis() + BackupNudge.SNOOZE_MS
        _settings.value = prefs.read()
    }

    /** An empty box clears the budget. */
    fun setBudget(text: String) {
        val cents = if (text.isBlank()) 0L else Money.parseCents(text)
        if (cents == null) {
            say("Type the budget as a number, for example 10000.")
            return
        }
        prefs.budgetCents = cents
        _settings.value = prefs.read()
        say(if (cents == 0L) "Budget cleared." else "Monthly budget set to ${Money.format(cents)}.")
    }

    fun setSenders(text: String) {
        prefs.senders = text.trim()
        _settings.value = prefs.read()
        say(if (text.isBlank()) "Matumizi will read texts from every sender." else "Senders saved.")
    }

    // ---- permissions ----

    fun refreshPermissions() {
        fun granted(permission: String) =
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

        val notificationsOn =
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || granted(Manifest.permission.POST_NOTIFICATIONS)) &&
                NotificationManagerCompat.from(context).areNotificationsEnabled()
        _perms.value = PermState(
            sms = granted(Manifest.permission.RECEIVE_SMS),
            readSms = granted(Manifest.permission.READ_SMS),
            notifications = notificationsOn
        )
    }

    fun onResume() {
        tick.value = System.currentTimeMillis()
        refreshPermissions()
        _settings.value = prefs.read()
        catchUp()
    }

    // ---- catching up on missed texts ----

    private var catchingUp = false

    /**
     * Reads recent texts again, quietly, so a payment that arrived while the phone had Matumizi asleep is
     * not lost. Payments already saved are skipped by receipt code. It runs when the app comes to the
     * front, at most every few minutes, and only if the app may read texts and has saved a payment before.
     */
    private fun catchUp() {
        val now = System.currentTimeMillis()
        if (catchingUp || _importing.value || !_perms.value.readSms) return
        if (!CatchUp.due(prefs.lastCatchUpAt, now)) return
        catchingUp = true
        prefs.lastCatchUpAt = now
        viewModelScope.launch {
            try {
                val since = CatchUp.since(db.tx().latestSmsTime(), now)
                if (since != null) {
                    val note = CatchUp.openMessage(InboxImporter.import(context, since).added)
                    if (note != null) say(note)
                }
            } catch (e: Exception) {
                // Nothing to tell anyone: the Import buttons in Settings still work if this keeps failing.
            } finally {
                catchingUp = false
            }
        }
    }

    // ---- pulling Home down to look for missed payments ----

    private val _looking = MutableStateFlow(false)

    /** True while a pull on Home is reading the inbox, so the ring can show that it is looking. */
    val looking: StateFlow<Boolean> = _looking.asStateFlow()

    /**
     * What pulling the ring down does: read recent texts again right now, whatever the quiet scan did a minute ago.
     * Unlike that quiet scan it always answers, because someone who pulled asked a question.
     */
    fun pullToCatchUp() {
        if (_looking.value || catchingUp || _importing.value) return
        if (!_perms.value.readSms) {
            say("Allow access to your texts first (the Allow access button).")
            return
        }
        _looking.value = true
        catchingUp = true // keeps the quiet scan from starting on top of this one
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            try {
                val since = CatchUp.since(db.tx().latestSmsTime(), now)
                if (since == null) {
                    say(CatchUp.NOTHING_SAVED_MESSAGE)
                } else {
                    // A text provider that hangs must not leave the ring looking for ever.
                    val added = withTimeoutOrNull(LOOK_LIMIT_MS) { InboxImporter.import(context, since).added }
                    say(if (added == null) CatchUp.TOO_SLOW_MESSAGE else CatchUp.pullMessage(added))
                }
                prefs.lastCatchUpAt = now
            } catch (e: SecurityException) {
                say("Android did not allow reading your texts. Check the SMS permission.")
            } catch (e: Exception) {
                say(CatchUp.TOO_SLOW_MESSAGE)
            } finally {
                catchingUp = false
                _looking.value = false
            }
        }
    }

    // ---- data tools ----

    fun importInbox(days: Int?) {
        if (_importing.value) return // a scan is already running; another tap would only repeat it
        if (!_perms.value.readSms) {
            say("Allow access to your texts first (the Allow access button).")
            return
        }
        _importing.value = true
        viewModelScope.launch {
            val since = if (days == null) 0L else System.currentTimeMillis() - days * DAY_MS
            try {
                val result = InboxImporter.import(context, since)
                say(
                    when {
                        result.found == 0 -> "No M-Pesa payment messages found for that period."
                        result.added == 0 -> "Found ${result.found} payments; all were already saved."
                        else -> "Added ${result.added} payments (found ${result.found})."
                    }
                )
            } catch (e: SecurityException) {
                say("Android did not allow reading your texts. Check the SMS permission.")
            } catch (e: Exception) {
                say("Import failed: ${e.message}")
            } finally {
                _importing.value = false
            }
        }
    }

    fun exportTo(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val rows = db.tx().all()
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: throw IOException("Could not open the file")
                stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write("﻿") // lets Excel read the file as UTF-8
                    writer.write(Csv.line(CSV_HEADER))
                    writer.write("\r\n")
                    for (tx in rows) {
                        writer.write(Csv.line(csvRow(tx)))
                        writer.write("\r\n")
                    }
                }
                say("Exported ${rows.size} payments.")
            } catch (e: Exception) {
                say("Export failed: ${e.message}")
            }
        }
    }

    // ---- backup and restore ----

    /** Writes every payment, reason and payee memory to the file the person picked. */
    fun backupTo(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val rows = db.tx().all().filter { it.source != "test" }.map { it.toBackupRow() }
                val memories = db.memory().all().map { it.toBackupMemory() }
                val now = System.currentTimeMillis()
                val text = Backup.encode(
                    Backup.Contents(now, rows, memories, Backup.Settings(prefs.budgetCents, prefs.senders))
                )
                // Check that the restore code can read what is about to be written, so a file that could not
                // be restored is never saved as a backup.
                check(Backup.decode(text).rows.size == rows.size) { "the backup could not be checked" }
                val stream = context.contentResolver.openOutputStream(uri, "wt")
                    ?: throw IOException("Could not open the file")
                stream.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
                prefs.lastBackupAt = now
                prefs.lastBackupCount = rows.size
                _settings.value = prefs.read()
                say("Backed up ${rows.size} payments.")
            } catch (e: Exception) {
                say("Backup failed: ${e.message}")
            }
        }
    }

    /** Adds back what a backup file has and this phone lacks. Nothing already on the phone is overwritten. */
    fun restoreFrom(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val contents = Backup.decode(readBackupText(uri))
                val local = db.tx().all()
                val byReceipt = local.associateBy { it.receipt }
                val plan = Restore.plan(local.map { it.toBackupRow() }, contents.rows)
                val memories = Restore.memories(db.memory().all().map { it.toBackupMemory() }, contents.memories)
                db.withTransaction {
                    for (row in plan.insert) db.tx().insert(row.toEntity())
                    for (row in plan.fill) {
                        val mine = byReceipt[row.receipt] ?: continue
                        db.tx().update(
                            mine.copy(
                                reason = row.reason,
                                reasonSource = row.reasonSource,
                                category = row.category,
                                counted = row.counted
                            )
                        )
                    }
                    for (memory in memories) db.memory().upsert(memory.toEntity())
                }
                val merged = Restore.settings(Backup.Settings(prefs.budgetCents, prefs.senders), contents.settings)
                prefs.budgetCents = merged.budgetCents
                prefs.senders = merged.senders
                _settings.value = prefs.read()
                say(restoreSummary(plan.insert.size, plan.fill.size, contents.unreadable))
            } catch (e: Backup.BackupException) {
                say(e.message ?: "That file could not be restored.")
            } catch (e: Exception) {
                say("Restore failed: ${e.message}")
            }
        }
    }

    private fun restoreSummary(added: Int, filled: Int, unreadable: Int): String {
        val parts = mutableListOf<String>()
        if (added > 0) parts.add(if (added == 1) "1 payment added" else "$added payments added")
        if (filled > 0) parts.add(if (filled == 1) "1 reason filled in" else "$filled reasons filled in")
        var text = if (parts.isEmpty()) {
            "Nothing to restore: everything in that backup is already here."
        } else {
            "Restored: " + parts.joinToString(", ") + "."
        }
        if (unreadable > 0) text += " $unreadable entries in the file could not be read."
        return text
    }

    private fun readBackupText(uri: Uri): String {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Could not open the file")
        return input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = stream.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                if (out.size() > MAX_BACKUP_BYTES) {
                    throw Backup.BackupException("That file is too big to be a Matumizi backup.")
                }
            }
            String(out.toByteArray(), Charsets.UTF_8)
        }
    }

    /** Sends the app a made-up M-Pesa text so you can see and try the pop-up. It is never counted. */
    fun sendTest() {
        if (!Notifier.canNotify(context)) {
            say("Notifications are off for Matumizi. Allow them first.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val stamp = ZonedDateTime.ofInstant(Instant.ofEpochMilli(now), MpesaParser.ZONE)
                .format(DateTimeFormatter.ofPattern("d/M/yy 'at' h:mm a", Locale.ENGLISH))
            val code = "TEST" + (now % 1_000_000L).toString().padStart(6, '0')
            val body = "$code Confirmed. Ksh150.00 paid to TEST KIOSK. on $stamp. " +
                "New M-PESA balance is Ksh1,000.00. Transaction cost, Ksh0.00."
            Capture.onSms(context, "MPESA", body, now, test = true)
            say("Test payment sent. Pull down your notifications to see it.")
        }
    }

    fun clearAll() {
        viewModelScope.launch(Dispatchers.IO) {
            db.tx().clear()
            db.memory().clear()
            NotificationManagerCompat.from(context).cancelAll()
            say("All saved payments were deleted.")
        }
    }

    private fun say(text: String) {
        _messages.tryEmit(text)
    }

    private fun csvRow(t: TxEntity): List<String> {
        val moment = Instant.ofEpochMilli(t.time).atZone(zone)
        val out = if (t.direction < 0) t.amountCents else 0L
        val into = if (t.direction > 0) t.amountCents else 0L
        return listOf(
            moment.toLocalDate().toString(),
            moment.toLocalTime().withSecond(0).withNano(0).toString(),
            t.receipt,
            Kind.fromName(t.kind).label,
            Csv.safe(t.counterparty),
            Csv.safe(t.account),
            plainAmount(out),
            plainAmount(t.feeCents),
            plainAmount(into),
            Csv.safe(t.reason),
            Stats.categoryOf(t),
            if (t.counted) "yes" else "no",
            t.balanceCents?.let { plainAmount(it) } ?: ""
        )
    }

    private fun plainAmount(cents: Long): String {
        val sign = if (cents < 0) "-" else ""
        val c = abs(cents)
        return sign + (c / 100) + "." + (c % 100).toString().padStart(2, '0')
    }

    private companion object {
        const val DAY_MS = 24L * 60 * 60 * 1000

        /** The longest a pull on Home waits for the inbox before it gives up and says so. */
        const val LOOK_LIMIT_MS = 12_000L

        /** A real backup is a few megabytes at most; anything bigger is not one. */
        const val MAX_BACKUP_BYTES = 50 * 1024 * 1024

        val CSV_HEADER = listOf(
            "Date", "Time", "Receipt", "Type", "Name", "Account", "Money out (Ksh)", "Fee (Ksh)",
            "Money in (Ksh)", "Reason", "Category", "Counted as spending", "Balance after (Ksh)"
        )
    }
}
