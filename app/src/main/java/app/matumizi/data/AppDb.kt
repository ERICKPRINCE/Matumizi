package app.matumizi.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import app.matumizi.core.Spendable
import app.matumizi.core.Stats
import kotlinx.coroutines.flow.Flow

/**
 * One money movement. Amounts are whole cents. The M-Pesa receipt code is unique, so the same
 * message can never be saved twice (a live text and a later inbox import end up as one row).
 */
@Entity(
    tableName = "tx",
    indices = [Index(value = ["receipt"], unique = true), Index(value = ["time"])]
)
data class TxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val receipt: String,
    override val time: Long,
    override val kind: String,
    override val direction: Int,
    override val amountCents: Long,
    override val feeCents: Long = 0L,
    override val counterparty: String = "",
    val account: String = "",
    /** Only set when the person picked a category; otherwise it is worked out from the reason. */
    override val category: String = "",
    override val reason: String = "",
    /** "user" when typed or tapped, "auto" when filled in from a repeated reason, "" when empty. */
    val reasonSource: String = "",
    override val counted: Boolean = true,
    val balanceCents: Long? = null,
    /** "live" (arrived as a text), "inbox" (imported), "manual" (added by hand) or "test". */
    val source: String = "live",
    val raw: String = ""
) : Spendable

fun TxEntity.needsReason(): Boolean = Stats.needsReason(this)

@Dao
interface TxDao {
    /** Returns the new row id, or -1 when a row with the same receipt already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tx: TxEntity): Long

    @Update
    suspend fun update(tx: TxEntity)

    @Query("SELECT * FROM tx WHERE id = :id")
    suspend fun get(id: Long): TxEntity?

    @Query("SELECT * FROM tx ORDER BY time DESC, id DESC")
    fun observeAll(): Flow<List<TxEntity>>

    @Query("SELECT * FROM tx ORDER BY time ASC, id ASC")
    suspend fun all(): List<TxEntity>

    @Query("DELETE FROM tx WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM tx")
    suspend fun clear()

    /**
     * The time of the newest payment that came from a text, live or imported. Cash added by hand and test
     * payments are left out: they are stamped with the moment they were made, which would hide texts that
     * the catch-up scan still has to find.
     */
    @Query("SELECT MAX(time) FROM tx WHERE source IN ('live', 'inbox')")
    suspend fun latestSmsTime(): Long?

    /** The reasons given most often for one payee, most used first. */
    @Query(
        "SELECT reason FROM tx WHERE reason != '' AND LOWER(counterparty) = LOWER(:payee) " +
            "GROUP BY LOWER(reason) ORDER BY COUNT(*) DESC, MAX(time) DESC LIMIT :n"
    )
    suspend fun topReasonsFor(payee: String, n: Int): List<String>

    /** The reasons given most often since [since], whoever the payee was. */
    @Query(
        "SELECT reason FROM tx WHERE reason != '' AND time >= :since " +
            "GROUP BY LOWER(reason) ORDER BY COUNT(*) DESC, MAX(time) DESC LIMIT :n"
    )
    suspend fun topReasons(since: Long, n: Int): List<String>
}

/** What was said last time for a payee, so a repeated reason can be filled in automatically. */
@Entity(tableName = "payee_memory")
data class PayeeMemory(
    @PrimaryKey val payeeKey: String,
    val lastReason: String,
    val lastCategory: String,
    val streak: Int,
    val updated: Long
)

@Dao
interface MemoryDao {
    @Query("SELECT * FROM payee_memory WHERE payeeKey = :key")
    suspend fun get(key: String): PayeeMemory?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(memory: PayeeMemory)

    @Query("SELECT * FROM payee_memory")
    suspend fun all(): List<PayeeMemory>

    @Query("DELETE FROM payee_memory")
    suspend fun clear()
}

@Database(entities = [TxEntity::class, PayeeMemory::class], version = 1, exportSchema = true)
abstract class AppDb : RoomDatabase() {
    abstract fun tx(): TxDao
    abstract fun memory(): MemoryDao

    companion object {
        /**
         * One entry for every time the database layout changes, in order. To change what is stored:
         * raise `version` above, add a [Migration] here that alters the tables without deleting any
         * rows, build once so Room writes the new layout into app/schemas, and keep that file with the
         * code. There is deliberately no fallbackToDestructiveMigration(): if a migration is ever
         * missing, the app should fail loudly instead of quietly erasing every saved reason.
         */
        val MIGRATIONS: Array<Migration> = emptyArray()

        @Volatile
        private var instance: AppDb? = null

        fun get(context: Context): AppDb =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDb::class.java,
                    "matumizi.db"
                ).addMigrations(*MIGRATIONS).build().also { instance = it }
            }
    }
}
