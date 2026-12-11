package com.shakilnwz.wallet.sync

import com.shakilnwz.wallet.data.WalletRepository
import com.shakilnwz.wallet.domain.MergeResponseDto
import com.shakilnwz.wallet.domain.PingResponseDto
import com.shakilnwz.wallet.domain.SyncPackageDto
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.net.BindException

class KtorSyncServer(
    private val repository: WalletRepository,
    private val maxMergeBytes: Long = MAX_MERGE_BYTES,
    private val onMerge: () -> Unit = {}
) {
    private val mutex = Mutex()
    private var server: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null
    private var boundPort: Int = 0

    val isRunning: Boolean
        get() = server != null

    val port: Int
        get() = boundPort

    suspend fun start(preferredPort: Int = DEFAULT_PORT): Int = mutex.withLock {
        server?.let { return boundPort }

        val started = try {
            createAndStart(preferredPort)
        } catch (_: BindException) {
            createAndStart(0)
        }
        server = started
        boundPort = started.engine.resolvedConnectors().firstOrNull()?.port ?: preferredPort
        return boundPort
    }

    suspend fun stop() {
        mutex.withLock {
            val current = server ?: return
            server = null
            boundPort = 0
            runCatching { current.stop(gracePeriodMillis = 200, timeoutMillis = 1000) }
        }
    }

    private fun createAndStart(
        port: Int
    ): EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration> {
        val instance = embeddedServer(CIO, port = port, host = "0.0.0.0") {
            install(ContentNegotiation) {
                json(syncJson)
            }
            routing {
                route("$API_PREFIX/ping") {
                    get {
                        val devId = repository.getDeviceId()
                        call.respond(
                            PingResponseDto(
                                deviceId = devId,
                                status = "ready",
                                timestamp = System.currentTimeMillis()
                            )
                        )
                    }
                    handle {
                        call.respondText("Method not allowed", status = HttpStatusCode.MethodNotAllowed)
                    }
                }

                route("$API_PREFIX/package") {
                    get {
                        val pkg = repository.exportSyncPackage()
                        call.respond(pkg)
                    }
                    handle {
                        call.respondText("Method not allowed", status = HttpStatusCode.MethodNotAllowed)
                    }
                }

                route("$API_PREFIX/merge") {
                    post {
                        val contentLen = call.request.headers[HttpHeaders.ContentLength]?.toLongOrNull()
                        if (contentLen != null && contentLen > maxMergeBytes) {
                            call.respondText(
                                "Payload exceeds size limit",
                                status = HttpStatusCode.PayloadTooLarge
                            )
                            return@post
                        }

                        val channel = call.receiveChannel()
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val read = channel.readAvailable(buf, 0, buf.size)
                            if (read < 0) break
                            total += read
                            if (total > maxMergeBytes) {
                                call.respondText(
                                    "Payload exceeds size limit",
                                    status = HttpStatusCode.PayloadTooLarge
                                )
                                return@post
                            }
                            out.write(buf, 0, read)
                        }

                        val pkg = try {
                            syncJson.decodeFromString<SyncPackageDto>(out.toString(Charsets.UTF_8.name()))
                        } catch (e: Exception) {
                            call.respondText(
                                "invalid payload: ${e.message}",
                                contentType = ContentType.Text.Plain,
                                status = HttpStatusCode.BadRequest
                            )
                            return@post
                        }

                        val result = repository.importAndMergeSyncPackage(pkg)
                        if (result.inserted + result.updated > 0) {
                            onMerge()
                        }
                        call.respond(
                            MergeResponseDto(
                                inserted = result.inserted,
                                updated = result.updated,
                                skipped = result.skipped
                            )
                        )
                    }
                    handle {
                        call.respondText("Method not allowed", status = HttpStatusCode.MethodNotAllowed)
                    }
                }
            }
        }
        instance.start(wait = false)
        return instance
    }

    companion object {
        const val API_PREFIX = "/sync/v2"
        const val DEFAULT_PORT = 8080
        const val MAX_MERGE_BYTES = 50L * 1024L * 1024L

        val syncJson: Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
