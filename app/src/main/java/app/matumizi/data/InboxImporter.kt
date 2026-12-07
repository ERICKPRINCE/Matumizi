package app.matumizi.data

import android.content.Context
import android.provider.Telephony
import app.matumizi.core.MpesaParser
import app.matumizi.core.Senders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Brings in M-Pesa texts that arrived before the app was installed. Needs the READ_SMS permission. */
object InboxImporter {
    data class Result(val found: Int, val added: Int)

    /**
     * @param sinceMillis only texts received at or after this time are read (0 means all of them)
     * @throws SecurityException when the permission to read texts has not been given
     */
    suspend fun import(context: Context, sinceMillis: Long): Result = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val senders = Prefs(app).senders
        val dao = AppDb.get(app).tx()
        var found = 0
        var added = 0

        val cursor = app.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            "${Telephony.Sms.DATE} >= ?",
            arrayOf(sinceMillis.toString()),
            "${Telephony.Sms.DATE} ASC"
        )
        cursor?.use { c ->
            val addressColumn = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyColumn = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateColumn = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (c.moveToNext()) {
                val sender = c.getString(addressColumn).orEmpty()
                if (!Senders.allowed(senders, sender)) continue
                val body = c.getString(bodyColumn).orEmpty()
                val received = c.getLong(dateColumn)
                val parsed = MpesaParser.parse(body, received) ?: continue
                found++
                if (dao.insert(Capture.entityFrom(parsed, "inbox", body, received)) >= 0L) added++
            }
        }
        Result(found, added)
    }
}
