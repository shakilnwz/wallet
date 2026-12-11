package com.shakilnwz.wallet.sync

import com.shakilnwz.wallet.data.WalletRepository
import com.shakilnwz.wallet.domain.MergeResponseDto
import com.shakilnwz.wallet.domain.PingResponseDto
import com.shakilnwz.wallet.domain.SyncPackageDto
import com.shakilnwz.wallet.domain.TwoWaySyncResult
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import java.util.concurrent.TimeUnit

class KtorSyncClient(
    engine: HttpClientEngine = OkHttp.create {
        config {
            connectTimeout(15, TimeUnit.SECONDS)
            readTimeout(15, TimeUnit.SECONDS)
            writeTimeout(15, TimeUnit.SECONDS)
        }
    }
) {
    private val client = HttpClient(engine) {
        install(ContentNegotiation) {
            json(KtorSyncServer.syncJson)
        }
    }

    fun normalizeAddress(addr: String): String {
        var trimmed = addr.trim()
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            trimmed = "http://$trimmed"
        }
        return trimmed.trimEnd('/')
    }

    private fun checkStatus(resp: HttpResponse) {
        when {
            resp.status.isSuccess() -> return
            resp.status == HttpStatusCode.NotFound -> throw IllegalStateException(
                "Peer is running an older Wallet version; update both devices"
            )
            else -> throw IllegalStateException("Peer returned HTTP ${resp.status.value}")
        }
    }

    suspend fun ping(peerAddr: String): String {
        val url = "${normalizeAddress(peerAddr)}${KtorSyncServer.API_PREFIX}/ping"
        val resp = client.get(url)
        checkStatus(resp)
        return resp.body<PingResponseDto>().deviceId
    }

    suspend fun fullTwoWaySync(
        peerAddr: String,
        repository: WalletRepository
    ): TwoWaySyncResult {
        val base = normalizeAddress(peerAddr)

        // 1. PULL remote package and merge locally
        val pullResp = client.get("$base${KtorSyncServer.API_PREFIX}/package")
        checkStatus(pullResp)
        val remotePkg = pullResp.body<SyncPackageDto>()
        val pulled = repository.importAndMergeSyncPackage(remotePkg)

        // 2. PUSH merged local package to peer
        val localPkg = repository.exportSyncPackage()
        val pushResp = client.post("$base${KtorSyncServer.API_PREFIX}/merge") {
            contentType(ContentType.Application.Json)
            setBody(localPkg)
        }
        checkStatus(pushResp)
        val pushed = pushResp.body<MergeResponseDto>()

        return TwoWaySyncResult(
            pulledInserted = pulled.inserted,
            pulledUpdated = pulled.updated,
            pushedInserted = pushed.inserted,
            pushedUpdated = pushed.updated
        )
    }

    fun close() {
        client.close()
    }
}
