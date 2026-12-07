package app.matumizi.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import app.matumizi.data.Capture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Runs the moment any text arrives. It hands the text to [Capture], which ignores everything that is
 * not an M-Pesa payment message, so ordinary texts are never stored.
 */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (parts == null || parts.isEmpty()) return

        // A long text arrives in several parts; join them back into one message.
        val sender = parts[0].originatingAddress.orEmpty()
        val body = parts.joinToString(separator = "") { it.messageBody.orEmpty() }
        val sentAt = parts[0].timestampMillis

        val app = context.applicationContext
        val pending = goAsync() // keeps the receiver alive while the work below runs
        scope.launch {
            try {
                Capture.onSms(app, sender, body, sentAt)
            } catch (e: Exception) {
                Log.e(TAG, "Could not handle an incoming text", e)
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
