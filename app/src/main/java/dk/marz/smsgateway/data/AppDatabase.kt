package dk.marz.smsgateway.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Room database holding outbox, send jobs, and pending acks. */
@Database(entities = [OutboxMessage::class, SendJob::class, PendingAck::class], version = 4, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    /** DAO for outbox messages. */
    abstract fun outboxDao(): OutboxDao
    /** DAO for provider send jobs. */
    abstract fun sendJobDao(): SendJobDao
    /** DAO for pending ack records. */
    abstract fun pendingAckDao(): PendingAckDao

    companion object {
        /** Migration from v1 to v2 adding outbox retry columns. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            /** Applies schema changes for v1→v2. */
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE outbox ADD COLUMN attemptCount INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE outbox ADD COLUMN lastAttemptAt INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /** Migration from v2 to v3 adding send_jobs table. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            /** Applies schema changes for v2→v3. */
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS send_jobs (" +
                        "jobId TEXT NOT NULL PRIMARY KEY, " +
                        "batchId TEXT, " +
                        "\"to\" TEXT NOT NULL, " +
                        "body TEXT NOT NULL, " +
                        "status TEXT NOT NULL, " +
                        "attemptCount INTEGER NOT NULL, " +
                        "lastAttemptAt INTEGER NOT NULL" +
                        ")"
                )
            }
        }

        /** Migration from v3 to v4 adding pending_acks table. */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            /** Applies schema changes for v3→v4. */
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS pending_acks (" +
                        "key TEXT NOT NULL PRIMARY KEY, " +
                        "ref TEXT NOT NULL, " +
                        "id TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL" +
                        ")"
                )
            }
        }

        /** Builds the singleton database with all migrations. */
        fun build(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "smsgateway.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
        }
    }
}
