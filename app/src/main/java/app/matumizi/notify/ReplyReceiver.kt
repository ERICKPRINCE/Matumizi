package app.matumizi.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.RemoteInput
import app.matumizi.core.Reasons
import app.matumizi.data.AppDb
import app.matumizi.data.Capture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Receives what you typed into the notification's reply box, or a tap on a one-tap reason. */
class ReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(Notifier.EXTRA_TX_ID, -1L)
        if (id <= 0L) return

        val reason: String = when (intent.action) {
            Notifier.ACTION_REPLY ->
                RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(Notifier.KEY_REPLY)
                    ?.toString()
                    .orEmpty()
            Notifier.ACTION_QUICK -> intent.getStringExtra(Notifier.EXTRA_REASON).orEmpty()
            else -> return
        }

        val app = context.applicationContext
        val pending = goAsync()
        scope.launch {
            try {
                if (Reasons.clean(reason).isEmpty()) {
                    // Nothing was typed. Show the pop-up again so it does not stay stuck on "sending".
                    val tx = AppDb.get(app).tx().get(id)
                    if (tx != null) {
                        Notifier.showForTx(app, tx, Capture.suggestionsFor(app, tx), budgetLine = Capture.leftTodayFor(app, tx))
                    }
                } else {
                    Capture.saveReason(app, id, reason, fromNotification = true)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Could not save the reason", e)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "Matumizi"
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
