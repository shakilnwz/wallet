package com.shakilnwz.wallet.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.shakilnwz.wallet.domain.AccountType
import com.shakilnwz.wallet.domain.SyncTransactionDto
import com.shakilnwz.wallet.domain.Transaction
import com.shakilnwz.wallet.domain.TransactionType

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["date"], name = "idx_tx_date"),
        Index(value = ["type"], name = "idx_tx_type"),
        Index(value = ["exp_cat"], name = "idx_tx_cat"),
        Index(value = ["deleted_at"], name = "idx_tx_deleted"),
        Index(value = ["transfer_pair_id"], name = "idx_tx_transfer_pair")
    ]
)
data class TransactionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "date")
    val date: String,
    @ColumnInfo(name = "type")
    val type: String,
    @ColumnInfo(name = "benf")
    val benf: String,
    @ColumnInfo(name = "exp_cat")
    val expCat: String,
    @ColumnInfo(name = "amount_paisa")
    val amountPaisa: Long,
    @ColumnInfo(name = "account")
    val account: String,
    @ColumnInfo(name = "notes")
    val notes: String?,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long? = null,
    @ColumnInfo(name = "device_id")
    val deviceId: String,
    @ColumnInfo(name = "version")
    val version: Int = 1,
    @ColumnInfo(name = "transfer_pair_id")
    val transferPairId: String? = null
)

@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey
    @ColumnInfo(name = "key")
    val key: String,
    @ColumnInfo(name = "value")
    val value: String
)

fun TransactionEntity.toDomain(): Transaction = Transaction(
    id = id,
    date = date,
    type = TransactionType.fromWire(type),
    benf = benf,
    expCat = expCat,
    amountPaisa = amountPaisa,
    account = AccountType.fromWire(account),
    notes = notes ?: "",
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    deviceId = deviceId,
    version = version,
    transferPairId = transferPairId
)

fun TransactionEntity.toSyncDto(): SyncTransactionDto = SyncTransactionDto(
    id = id,
    date = date,
    type = type,
    benf = benf,
    expCat = expCat,
    amountPaisa = amountPaisa,
    account = account,
    notes = notes ?: "",
    createdAt = createdAt,
    updatedAt = updatedAt,
    deletedAt = deletedAt,
    deviceId = deviceId,
    version = version
)

fun SyncTransactionDto.toEntity(existingTransferPairId: String? = null): TransactionEntity =
    TransactionEntity(
        id = id,
        date = date,
        type = type,
        benf = benf,
        expCat = expCat,
        amountPaisa = amountPaisa,
        account = account,
        notes = notes,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        deviceId = deviceId,
        version = version,
        transferPairId = existingTransferPairId
    )
