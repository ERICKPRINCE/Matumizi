package app.matumizi.core

/**
 * The backup file. It holds every payment with the reason, category and "counted" switch you gave it,
 * the payee memory behind auto-fill, and the two settings that take effort to type again. Text messages
 * can be imported again from the inbox, but the reasons only exist here, so this is the file to keep.
 */
object Backup {
    const val FORMAT = "matumizi-backup"
    const val VERSION = 1

    /** The message is written for the person, so it can be shown as it is. */
    class BackupException(message: String) : Exception(message)

    data class Row(
        val receipt: String,
        val time: Long,
        val kind: String,
        val direction: Int,
        val amountCents: Long,
        val feeCents: Long = 0L,
        val counterparty: String = "",
        val account: String = "",
        val category: String = "",
        val reason: String = "",
        val reasonSource: String = "",
        val counted: Boolean = true,
        val balanceCents: Long? = null,
        val source: String = "live",
        val raw: String = ""
    )

    data class Memory(
        val payeeKey: String,
        val lastReason: String,
        val lastCategory: String,
        val streak: Int,
        val updated: Long
    )

    data class Settings(val budgetCents: Long = 0L, val senders: String = "")

    data class Contents(
        val createdAt: Long,
        val rows: List<Row>,
        val memories: List<Memory> = emptyList(),
        val settings: Settings = Settings(),
        /** Entries in the file that could not be read and were left out. Only [decode] sets this. */
        val unreadable: Int = 0
    )

    private const val NOT_A_BACKUP = "This file is not a Matumizi backup."

    /** One payment per line, so the file is easy to look through and to compare. */
    fun encode(contents: Contents): String {
        val out = StringBuilder()
        out.append("{\n")
        out.append("\"format\": ").append(Json.write(FORMAT)).append(",\n")
        out.append("\"version\": ").append(VERSION).append(",\n")
        out.append("\"createdAt\": ").append(contents.createdAt).append(",\n")
        out.append("\"settings\": ").append(Json.write(settingsMap(contents.settings))).append(",\n")
        out.append("\"payeeMemory\": [")
        appendLines(out, contents.memories.map { Json.write(memoryMap(it)) })
        out.append("],\n")
        out.append("\"payments\": [")
        appendLines(out, contents.rows.map { Json.write(rowMap(it)) })
        out.append("]\n}\n")
        return out.toString()
    }

    private fun appendLines(out: StringBuilder, items: List<String>) {
        if (items.isEmpty()) return
        out.append("\n").append(items.joinToString(",\n")).append("\n")
    }

    private fun settingsMap(s: Settings): Map<String, Any?> =
        linkedMapOf("budgetCents" to s.budgetCents, "senders" to s.senders)

    private fun memoryMap(m: Memory): Map<String, Any?> = linkedMapOf(
        "payeeKey" to m.payeeKey,
        "lastReason" to m.lastReason,
        "lastCategory" to m.lastCategory,
        "streak" to m.streak,
        "updated" to m.updated
    )

    private fun rowMap(r: Row): Map<String, Any?> = linkedMapOf(
        "receipt" to r.receipt,
        "time" to r.time,
        "kind" to r.kind,
        "direction" to r.direction,
        "amountCents" to r.amountCents,
        "feeCents" to r.feeCents,
        "counterparty" to r.counterparty,
        "account" to r.account,
        "category" to r.category,
        "reason" to r.reason,
        "reasonSource" to r.reasonSource,
        "counted" to r.counted,
        "balanceCents" to r.balanceCents,
        "source" to r.source,
        "raw" to r.raw
    )

    /**
     * Reads a backup. Anything that is not one, or was made by a newer version of the app, throws a
     * [BackupException]. A single unreadable payment does not stop the rest; it is counted in
     * [Contents.unreadable].
     */
    fun decode(text: String): Contents {
        val root = try {
            Json.parse(text.removePrefix("﻿"))
        } catch (e: Json.ParseException) {
            throw BackupException(NOT_A_BACKUP)
        }
        val map = root as? Map<*, *> ?: throw BackupException(NOT_A_BACKUP)
        if (map["format"] != FORMAT) throw BackupException(NOT_A_BACKUP)
        val version = (map["version"] as? Number)?.toInt() ?: throw BackupException(NOT_A_BACKUP)
        if (version > VERSION) {
            throw BackupException("This backup was made by a newer version of Matumizi. Update the app and try again.")
        }

        var unreadable = 0
        val rows = ArrayList<Row>()
        for (item in map["payments"] as? List<*> ?: emptyList<Any?>()) {
            val row = readRow(item)
            if (row == null) unreadable++ else rows.add(row)
        }
        val memories = ArrayList<Memory>()
        for (item in map["payeeMemory"] as? List<*> ?: emptyList<Any?>()) {
            val memory = readMemory(item)
            if (memory != null) memories.add(memory)
        }
        val settings = (map["settings"] as? Map<*, *>)?.let {
            Settings(
                budgetCents = longOf(it["budgetCents"]) ?: 0L,
                senders = it["senders"] as? String ?: ""
            )
        } ?: Settings()

        return Contents(
            createdAt = longOf(map["createdAt"]) ?: 0L,
            rows = rows,
            memories = memories,
            settings = settings,
            unreadable = unreadable
        )
    }

    private fun readRow(item: Any?): Row? {
        val m = item as? Map<*, *> ?: return null
        val receipt = (m["receipt"] as? String)?.trim().orEmpty()
        val time = longOf(m["time"])
        val kind = m["kind"] as? String
        val direction = longOf(m["direction"])
        val amount = longOf(m["amountCents"])
        if (receipt.isEmpty() || time == null || kind.isNullOrEmpty() || direction == null || amount == null) return null
        return Row(
            receipt = receipt,
            time = time,
            kind = kind,
            direction = direction.toInt(),
            amountCents = amount,
            feeCents = longOf(m["feeCents"]) ?: 0L,
            counterparty = m["counterparty"] as? String ?: "",
            account = m["account"] as? String ?: "",
            category = m["category"] as? String ?: "",
            reason = m["reason"] as? String ?: "",
            reasonSource = m["reasonSource"] as? String ?: "",
            counted = m["counted"] as? Boolean ?: true,
            balanceCents = longOf(m["balanceCents"]),
            source = m["source"] as? String ?: "live",
            raw = m["raw"] as? String ?: ""
        )
    }

    private fun readMemory(item: Any?): Memory? {
        val m = item as? Map<*, *> ?: return null
        val key = (m["payeeKey"] as? String)?.trim().orEmpty()
        if (key.isEmpty()) return null
        return Memory(
            payeeKey = key,
            lastReason = m["lastReason"] as? String ?: "",
            lastCategory = m["lastCategory"] as? String ?: "",
            streak = longOf(m["streak"])?.toInt() ?: 0,
            updated = longOf(m["updated"]) ?: 0L
        )
    }

    /** A whole number from the file, whether it was written as 5 or as 5.0. */
    private fun longOf(value: Any?): Long? = when (value) {
        is Long -> value
        is Double -> if (value == Math.floor(value) && value.isFinite()) value.toLong() else null
        else -> null
    }
}

/** When Home should gently suggest backing up: once there are reasons worth losing, and no recent backup. */
object BackupNudge {
    /** Fewer typed reasons than this and there is little to lose yet. */
    const val MIN_REASONS = 10

    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** A backup older than this counts as stale. */
    const val STALE_MS = 30L * DAY_MS

    /** "Not now" hides the suggestion for this long. */
    const val SNOOZE_MS = 7L * DAY_MS

    fun due(reasonsTyped: Int, lastBackupAt: Long, snoozedUntil: Long, now: Long): Boolean =
        reasonsTyped >= MIN_REASONS &&
            now >= snoozedUntil &&
            (lastBackupAt <= 0L || now - lastBackupAt > STALE_MS)
}

/**
 * Decides what bringing a backup back does. Restoring only ever adds: it never overwrites anything you
 * changed on this phone, so it is safe to run on a phone that already has payments.
 */
object Restore {
    data class Plan(
        /** Payments this phone does not have yet. */
        val insert: List<Backup.Row>,
        /** Payments this phone has, with nothing typed on them yet, that get the backup's reason and category. */
        val fill: List<Backup.Row>,
        /** Payments in the backup that this phone already has, and that needed nothing. */
        val alreadyThere: Int
    )

    /**
     * @param local the payments on this phone
     * @param incoming the payments in the backup; a payment is matched to its twin by receipt code
     */
    fun plan(local: List<Backup.Row>, incoming: List<Backup.Row>): Plan {
        val mine = local.associateBy { it.receipt }
        val seen = HashSet<String>()
        val insert = ArrayList<Backup.Row>()
        val fill = ArrayList<Backup.Row>()
        var alreadyThere = 0
        for (row in incoming) {
            if (!seen.add(row.receipt)) continue // the same receipt twice in one file
            if (row.source == "test") continue // made-up payments from the test button are not worth keeping
            val twin = mine[row.receipt]
            when {
                twin == null -> insert.add(row)
                isUntouched(twin) && hasAnswers(row) -> fill.add(row)
                else -> alreadyThere++
            }
        }
        return Plan(insert, fill, alreadyThere)
    }

    /** Nothing has been typed, picked or switched on this payment yet. */
    private fun isUntouched(row: Backup.Row): Boolean =
        row.reason.isEmpty() && row.category.isEmpty() && row.counted == Kind.fromName(row.kind).counted

    private fun hasAnswers(row: Backup.Row): Boolean =
        row.reason.isNotEmpty() || row.category.isNotEmpty() || row.counted != Kind.fromName(row.kind).counted

    /** The payee memories to save: ones this phone lacks, and ones that are newer than its own. */
    fun memories(local: List<Backup.Memory>, incoming: List<Backup.Memory>): List<Backup.Memory> {
        val mine = local.associateBy { it.payeeKey }
        return incoming
            .groupBy { it.payeeKey }
            .map { (_, versions) -> versions.maxByOrNull { it.updated }!! }
            .filter { memory ->
                val existing = mine[memory.payeeKey]
                existing == null || memory.updated > existing.updated
            }
    }

    /** A budget or sender list already set on this phone is kept; only empty or default ones are filled in. */
    fun settings(local: Backup.Settings, incoming: Backup.Settings): Backup.Settings = Backup.Settings(
        budgetCents = if (local.budgetCents == 0L && incoming.budgetCents > 0L) incoming.budgetCents else local.budgetCents,
        senders = if (local.senders == Senders.DEFAULT && incoming.senders.isNotBlank()) incoming.senders else local.senders
    )
}
