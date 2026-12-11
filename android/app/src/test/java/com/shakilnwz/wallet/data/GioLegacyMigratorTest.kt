package com.shakilnwz.wallet.data

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import com.shakilnwz.wallet.data.db.WalletDatabase
import com.shakilnwz.wallet.data.migration.GioLegacyMigrator
import com.shakilnwz.wallet.data.migration.MigrationResult
import com.shakilnwz.wallet.domain.QueryFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GioLegacyMigratorTest {
    private lateinit var roomDb: WalletDatabase
    private lateinit var tempDir: File

    @Before
    fun setup() {
        val context = RuntimeEnvironment.getApplication()
        roomDb = Room.inMemoryDatabaseBuilder(context, WalletDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tempDir = File(context.cacheDir, "gio_migrate_test_${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun teardown() {
        roomDb.close()
        tempDir.deleteRecursively()
    }

    @Test
    fun migratesV2PaisaSchemaTombstonesAndMetaIdempotently() = runTest {
        val legacyFile = File(tempDir, "wallet.db")
        SQLiteDatabase.openOrCreateDatabase(legacyFile, null).use { sqlite ->
            sqlite.execSQL(
                """
                CREATE TABLE transactions (
                    id TEXT PRIMARY KEY,
                    date TEXT NOT NULL,
                    type TEXT NOT NULL,
                    benf TEXT NOT NULL,
                    exp_cat TEXT NOT NULL,
                    amount_paisa INTEGER NOT NULL,
                    account TEXT NOT NULL,
                    notes TEXT,
                    created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL,
                    deleted_at INTEGER DEFAULT NULL,
                    device_id TEXT NOT NULL,
                    version INTEGER DEFAULT 1 NOT NULL
                );
                """.trimIndent()
            )
            sqlite.execSQL("CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT NOT NULL);")
            sqlite.execSQL("INSERT INTO meta VALUES ('device_id', 'gio-device-123');")
            sqlite.execSQL("INSERT INTO meta VALUES ('last_peer_addr', '192.168.1.44:8080');")
            sqlite.execSQL("INSERT INTO meta VALUES ('schema_version', '2');")
            sqlite.execSQL(
                """
                INSERT INTO transactions VALUES
                    ('tx-1', '2026-10-01', 'income', 'Salary', 'Salary', 5000000, 'Account', NULL, 1000, 1000, NULL, 'gio-device-123', 1),
                    ('tx-2', '2026-10-02', 'expense', 'Bazaar', 'Groceries', 125050, 'Cash', 'rice', 2000, 2000, NULL, 'gio-device-123', 1),
                    ('tx-3', '2026-10-03', 'expense', 'Tea', 'Food & Dining', 3000, 'Cash', NULL, 3000, 3500, 3500, 'gio-device-123', 2);
                """.trimIndent()
            )
        }

        val migrator = GioLegacyMigrator(roomDb, legacyFile)
        val firstResult = migrator.migrateIfNeeded()
        assertTrue(firstResult is MigrationResult.Migrated)
        val migrated = firstResult as MigrationResult.Migrated
        assertEquals(3, migrated.transactionCount)
        assertEquals("gio-device-123", migrated.migratedDeviceId)

        // Legacy file must remain intact as backup
        assertTrue(legacyFile.exists())

        val repo = WalletRepository(roomDb, migrator)
        assertEquals("gio-device-123", repo.getDeviceId())
        assertEquals("192.168.1.44:8080", repo.getMeta(WalletRepository.META_LAST_PEER))

        val active = repo.observeTransactions(QueryFilter()).first()
        assertEquals(2, active.size)
        val stats = repo.observeSyncStats().first()
        assertEquals(3, stats.totalRecords)
        assertEquals(2, stats.activeRecords)
        assertEquals(1, stats.deletedRecords)

        // Second run must skip cleanly
        val secondResult = migrator.migrateIfNeeded()
        assertEquals(MigrationResult.Skipped, secondResult)
    }

    @Test
    fun migratesLegacyV1FloatSchemaIntoExactPaisa() = runTest {
        val legacyFile = File(tempDir, "legacy_v1.db")
        SQLiteDatabase.openOrCreateDatabase(legacyFile, null).use { sqlite ->
            sqlite.execSQL(
                """
                CREATE TABLE transactions (
                    id TEXT PRIMARY KEY,
                    date TEXT NOT NULL,
                    type TEXT NOT NULL,
                    benf TEXT NOT NULL,
                    exp_cat TEXT NOT NULL,
                    amount REAL NOT NULL,
                    account TEXT NOT NULL,
                    notes TEXT,
                    created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL,
                    deleted_at INTEGER DEFAULT NULL,
                    device_id TEXT NOT NULL,
                    version INTEGER DEFAULT 1 NOT NULL
                );
                """.trimIndent()
            )
            sqlite.execSQL("CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT NOT NULL);")
            sqlite.execSQL("INSERT INTO meta VALUES ('device_id', 'v1-dev');")
            sqlite.execSQL(
                """
                INSERT INTO transactions VALUES
                    ('a', '2026-10-01', 'expense', 'Snack', 'Food', 0.29, 'Cash', NULL, 1, 1, NULL, 'v1-dev', 1),
                    ('b', '2026-10-02', 'income', 'Client', 'Freelance', 1234.56, 'Account', 'web', 2, 2, NULL, 'v1-dev', 1);
                """.trimIndent()
            )
        }

        val migrator = GioLegacyMigrator(roomDb, legacyFile)
        val result = migrator.migrateIfNeeded() as MigrationResult.Migrated
        assertEquals(2, result.transactionCount)

        val repo = WalletRepository(roomDb, migrator)
        assertEquals(29L, repo.getById("a")?.amountPaisa)
        assertEquals(123456L, repo.getById("b")?.amountPaisa)
    }

    @Test
    fun skipsWhenLegacyFileMissing() = runTest {
        val missing = File(tempDir, "does_not_exist.db")
        val migrator = GioLegacyMigrator(roomDb, missing)
        assertEquals(MigrationResult.Skipped, migrator.migrateIfNeeded())
    }
}
