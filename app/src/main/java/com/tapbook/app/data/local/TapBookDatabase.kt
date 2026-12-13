package com.tapbook.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.tapbook.app.data.local.dao.DetectedAccountDao
import com.tapbook.app.data.local.dao.NotebookDao
import com.tapbook.app.data.local.dao.PaymentDeleteTombstoneDao
import com.tapbook.app.data.local.dao.PaymentProofDao
import com.tapbook.app.data.local.dao.SettingsDao
import com.tapbook.app.data.local.dao.SponsorDao
import com.tapbook.app.data.local.dao.TransactionDao
import com.tapbook.app.data.local.dao.TripDao
import com.tapbook.app.data.local.entity.AppSettingsEntity
import com.tapbook.app.data.local.entity.CachedSponsorEntity
import com.tapbook.app.data.local.entity.DetectedAccountEntity
import com.tapbook.app.data.local.entity.NotebookEntryEntity
import com.tapbook.app.data.local.entity.PaymentDeleteTombstoneEntity
import com.tapbook.app.data.local.entity.PaymentProofEntity
import com.tapbook.app.data.local.entity.TransactionEntity
import com.tapbook.app.data.local.entity.TripEntity

@Database(
    entities = [
        TransactionEntity::class,
        TripEntity::class,
        AppSettingsEntity::class,
        PaymentProofEntity::class,
        CachedSponsorEntity::class,
        DetectedAccountEntity::class,
        NotebookEntryEntity::class,
        PaymentDeleteTombstoneEntity::class
    ],
    version = 14,
    exportSchema = false
)
abstract class TapBookDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun tripDao(): TripDao
    abstract fun settingsDao(): SettingsDao
    abstract fun paymentProofDao(): PaymentProofDao
    abstract fun sponsorDao(): SponsorDao
    abstract fun detectedAccountDao(): DetectedAccountDao
    abstract fun notebookDao(): NotebookDao
    abstract fun paymentDeleteTombstoneDao(): PaymentDeleteTombstoneDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE app_settings ADD COLUMN trackedChannelIds TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN deviceRole TEXT NOT NULL DEFAULT 'OWNER'")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN workspaceId TEXT")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN joinCode TEXT")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN staffName TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN syncedAt INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN remoteId TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN source TEXT NOT NULL DEFAULT 'local'")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_reference ON transactions(reference)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN direction TEXT NOT NULL DEFAULT 'in'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS payment_proofs (
                      id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      kind TEXT NOT NULL,
                      proofKey TEXT NOT NULL,
                      planId TEXT NOT NULL,
                      channelId TEXT NOT NULL,
                      createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_payment_proofs_proofKey ON payment_proofs(proofKey)"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cached_sponsors (
                      id TEXT PRIMARY KEY NOT NULL,
                      titleAm TEXT NOT NULL,
                      titleEn TEXT NOT NULL,
                      subtitleAm TEXT NOT NULL,
                      subtitleEn TEXT NOT NULL,
                      ctaLabel TEXT NOT NULL,
                      actionUrl TEXT NOT NULL,
                      imageUrl1 TEXT NOT NULL,
                      imageUrl2 TEXT,
                      bgColorHex TEXT NOT NULL,
                      sortOrder INTEGER NOT NULL,
                      isActive INTEGER NOT NULL,
                      builtIn INTEGER NOT NULL,
                      updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN creditBalance REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN refundRequested INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN lastOverpayment REAL NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN trialStartedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN contactPhone TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN contactEmail TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE detected_accounts ADD COLUMN manual INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cached_sponsors ADD COLUMN startsAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cached_sponsors ADD COLUMN endsAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cached_sponsors ADD COLUMN months INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "ALTER TABLE cached_sponsors ADD COLUMN sponsorTier TEXT NOT NULL DEFAULT 'standard'"
                )
                db.execSQL("ALTER TABLE cached_sponsors ADD COLUMN audienceUsers INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cached_sponsors ADD COLUMN priceEtb REAL NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS notebook_entries (
                      id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      createdAt INTEGER NOT NULL,
                      kind TEXT NOT NULL,
                      partyName TEXT NOT NULL,
                      productType TEXT NOT NULL,
                      quantity REAL NOT NULL,
                      amount REAL NOT NULL,
                      currency TEXT NOT NULL,
                      note TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS payment_delete_tombstones (
                      key TEXT PRIMARY KEY NOT NULL,
                      smsHash TEXT NOT NULL,
                      referenceKey TEXT NOT NULL,
                      amount REAL NOT NULL,
                      deletedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_payment_delete_tombstones_referenceKey ON payment_delete_tombstones(referenceKey)"
                )
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE app_settings ADD COLUMN accountType TEXT NOT NULL DEFAULT 'CORPORATE'"
                )
            }
        }

        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN txKind TEXT NOT NULL DEFAULT 'normal'"
                )
                db.execSQL(
                    "ALTER TABLE transactions ADD COLUMN transferPeer TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL("ALTER TABLE transactions ADD COLUMN transferGroupId TEXT")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_transactions_transferGroupId ON transactions(transferGroupId)"
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN trackedAccountKeys TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN deviceId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN businessName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN businessAddress TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE transactions ADD COLUMN accountSuffix TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS detected_accounts (
                      id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                      channelId TEXT NOT NULL,
                      suffix TEXT NOT NULL,
                      label TEXT NOT NULL,
                      lastSeenAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_detected_accounts_channelId_suffix ON detected_accounts(channelId, suffix)"
                )
            }
        }

        fun create(context: Context): TapBookDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                TapBookDatabase::class.java,
                "tapbook.db"
            ).addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
                MIGRATION_11_12,
                MIGRATION_12_13,
                MIGRATION_13_14
            )
                .build()
        }
    }
}
