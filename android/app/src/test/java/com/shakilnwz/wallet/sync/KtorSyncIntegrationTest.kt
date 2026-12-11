package com.shakilnwz.wallet.sync

import androidx.room.Room
import com.shakilnwz.wallet.data.WalletRepository
import com.shakilnwz.wallet.data.db.WalletDatabase
import com.shakilnwz.wallet.domain.AccountType
import com.shakilnwz.wallet.domain.QueryFilter
import com.shakilnwz.wallet.domain.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KtorSyncIntegrationTest {
    private lateinit var serverDb: WalletDatabase
    private lateinit var clientDb: WalletDatabase
    private lateinit var serverRepo: WalletRepository
    private lateinit var clientRepo: WalletRepository
    private lateinit var client: KtorSyncClient

    @Before
    fun setup() {
        val ctx = RuntimeEnvironment.getApplication()
        serverDb = Room.inMemoryDatabaseBuilder(ctx, WalletDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        clientDb = Room.inMemoryDatabaseBuilder(ctx, WalletDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        serverRepo = WalletRepository(serverDb)
        clientRepo = WalletRepository(clientDb)
        client = KtorSyncClient()
    }

    @After
    fun teardown() {
        client.close()
        serverDb.close()
        clientDb.close()
    }

    @Test
    fun pingAndTwoWaySyncReconcileBothDevicesAndTombstones() = runBlocking {
        val serverTx = serverRepo.addTransaction(
            date = "2026-10-01",
            type = TransactionType.INCOME,
            benf = "Salary",
            expCat = "Salary",
            amountPaisa = 50000_00L,
            account = AccountType.BANK
        )
        val clientTx = clientRepo.addTransaction(
            date = "2026-10-02",
            type = TransactionType.EXPENSE,
            benf = "Coffee",
            expCat = "Food & Dining",
            amountPaisa = 300_00L,
            account = AccountType.CASH
        )
        val deletedOnClient = clientRepo.addTransaction(
            date = "2026-10-03",
            type = TransactionType.EXPENSE,
            benf = "Temp",
            expCat = "Other",
            amountPaisa = 100_00L,
            account = AccountType.CASH
        )
        clientRepo.softDeleteTransaction(deletedOnClient.id)

        val mergeCount = AtomicInteger(0)
        val server = KtorSyncServer(serverRepo) {
            mergeCount.incrementAndGet()
        }
        val port = server.start(0)
        try {
            val addr = "127.0.0.1:$port"
            val pingedDeviceId = client.ping(addr)
            assertEquals(serverRepo.getDeviceId(), pingedDeviceId)

            val res1 = client.fullTwoWaySync(addr, clientRepo)
            assertEquals(1, res1.pulledInserted)
            assertEquals(2, res1.pushedInserted)
            assertEquals(1, mergeCount.get())

            val serverActive = serverRepo.observeTransactions(QueryFilter()).first()
            val clientActive = clientRepo.observeTransactions(QueryFilter()).first()
            assertEquals(2, serverActive.size)
            assertEquals(2, clientActive.size)
            assertEquals(serverActive.map { it.id }.toSet(), clientActive.map { it.id }.toSet())
            assertTrue(serverActive.any { it.id == serverTx.id })
            assertTrue(serverActive.any { it.id == clientTx.id })

            // Repeat sync is a no-op
            val res2 = client.fullTwoWaySync(addr, clientRepo)
            assertEquals(0, res2.pulledInserted)
            assertEquals(0, res2.pulledUpdated)
            assertEquals(0, res2.pushedInserted)
            assertEquals(0, res2.pushedUpdated)
        } finally {
            server.stop()
        }
    }

    @Test
    fun rejectsWrongHttpMethodsAndOversizedPayloads() = runBlocking {
        val server = KtorSyncServer(serverRepo, maxMergeBytes = 1024L)
        val port = server.start(0)
        val http = OkHttpClient()
        try {
            val base = "http://127.0.0.1:$port/sync/v2"

            val postPing = http.newCall(
                Request.Builder().url("$base/ping").post("".toRequestBody()).build()
            ).execute()
            assertEquals(405, postPing.code)
            postPing.close()

            val deletePkg = http.newCall(
                Request.Builder().url("$base/package").delete().build()
            ).execute()
            assertEquals(405, deletePkg.code)
            deletePkg.close()

            val getMerge = http.newCall(
                Request.Builder().url("$base/merge").get().build()
            ).execute()
            assertEquals(405, getMerge.code)
            getMerge.close()

            val bigJson = ("{\"device_id\":\"d\",\"timestamp\":1,\"records\":[],\"pad\":\"" +
                "x".repeat(2048) + "\"}").toRequestBody("application/json".toMediaType())
            val hugeResp = http.newCall(
                Request.Builder().url("$base/merge").post(bigJson).build()
            ).execute()
            assertEquals(413, hugeResp.code)
            hugeResp.close()
        } finally {
            server.stop()
        }
    }
}
