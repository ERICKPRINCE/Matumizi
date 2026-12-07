package app.matumizi.data

import android.content.Context
import android.content.SharedPreferences
import app.matumizi.core.Senders

data class SettingsState(
    val autoFill: Boolean = true,
    val askIncoming: Boolean = false,
    val budgetCents: Long = 0L,
    /** Use the phone's wallpaper colours (Android 12+) instead of Matumizi's own green. */
    val dynamicColor: Boolean = false,
    /** Add "Ksh 136 left today" to the payment pop-up (needs a monthly budget). */
    val showLeftToday: Boolean = true,
    /** When the last backup file was saved (0 = never) and how many payments it held. */
    val lastBackupAt: Long = 0L,
    val lastBackupCount: Int = 0,
    /** Home's "back up" suggestion stays hidden until this time ("Not now"). */
    val backupSnoozeUntil: Long = 0L,
    val senders: String = Senders.DEFAULT,
    val lastSmsAt: Long = 0L,
    val lastSmsSender: String = "",
    val lastSmsOutcome: String = ""
)

/** Small settings kept in SharedPreferences. */
class Prefs(context: Context) {
    val raw: SharedPreferences =
        context.applicationContext.getSharedPreferences("matumizi", Context.MODE_PRIVATE)

    /** Fill in a reason by itself once the same reason was given twice in a row for a payee. */
    var autoFill: Boolean
        get() = raw.getBoolean("auto_fill", true)
        set(value) {
            raw.edit().putBoolean("auto_fill", value).apply()
        }

    /** Also pop up for money received (off by default: you only need to explain what you spend). */
    var askIncoming: Boolean
        get() = raw.getBoolean("ask_incoming", false)
        set(value) {
            raw.edit().putBoolean("ask_incoming", value).apply()
        }

    var budgetCents: Long
        get() = raw.getLong("budget_cents", 0L)
        set(value) {
            raw.edit().putLong("budget_cents", value).apply()
        }

    var dynamicColor: Boolean
        get() = raw.getBoolean("dynamic_color", false)
        set(value) {
            raw.edit().putBoolean("dynamic_color", value).apply()
        }

    var showLeftToday: Boolean
        get() = raw.getBoolean("show_left_today", true)
        set(value) {
            raw.edit().putBoolean("show_left_today", value).apply()
        }

    var lastBackupAt: Long
        get() = raw.getLong("last_backup_at", 0L)
        set(value) {
            raw.edit().putLong("last_backup_at", value).apply()
        }

    var lastBackupCount: Int
        get() = raw.getInt("last_backup_count", 0)
        set(value) {
            raw.edit().putInt("last_backup_count", value).apply()
        }

    var backupSnoozeUntil: Long
        get() = raw.getLong("backup_snooze_until", 0L)
        set(value) {
            raw.edit().putLong("backup_snooze_until", value).apply()
        }

    /** When the app last looked through the inbox for texts it missed. Not shown anywhere. */
    var lastCatchUpAt: Long
        get() = raw.getLong("last_catch_up_at", 0L)
        set(value) {
            raw.edit().putLong("last_catch_up_at", value).apply()
        }

    /** Comma-separated sender names. Empty means every sender is accepted. */
    var senders: String
        get() = raw.getString("senders", Senders.DEFAULT) ?: Senders.DEFAULT
        set(value) {
            raw.edit().putString("senders", value).apply()
        }

    var askedPermissions: Boolean
        get() = raw.getBoolean("asked_permissions", false)
        set(value) {
            raw.edit().putBoolean("asked_permissions", value).apply()
        }

    /** Remembers what happened to the latest text, so Settings can show it when something seems off. */
    fun recordSms(sender: String, outcome: String, at: Long = System.currentTimeMillis()) {
        raw.edit()
            .putLong("last_sms_at", at)
            .putString("last_sms_sender", sender)
            .putString("last_sms_outcome", outcome)
            .apply()
    }

    fun read(): SettingsState = SettingsState(
        autoFill = autoFill,
        askIncoming = askIncoming,
        budgetCents = budgetCents,
        dynamicColor = dynamicColor,
        showLeftToday = showLeftToday,
        lastBackupAt = lastBackupAt,
        lastBackupCount = lastBackupCount,
        backupSnoozeUntil = backupSnoozeUntil,
        senders = senders,
        lastSmsAt = raw.getLong("last_sms_at", 0L),
        lastSmsSender = raw.getString("last_sms_sender", "") ?: "",
        lastSmsOutcome = raw.getString("last_sms_outcome", "") ?: ""
    )
}
