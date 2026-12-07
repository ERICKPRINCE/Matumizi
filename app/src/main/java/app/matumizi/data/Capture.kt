package app.matumizi.data

import android.content.Context
import app.matumizi.core.AskPolicy
import app.matumizi.core.AutoFill
import app.matumizi.core.Describe
import app.matumizi.core.Kind
import app.matumizi.core.LeftToday
import app.matumizi.core.MpesaParser
import app.matumizi.core.ParsedTx
import app.matumizi.core.Payee
import app.matumizi.core.Reasons
import app.matumizi.core.Senders
import app.matumizi.core.Suggestions
import app.matumizi.notify.Notifier
import java.time.ZoneId
import java.util.UUID

/**
 * Everything that happens to a payment after its text arrives: read it, save it, and ask the person
 * what it was for. Used by the SMS receiver, the notification buttons, the inbox import and the app.
 */
object Capture {
    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun entityFrom(p: ParsedTx, source: String, raw: String, fallbackTime: Long): TxEntity = TxEntity(
        receipt = p.receipt,
        time = p.timeMillis ?: fallbackTime,
        kind = p.kind.name,
        direction = p.kind.direction,
        amountCents = p.amountCents,
        feeCents = p.feeCents,
        counterparty = p.counterparty,
        account = p.account,
        counted = p.kind.counted,
        balanceCents = p.balanceCents,
        source = source,
        raw = raw.take(1000)
    )

    /** Called for every incoming text. [test] is the "send a test payment" button in Settings. */
    suspend fun onSms(context: Context, sender: String, body: String, smsTime: Long, test: Boolean = false) {
        val app = context.applicationContext
        val prefs = Prefs(app)
        val now = if (smsTime > 0L) smsTime else System.currentTimeMillis()

        if (!test && !Senders.allowed(prefs.senders, sender)) {
            prefs.recordSms(sender, "Ignored: sender is not in your list")
            return
        }
        val parsed = MpesaParser.parse(body, now)
        if (parsed == null) {
            prefs.recordSms(sender, "Ignored: not an M-Pesa payment message")
            return
        }

        val db = AppDb.get(app)
        var tx = entityFrom(parsed, if (test) "test" else "live", body, now)
        // A test payment is saved so you can answer it, but never counted in your spending.
        if (test) tx = tx.copy(counted = false)

        val rowId = db.tx().insert(tx)
        if (rowId < 0L) {
            prefs.recordSms(sender, "Already saved: ${parsed.receipt}")
            return
        }
        tx = tx.copy(id = rowId)

        val kind = Kind.fromName(tx.kind)
        val title = Describe.title(kind, tx.amountCents, tx.counterparty)
        if (!AskPolicy.shouldAsk(kind, tx.counted, prefs.askIncoming, force = test)) {
            prefs.recordSms(sender, "Saved: $title")
            return
        }

        if (prefs.autoFill && !test) {
            val memory = db.memory().get(Payee.key(tx.counterparty))
            if (memory != null && AutoFill.shouldFill(memory.streak, memory.lastReason)) {
                tx = tx.copy(reason = memory.lastReason, category = memory.lastCategory, reasonSource = "auto")
                db.tx().update(tx)
                Notifier.showForTx(app, tx, emptyList(), autoFilled = true, budgetLine = leftTodayFor(app, tx))
                prefs.recordSms(sender, "Saved: $title (reason filled in: ${memory.lastReason})")
                return
            }
        }

        Notifier.showForTx(app, tx, suggestionsFor(app, tx), budgetLine = leftTodayFor(app, tx))
        prefs.recordSms(sender, "Saved: $title (asked for a reason)")
    }

    /**
     * The "Ksh 136 left today" line for a payment's pop-up, worked out from everything saved so far
     * (so it already includes this payment). Null when it is switched off, there is no monthly budget,
     * or the payment is not spending. The made-up test payment is shown as if it counted, so the
     * "Send a test payment" button shows what the line will look like.
     */
    suspend fun leftTodayFor(context: Context, tx: TxEntity): String? {
        val app = context.applicationContext
        val prefs = Prefs(app)
        val isTest = tx.source == "test"
        if (!prefs.showLeftToday || tx.direction >= 0 || (!tx.counted && !isTest)) return null
        return try {
            val saved = AppDb.get(app).tx().all()
            val rows = if (isTest) saved.filter { it.id != tx.id } + tx.copy(counted = true) else saved
            LeftToday.line(prefs.budgetCents, rows, System.currentTimeMillis(), ZoneId.systemDefault())
        } catch (e: Exception) {
            // The pop-up matters more than this extra line, so a failure here only means the line is left out.
            null
        }
    }

    /**
     * Stores the reason for a payment, and remembers it for the payee so that a reason given twice
     * in a row is filled in automatically next time.
     *
     * @param category null leaves the category as it was; "" means "work it out from the reason"
     * @param counted null leaves the "counts as spending" switch as it was
     * @param fromNotification true when answered from the pop-up, so a short "Saved" note replaces it
     */
    suspend fun saveReason(
        context: Context,
        id: Long,
        reason: String,
        category: String? = null,
        counted: Boolean? = null,
        fromNotification: Boolean = false
    ): TxEntity? {
        val app = context.applicationContext
        val db = AppDb.get(app)
        val old = db.tx().get(id) ?: return null

        val clean = Reasons.clean(reason)
        val reasonChanged = !clean.equals(old.reason, ignoreCase = true)
        val updated = old.copy(
            reason = clean,
            reasonSource = if (clean.isEmpty()) "" else "user",
            category = category ?: old.category,
            counted = counted ?: old.counted
        )
        db.tx().update(updated)

        val key = Payee.key(old.counterparty)
        if (clean.isNotEmpty() && key.isNotEmpty()) {
            val previous = db.memory().get(key)
            val now = System.currentTimeMillis()
            if (reasonChanged) {
                val streak = AutoFill.nextStreak(previous?.lastReason, previous?.streak ?: 0, clean)
                db.memory().upsert(PayeeMemory(key, clean, updated.category, streak, now))
            } else if (previous != null && previous.lastCategory != updated.category) {
                db.memory().upsert(previous.copy(lastCategory = updated.category, updated = now))
            }
        }

        if (fromNotification) Notifier.showSaved(app, updated) else Notifier.cancel(app, id)
        return updated
    }

    /** Adds spending that has no M-Pesa message, such as cash. Returns the new row id. */
    suspend fun addManual(
        context: Context,
        amountCents: Long,
        payee: String,
        reason: String,
        category: String
    ): Long {
        val db = AppDb.get(context.applicationContext)
        val cleanReason = Reasons.clean(reason)
        val tx = TxEntity(
            receipt = "MANUAL-" + UUID.randomUUID().toString().replace("-", "").take(10).uppercase(),
            time = System.currentTimeMillis(),
            kind = Kind.MANUAL.name,
            direction = -1,
            amountCents = amountCents,
            counterparty = payee.trim().ifEmpty { "Cash" },
            category = category,
            reason = cleanReason,
            reasonSource = if (cleanReason.isEmpty()) "" else "user",
            source = "manual"
        )
        return db.tx().insert(tx)
    }

    /** The one-tap reasons to offer for a payment: this payee's usual ones, then recent common ones. */
    suspend fun suggestionsFor(context: Context, tx: TxEntity?): List<String> {
        val dao = AppDb.get(context.applicationContext).tx()
        val payee = tx?.counterparty?.trim().orEmpty()
        val forPayee = if (payee.isNotEmpty()) dao.topReasonsFor(payee, 3) else emptyList()
        val recent = dao.topReasons(System.currentTimeMillis() - 60 * DAY_MS, 3)
        return Suggestions.pick(forPayee, recent, 2)
    }
}
