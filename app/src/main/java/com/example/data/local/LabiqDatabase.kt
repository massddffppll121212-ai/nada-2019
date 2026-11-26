package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AutoReplyRuleDao
import com.example.data.local.dao.ContactPreferenceDao
import com.example.data.local.dao.IncomingMessageLogDao
import com.example.data.local.dao.MessageHistoryDao
import com.example.data.local.dao.NudgeRuleDao
import com.example.data.local.entity.AutoReplyRuleEntity
import com.example.data.local.entity.ContactPreferenceEntity
import com.example.data.local.entity.IncomingMessageLogEntity
import com.example.data.local.entity.MessageHistoryEntity
import com.example.data.local.entity.NudgeRuleEntity
import com.example.data.local.entity.SuggestedReplyLogEntity

/**
 * قاعدة بيانات Room الرئيسية لتطبيق "لَبِق" (Labiq)
 */
@Database(
    entities = [
        ContactPreferenceEntity::class,
        AutoReplyRuleEntity::class,
        NudgeRuleEntity::class,
        MessageHistoryEntity::class,
        IncomingMessageLogEntity::class,
        SuggestedReplyLogEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
@TypeConverters(LabiqConverters::class)
abstract class LabiqDatabase : RoomDatabase() {

    abstract fun contactPreferenceDao(): ContactPreferenceDao
    abstract fun autoReplyRuleDao(): AutoReplyRuleDao
    abstract fun nudgeRuleDao(): NudgeRuleDao
    abstract fun messageHistoryDao(): MessageHistoryDao
    abstract fun incomingMessageLogDao(): IncomingMessageLogDao

    companion object {
        private const val DATABASE_NAME = "labiq_database.db"

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `incoming_message_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `externalMessageId` TEXT NOT NULL,
                        `normalizedPhone` TEXT NOT NULL,
                        `senderName` TEXT NOT NULL,
                        `appNameAr` TEXT NOT NULL,
                        `platform` TEXT NOT NULL,
                        `messageBody` TEXT NOT NULL,
                        `detectedDialect` TEXT,
                        `messageAnalysis` TEXT,
                        `isAiAnalyzed` INTEGER NOT NULL,
                        `receivedAt` INTEGER NOT NULL,
                        `analyzedAt` INTEGER
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_incoming_message_logs_externalMessageId` ON `incoming_message_logs` (`externalMessageId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_incoming_message_logs_receivedAt` ON `incoming_message_logs` (`receivedAt`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_incoming_message_logs_normalizedPhone_receivedAt` ON `incoming_message_logs` (`normalizedPhone`, `receivedAt`)",
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `suggested_reply_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `incomingMessageLogId` INTEGER NOT NULL,
                        `category` TEXT NOT NULL,
                        `replyText` TEXT NOT NULL,
                        `isAiGenerated` INTEGER NOT NULL,
                        `isSelected` INTEGER NOT NULL,
                        `displayOrder` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `selectedAt` INTEGER,
                        FOREIGN KEY(`incomingMessageLogId`) REFERENCES `incoming_message_logs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_suggested_reply_logs_incomingMessageLogId_displayOrder` ON `suggested_reply_logs` (`incomingMessageLogId`, `displayOrder`)",
                )
            }
        }

        @Volatile
        private var INSTANCE: LabiqDatabase? = null

        fun getInstance(context: Context): LabiqDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LabiqDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
