package com.zentv.launcher.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

enum class SpeedPhase { IDLE, PING, DOWNLOAD, UPLOAD, DONE, ERROR }

data class SpeedState(
    val phase: SpeedPhase = SpeedPhase.IDLE,
    val pingMs: Double? = null,
    val jitterMs: Double? = null,
    val downloadMbps: Double? = null,
    val uploadMbps: Double? = null,
    val liveMbps: Double = 0.0,
    /** Code du datacenter Cloudflare utilisé (ex. TUN = Tunis, MRS = Marseille). */
    val colo: String? = null,
)

/**
 * Test de débit multi-connexions sur le réseau Cloudflare (PoP le plus proche, souvent Tunis).
 * Durées adaptées aux connexions tunisiennes (ADSL/VDSL/4G/fibre) : chauffe exclue du résultat.
 */
class SpeedTester(base: OkHttpClient) {

    private val client = base.newBuilder()
        .cache(null)
        .protocols(listOf(Protocol.HTTP_1_1)) // une connexion TCP par flux parallèle
        .connectionPool(ConnectionPool(8, 1, TimeUnit.MINUTES))
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val base = "https://speed.cloudflare.com"
    private val payload = Random.nextBytes(64 * 1024)

    fun run(): Flow<SpeedState> = channelFlow {
        var state = SpeedState(phase = SpeedPhase.PING)
        send(state)
        try {
            // ---- Ping / gigue (connexion déjà établie => RTT applicatif) ----
            val req = Request.Builder().url("$base/__down?bytes=0").build()
            client.newCall(req).execute().use { r ->
                state = state.copy(colo = r.header("cf-ray")?.substringAfterLast('-', "")?.ifBlank { null })
            }
            val samples = (1..10).map {
                val t0 = System.nanoTime()
                client.newCall(req).execute().use { it.body?.bytes() }
                (System.nanoTime() - t0) / 1_000_000.0
            }
            val sorted = samples.sorted()
            val jitter = samples.zipWithNext { a, b -> abs(a - b) }.average()
            state = state.copy(pingMs = sorted[sorted.size / 2], jitterMs = jitter, phase = SpeedPhase.DOWNLOAD)
            send(state)

            // ---- Téléchargement : 4 flux, 10 s ----
            val down = measure(workers = 4, durationMs = 10_000, warmupMs = 2_000,
                onLive = { state = state.copy(liveMbps = it); send(state) }) { counter, end ->
                val r = client.newCall(Request.Builder().url("$base/__down?bytes=50000000").build()).execute()
                r.use {
                    val input = it.body?.byteStream() ?: return@use
                    val buf = ByteArray(64 * 1024)
                    while (System.nanoTime() < end) {
                        val n = input.read(buf)
                        if (n < 0) break
                        counter.addAndGet(n.toLong())
                    }
                }
            }
            state = state.copy(downloadMbps = down, liveMbps = 0.0, phase = SpeedPhase.UPLOAD)
            send(state)

            // ---- Envoi : 3 flux, 8 s ----
            val up = measure(workers = 3, durationMs = 8_000, warmupMs = 1_500,
                onLive = { state = state.copy(liveMbps = it); send(state) }) { counter, end ->
                val body = CountingBody(20L * 1024 * 1024, counter, end, payload)
                client.newCall(Request.Builder().url("$base/__up").post(body).build()).execute().close()
            }
            state = state.copy(uploadMbps = up, liveMbps = 0.0, phase = SpeedPhase.DONE)
            send(state)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            send(state.copy(phase = SpeedPhase.ERROR, liveMbps = 0.0))
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun ProducerScope<SpeedState>.measure(
        workers: Int,
        durationMs: Long,
        warmupMs: Long,
        onLive: suspend (Double) -> Unit,
        transfer: (AtomicLong, Long) -> Unit,
    ): Double {
        val counter = AtomicLong()
        val start = System.nanoTime()
        val end = start + durationMs * 1_000_000
        var warmBytes = -1L
        var warmTime = 0L
        coroutineScope {
            repeat(workers) {
                launch(Dispatchers.IO) {
                    while (isActive && System.nanoTime() < end) {
                        try { transfer(counter, end) } catch (e: IOException) { delay(150) }
                    }
                }
            }
            launch {
                var lastBytes = 0L
                var lastTime = start
                while (System.nanoTime() < end) {
                    delay(250)
                    val now = System.nanoTime()
                    val bytes = counter.get()
                    onLive(mbps(bytes - lastBytes, now - lastTime))
                    lastBytes = bytes; lastTime = now
                    if (warmBytes < 0 && now - start >= warmupMs * 1_000_000) { warmBytes = bytes; warmTime = now }
                }
            }
        }
        if (warmBytes < 0) { warmBytes = 0; warmTime = start }
        return mbps(counter.get() - warmBytes, end - warmTime)
    }

    private fun mbps(bytes: Long, nanos: Long): Double =
        if (nanos <= 0) 0.0 else bytes * 8.0 / (nanos / 1e9) / 1e6

    private class CountingBody(
        private val size: Long,
        private val counter: AtomicLong,
        private val end: Long,
        private val chunk: ByteArray,
    ) : RequestBody() {
        override fun contentType() = "application/octet-stream".toMediaType()
        override fun contentLength() = size
        override fun writeTo(sink: BufferedSink) {
            var written = 0L
            while (written < size) {
                if (System.nanoTime() > end) throw IOException("time up")
                val n = min(chunk.size.toLong(), size - written).toInt()
                sink.write(chunk, 0, n)
                sink.flush()
                written += n
                counter.addAndGet(n.toLong())
            }
        }
    }
}
