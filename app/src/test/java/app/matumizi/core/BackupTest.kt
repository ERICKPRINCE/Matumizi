package app.matumizi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class JsonTest {
    private fun assertRejected(text: String) {
        try {
            Json.parse(text)
            fail("Should have been rejected: $text")
        } catch (e: Json.ParseException) {
            // expected
        }
    }

    @Test
    fun roundTripsNestedValues() {
        val value = linkedMapOf(
            "a" to 1L,
            "b" to listOf("x", true, null, 2.5),
            "c" to linkedMapOf("d" to "e", "empty" to emptyList<Any?>(), "none" to emptyMap<String, Any?>())
        )
        assertEquals(value, Json.parse(Json.write(value)))
    }

    @Test
    fun textKeepsQuotesBackslashesLineBreaksControlCharactersAndEmoji() {
        val text = "He said \"hi\" at C:\\temp\nnew line\ttab \u0001 end, é, \uD83D\uDE00 and \u2615"
        assertEquals(text, Json.parse(Json.write(text)))
    }

    @Test
    fun readsEscapesAndSurrogatePairs() {
        assertEquals("a/b\u00e9\n\"", Json.parse("\"a\\/b\\u00e9\\n\\\"\""))
        assertEquals("\uD83D\uDE00", Json.parse("\"\\ud83d\\ude00\""))
    }

    @Test
    fun readsNumbers() {
        assertEquals(-5L, Json.parse("-5"))
        assertEquals(0L, Json.parse("0"))
        assertEquals(Long.MAX_VALUE, Json.parse(Long.MAX_VALUE.toString()))
        assertEquals(1.5, Json.parse("1.5"))
        assertEquals(1000.0, Json.parse("1e3"))
        assertEquals(-0.25, Json.parse("-2.5E-1"))
    }

    @Test
    fun allowsSpacesAndLineBreaksBetweenTokens() {
        assertEquals(listOf(1L, 2L), Json.parse(" \n[ 1 ,\r\n\t2 ] \n"))
    }

    @Test
    fun rejectsBrokenInput() {
        listOf(
            "", "   ", "{", "[1,", "{\"a\" 1}", "\"abc", "tru", "nul", "01", "1 2", "{\"a\":1,}", "[1,]",
            "\"\\x\"", "\"\\u12\"", "\"a\nb\"", "-", "1.", "1e", "{1:2}", "[1] x"
        ).forEach { assertRejected(it) }
    }

    @Test
    fun rejectsDeeplyNestedInput() {
        assertRejected("[".repeat(100) + "]".repeat(100))
    }
}

class BackupTest {
    private val row = Backup.Row(
        receipt = "TA1",
        time = 1_764_000_000_000L,
        kind = "TILL",
        direction = -1,
        amountCents = 25_000L,
        feeCents = 0L,
        counterparty = "Naivas \"Prestige\"",
        category = "Food",
        reason = "Lunch,\nwith Wanjiru \u2615",
        reasonSource = "user",
        balanceCents = 98_456L,
        raw = "TA1 Confirmed. Ksh250.00 paid to Naivas.\nNew balance is Ksh984.56"
    )

    private val contents = Backup.Contents(
        createdAt = 1_764_100_000_000L,
        rows = listOf(row, row.copy(receipt = "TA2", balanceCents = null, counted = false, source = "manual")),
        memories = listOf(Backup.Memory("naivas prestige", "Lunch", "Food", 2, 5L)),
        settings = Backup.Settings(900_000L, "MPESA, KCB")
    )

    private fun assertNotABackup(text: String, message: String = "This file is not a Matumizi backup.") {
        try {
            Backup.decode(text)
            fail("Should have been refused: $text")
        } catch (e: Backup.BackupException) {
            assertEquals(message, e.message)
        }
    }

    @Test
    fun encodingThenDecodingGivesTheSameThing() {
        assertEquals(contents, Backup.decode(Backup.encode(contents)))
    }

    @Test
    fun anEmptyBackupWorks() {
        val empty = Backup.Contents(createdAt = 5L, rows = emptyList())
        assertEquals(empty, Backup.decode(Backup.encode(empty)))
    }

    @Test
    fun theFileHasOnePaymentPerLine() {
        val lines = Backup.encode(contents).lines()
        assertEquals(2, lines.count { it.startsWith("{\"receipt\"") })
        assertTrue(lines.none { it.contains("\n") })
    }

    @Test
    fun aByteOrderMarkAtTheStartIsIgnored() {
        assertEquals(contents, Backup.decode("\uFEFF" + Backup.encode(contents)))
    }

    @Test
    fun refusesFilesThatAreNotBackups() {
        listOf(
            "", "hello", "[]", "{}", "{\"format\":\"other\",\"version\":1}", "{\"format\":\"matumizi-backup\"}",
            "{\"format\":\"matumizi-backup\",\"version\":\"one\"}"
        ).forEach { assertNotABackup(it) }
    }

    @Test
    fun refusesABackupFromANewerVersion() {
        assertNotABackup(
            "{\"format\":\"matumizi-backup\",\"version\":${Backup.VERSION + 1},\"payments\":[]}",
            "This backup was made by a newer version of Matumizi. Update the app and try again."
        )
    }

    @Test
    fun skipsUnreadablePaymentsAndKeepsTheRest() {
        val text = """{"format":"matumizi-backup","version":1,"createdAt":1,"payments":[
            {"receipt":"A","time":1,"kind":"TILL","direction":-1,"amountCents":100},
            {"receipt":"","time":1,"kind":"TILL","direction":-1,"amountCents":100},
            {"time":1},
            "junk",
            {"receipt":"B","time":2,"kind":"SENT","direction":-1,"amountCents":200,"futureField":"ignored"}
        ]}"""
        val c = Backup.decode(text)
        assertEquals(listOf("A", "B"), c.rows.map { it.receipt })
        assertEquals(3, c.unreadable)
        // Fields that are missing take their usual defaults.
        assertTrue(c.rows[0].counted)
        assertNull(c.rows[0].balanceCents)
        assertEquals("live", c.rows[0].source)
        assertEquals(0L, c.rows[0].feeCents)
    }

    @Test
    fun acceptsWholeNumbersWrittenWithADecimalPoint() {
        val text = """{"format":"matumizi-backup","version":1,"payments":[
            {"receipt":"A","time":1.0,"kind":"TILL","direction":-1.0,"amountCents":100.0,"balanceCents":5.0}
        ]}"""
        val row = Backup.decode(text).rows.single()
        assertEquals(100L, row.amountCents)
        assertEquals(5L, row.balanceCents)
    }

    @Test
    fun aMissingPaymentListGivesAnEmptyBackup() {
        val c = Backup.decode("{\"format\":\"matumizi-backup\",\"version\":1}")
        assertTrue(c.rows.isEmpty())
        assertEquals(0, c.unreadable)
    }
}

class RestoreTest {
    private fun row(
        receipt: String,
        reason: String = "",
        category: String = "",
        counted: Boolean = true,
        kind: String = "TILL",
        source: String = "live"
    ) = Backup.Row(receipt, 1L, kind, -1, 10_000L, reason = reason, category = category, counted = counted, source = source)

    @Test
    fun addsPaymentsThisPhoneDoesNotHave() {
        val plan = Restore.plan(local = listOf(row("A")), incoming = listOf(row("A"), row("B", reason = "Fuel")))
        assertEquals(listOf("B"), plan.insert.map { it.receipt })
        assertTrue(plan.fill.isEmpty())
        assertEquals(1, plan.alreadyThere)
    }

    @Test
    fun fillsReasonsAndCategoriesOnPaymentsWithNothingTypedYet() {
        val plan = Restore.plan(
            local = listOf(row("A"), row("B")),
            incoming = listOf(row("A", reason = "Lunch"), row("B", category = "Food"))
        )
        assertEquals(listOf("A", "B"), plan.fill.map { it.receipt })
        assertTrue(plan.insert.isEmpty())
    }

    @Test
    fun neverOverwritesWhatWasChangedOnThisPhone() {
        val plan = Restore.plan(
            local = listOf(row("A", reason = "Fuel"), row("B", category = "Bills"), row("C", counted = false)),
            incoming = listOf(row("A", reason = "Matatu"), row("B", category = "Food"), row("C", reason = "Gift"))
        )
        assertTrue(plan.fill.isEmpty())
        assertTrue(plan.insert.isEmpty())
        assertEquals(3, plan.alreadyThere)
    }

    @Test
    fun aPaymentSwitchedOffInTheBackupCountsAsAnAnswer() {
        val plan = Restore.plan(local = listOf(row("A")), incoming = listOf(row("A", counted = false)))
        assertEquals(listOf("A"), plan.fill.map { it.receipt })
    }

    @Test
    fun theUsualDefaultForTheKindIsNotAnAnswer() {
        // A Fuliza repayment is not counted by default, so "not counted" says nothing here.
        val plan = Restore.plan(
            local = listOf(row("A", kind = "FULIZA_REPAY", counted = false)),
            incoming = listOf(row("A", kind = "FULIZA_REPAY", counted = false))
        )
        assertTrue(plan.fill.isEmpty())
        assertEquals(1, plan.alreadyThere)
    }

    @Test
    fun ignoresTestPaymentsAndRepeatsWithinTheFile() {
        val plan = Restore.plan(
            local = emptyList(),
            incoming = listOf(row("T1", source = "test"), row("A"), row("A", reason = "Second copy"))
        )
        assertEquals(listOf("A"), plan.insert.map { it.receipt })
        assertEquals("", plan.insert.single().reason)
    }

    @Test
    fun keepsOnlyNewerOrMissingPayeeMemories() {
        val local = listOf(Backup.Memory("a", "Old", "", 1, 10L), Backup.Memory("b", "Mine", "", 2, 50L))
        val incoming = listOf(
            Backup.Memory("a", "New", "Food", 2, 20L),
            Backup.Memory("b", "Theirs", "", 1, 40L),
            Backup.Memory("c", "Fresh", "", 1, 1L),
            Backup.Memory("c", "Fresher", "", 1, 2L)
        )
        val kept = Restore.memories(local, incoming).associateBy { it.payeeKey }
        assertEquals(setOf("a", "c"), kept.keys)
        assertEquals("New", kept.getValue("a").lastReason)
        assertEquals("Fresher", kept.getValue("c").lastReason)
    }

    @Test
    fun settingsOnlyFillGaps() {
        val fresh = Backup.Settings(0L, Senders.DEFAULT)
        val backup = Backup.Settings(900_000L, "MPESA, KCB")
        assertEquals(backup, Restore.settings(fresh, backup))

        val configured = Backup.Settings(500_000L, "EQUITY")
        assertEquals(configured, Restore.settings(configured, backup))

        // An empty backup never blanks a setting.
        assertEquals(configured, Restore.settings(configured, Backup.Settings()))
        assertEquals(fresh, Restore.settings(fresh, Backup.Settings()))
    }
}
