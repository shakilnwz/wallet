package com.shakilnwz.wallet.data.migration

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.withTransaction
import com.shakilnwz.wallet.data.db.MetaEntity
import com.shakilnwz.wallet.data.db.TransactionEntity
import com.shakilnwz.wallet.data.db.WalletDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToLong

sealed class MigrationResult {
    data class Migrated(
        val transactionCount: Int,
        val migratedDeviceId: String?
    ) : MigrationResult()

    data object Skipped : MigrationResult()

    data class Failed(val error: Throwable) : MigrationResult()
}

/**
 * Migrates transactions (including soft-delete tombstones) and metadata from the
 * legacy Gio/Go SQLite database (`<filesDir>/config/wallet/wallet.db`) into Room.
 * The legacy file is opened read-only and preserved untouched as a backup.
 */
class GioLegacyMigrator(
    private val database: WalletDatabase,
    private val legacyDbFile: File
) {
    constructor(context: Context, database: WalletDatabase) : this(
        database = database,
        legacyDbFile = defaultLegacyDbFile(context)
    )

    suspend fun migrateIfNeeded(force: Boolean = false): MigrationResult = withContext(Dispatchers.IO) {
        if (!legacyDbFile.isFile) {
            return@withContext MigrationResult.Skipped
        }

        val txDao = database.transactionDao()
        val metaDao = database.metaDao()

        if (!force) {
            if (metaDao.get(META_GIO_MIGRATED) == "true") {
                return@withContext MigrationResult.Skipped
            }
            if (txDao.countAll() > 0) {
                return@withContext MigrationResult.Skipped
            }
        }

        runCatching {
            val payload = readLegacyDatabase(legacyDbFile)
            var importedCount = 0
            database.withTransaction {
                if (payload.transactions.isNotEmpty()) {
                    if (!force) {
                        txDao.insertAll(payload.transactions)
                        importedCount = payload.transactions.size
                    } else {
                        for (remote in payload.transactions) {
                            val existing = txDao.getById(remote.id)
                            if (existing == null || remote.updatedAt > existing.updatedAt) {
                                txDao.upsertFromSync(
                                    remote.copy(transferPairId = existing?.transferPairId)
                                )
                                importedCount++
                            }
                        }
                    }
                }

                if (!payload.deviceId.isNullOrBlank() && metaDao.get(META_DEVICE_ID).isNullOrBlank()) {
                    metaDao.set(MetaEntity(META_DEVICE_ID, payload.deviceId))
                }
                if (!payload.lastPeerAddr.isNullOrBlank() && metaDao.get(META_LAST_PEER).isNullOrBlank()) {
                    metaDao.set(MetaEntity(META_LAST_PEER, payload.lastPeerAddr))
                }
                metaDao.set(MetaEntity(META_GIO_MIGRATED, "true"))
            }
            MigrationResult.Migrated(
                transactionCount = importedCount,
                migratedDeviceId = payload.deviceId
            )
        }.getOrElse { MigrationResult.Failed(it) }
    }

    private data class LegacyPayload(
        val transactions: List<TransactionEntity>,
        val deviceId: String?,
        val lastPeerAddr: String?
    )

    private fun readLegacyDatabase(file: File): LegacyPayload {
        SQLiteDatabase.openDatabase(
            file.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        ).use { legacyDb ->
            val txs = if (tableExists(legacyDb, "transactions")) {
                readLegacyTransactions(legacyDb)
            } else {
                emptyList()
            }

            var deviceId: String? = null
            var lastPeer: String? = null
            if (tableExists(legacyDb, "meta")) {
                deviceId = readLegacyMeta(legacyDb, META_DEVICE_ID)
                lastPeer = readLegacyMeta(legacyDb, META_LAST_PEER)
            }

            return LegacyPayload(
                transactions = txs,
                deviceId = deviceId,
                lastPeerAddr = lastPeer
            )
        }
    }

    private fun tableExists(db: SQLiteDatabase, name: String): Boolean {
        db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
            arrayOf(name)
        ).use { cursor ->
            return cursor.moveToFirst()
        }
    }

    private fun readLegacyMeta(db: SQLiteDatabase, key: String): String? {
        db.rawQuery("SELECT value FROM meta WHERE key = ? LIMIT 1", arrayOf(key)).use { cursor ->
            return if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
        }
    }

    private fun readLegacyTransactions(db: SQLiteDatabase): List<TransactionEntity> {
        val columns = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info(transactions)", null).use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIdx >= 0) {
                    columns += cursor.getString(nameIdx)
                }
            }
        }

        val hasAmountPaisa = "amount_paisa" in columns
        val amountCol = if (hasAmountPaisa) "amount_paisa" else "amount"

        val query = """
            SELECT id, date, type, benf, exp_cat, $amountCol, account, notes,
                   created_at, updated_at, deleted_at, device_id, version
            FROM transactions
        """.trimIndent()

        val result = mutableListOf<TransactionEntity>()
        db.rawQuery(query, null).use { c ->
            while (c.moveToNext()) {
                val amountPaisa = if (hasAmountPaisa) {
                    c.getLong(5)
                } else {
                    (c.getDouble(5) * 100.0).roundToLong()
                }
                val notes = if (c.isNull(7)) "" else c.getString(7)
                val deletedAt = if (c.isNull(10)) null else c.getLong(10)
                result += TransactionEntity(
                    id = c.getString(0),
                    date = c.getString(1),
                    type = c.getString(2),
                    benf = c.getString(3),
                    expCat = c.getString(4),
                    amountPaisa = amountPaisa,
                    account = c.getString(6),
                    notes = notes,
                    createdAt = c.getLong(8),
                    updatedAt = c.getLong(9),
                    deletedAt = deletedAt,
                    deviceId = c.getString(11),
                    version = c.getInt(12),
                    transferPairId = null
                )
            }
        }
        return result
    }

    companion object {
        const val META_GIO_MIGRATED = "gio_migrated"
        const val META_DEVICE_ID = "device_id"
        const val META_LAST_PEER = "last_peer_addr"

        fun defaultLegacyDbFile(context: Context): File =
            File(context.filesDir, "config/wallet/wallet.db")
    }
}
