package app.matumizi.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import app.matumizi.MainActivity
import app.matumizi.R
import app.matumizi.core.Describe
import app.matumizi.core.Kind
import app.matumizi.core.Money
import app.matumizi.data.TxEntity

/**
 * The pop-up that asks "what was it for?". It is a heads-up notification with:
 *  - a reply box (Android's inline reply), so you type the reason without opening the app, and
 *  - up to two one-tap buttons with your usual reasons for that payee.
 */
object Notifier {
    const val CHANNEL_ASK = "ask_reason"
    const val CHANNEL_QUIET = "quiet"

    const val ACTION_REPLY = "app.matumizi.action.REPLY"
    const val ACTION_QUICK = "app.matumizi.action.QUICK"
    const val EXTRA_TX_ID = "tx_id"
    const val EXTRA_REASON = "reason"
    const val KEY_REPLY = "reason_text"

    private const val ASK_TIMEOUT_MS = 24L * 60 * 60 * 1000
    private const val SAVED_TIMEOUT_MS = 6_000L

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        // High importance is what makes Android pop the notification up on screen. It is silent
        // because the text message itself already made a sound.
        val ask = NotificationChannel(
            CHANNEL_ASK,
            context.getString(R.string.channel_ask),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_ask_desc)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        val quiet = NotificationChannel(
            CHANNEL_QUIET,
            context.getString(R.string.channel_quiet),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_quiet_desc)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        manager.createNotificationChannels(listOf(ask, quiet))
    }

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Shows the pop-up for a payment.
     *
     * @param suggestions reasons offered as one-tap buttons (at most two are used)
     * @param autoFilled true when the reason was filled in from a repeated answer; the notification
     *   is then quiet and only offers a way to change it
     * @param budgetLine "Ksh 136 left today" or similar, shown in the notification's header line, which
     *   is visible both collapsed and expanded; null leaves it out
     */
    @SuppressLint("MissingPermission")
    fun showForTx(
        context: Context,
        tx: TxEntity,
        suggestions: List<String>,
        autoFilled: Boolean = false,
        budgetLine: String? = null
    ) {
        if (!canNotify(context)) return
        ensureChannels(context)
        val app = context.applicationContext
        val kind = Kind.fromName(tx.kind)
        val channel = if (autoFilled) CHANNEL_QUIET else CHANNEL_ASK

        val title = Describe.title(kind, tx.amountCents, tx.counterparty)
        val headline = when {
            autoFilled -> "Reason: ${tx.reason} (filled in for you)"
            tx.direction > 0 -> "What was this for? Reply here."
            else -> "What was it for? Reply here."
        }
        val details = details(tx)
        // The "left today" line is not repeated here: the header line already shows it when expanded.
        val bigText = listOfNotNull(headline, details.ifEmpty { null }).joinToString("\n")

        val replyLabel = app.getString(if (autoFilled) R.string.action_change_reason else R.string.action_reason)
        val builder = NotificationCompat.Builder(app, channel)
            .setSmallIcon(R.drawable.ic_stat_matumizi)
            .setContentTitle(title)
            .setContentText(headline)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setContentIntent(openPending(app, tx.id))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setWhen(tx.time)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion(app, channel))
            .setTimeoutAfter(ASK_TIMEOUT_MS)
            .setPriority(if (autoFilled) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
            .addAction(replyAction(app, tx.id, replyLabel))

        // The header line: next to the title when collapsed, next to the app name when expanded.
        if (budgetLine != null) builder.setSubText(budgetLine)

        if (!autoFilled) {
            suggestions.take(2).forEachIndexed { index, text ->
                builder.addAction(quickAction(app, tx.id, index, text))
            }
        }
        NotificationManagerCompat.from(app).notify(notificationId(tx.id), builder.build())
    }

    /**
     * Replaces the pop-up with a short "Saved" note once a reason was entered from it. Posting again
     * with the same id is also what stops the reply box from showing a spinner.
     */
    @SuppressLint("MissingPermission")
    fun showSaved(context: Context, tx: TxEntity) {
        if (!canNotify(context)) return
        ensureChannels(context)
        val app = context.applicationContext
        val title = if (tx.reason.isNotEmpty()) "Saved: ${tx.reason}" else "Reason cleared"
        val text = Describe.title(Kind.fromName(tx.kind), tx.amountCents, tx.counterparty)
        val notification = NotificationCompat.Builder(app, CHANNEL_QUIET)
            .setSmallIcon(R.drawable.ic_stat_matumizi)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openPending(app, tx.id))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setTimeoutAfter(SAVED_TIMEOUT_MS)
            .build()
        NotificationManagerCompat.from(app).notify(notificationId(tx.id), notification)
    }

    fun cancel(context: Context, txId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationId(txId))
    }

    private fun details(tx: TxEntity): String {
        val parts = mutableListOf<String>()
        if (tx.feeCents > 0L) parts.add("Fee " + Money.format(tx.feeCents))
        tx.balanceCents?.let { parts.add("Balance " + Money.format(it)) }
        return parts.joinToString(" · ")
    }

    private fun publicVersion(app: Context, channel: String): Notification =
        NotificationCompat.Builder(app, channel)
            .setSmallIcon(R.drawable.ic_stat_matumizi)
            .setContentTitle(app.getString(R.string.public_title))
            .setContentText(app.getString(R.string.public_text))
            .build()

    private fun replyAction(app: Context, txId: Long, label: String): NotificationCompat.Action {
        val input = RemoteInput.Builder(KEY_REPLY)
            .setLabel(app.getString(R.string.reply_hint))
            .build()
        val intent = Intent(app, ReplyReceiver::class.java)
            .setAction(ACTION_REPLY)
            .setData(Uri.parse("matumizi://tx/$txId/reply"))
            .putExtra(EXTRA_TX_ID, txId)
        // Android fills the typed text into this intent, so the PendingIntent must be mutable.
        // The intent names its receiver explicitly, which Android 14 requires for mutable ones.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        val pending = PendingIntent.getBroadcast(app, requestCode(txId, 0), intent, flags)
        return NotificationCompat.Action.Builder(R.drawable.ic_stat_matumizi, label, pending)
            .addRemoteInput(input)
            .setAllowGeneratedReplies(false)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setShowsUserInterface(false)
            .build()
    }

    private fun quickAction(app: Context, txId: Long, index: Int, reason: String): NotificationCompat.Action {
        val intent = Intent(app, ReplyReceiver::class.java)
            .setAction(ACTION_QUICK)
            .setData(Uri.parse("matumizi://tx/$txId/quick/$index"))
            .putExtra(EXTRA_TX_ID, txId)
            .putExtra(EXTRA_REASON, reason)
        val pending = PendingIntent.getBroadcast(
            app,
            requestCode(txId, 1 + index),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Action.Builder(R.drawable.ic_stat_matumizi, reason, pending).build()
    }

    private fun openPending(app: Context, txId: Long): PendingIntent {
        val intent = Intent(app, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .setData(Uri.parse("matumizi://tx/$txId/open"))
            .putExtra(EXTRA_TX_ID, txId)
        return PendingIntent.getActivity(
            app,
            requestCode(txId, 3),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    // Each payment gets its own ids so that one payment's buttons never overwrite another's.
    private fun notificationId(txId: Long): Int = (txId % 1_000_000L).toInt()

    private fun requestCode(txId: Long, slot: Int): Int = notificationId(txId) * 4 + slot
}
