package com.zentv.launcher.net

import android.content.Context
import android.net.ConnectivityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.SocketTimeoutException
import kotlin.random.Random

data class DnsServer(
    val provider: String,
    val ip: String,
    /** Nom d'hôte DNS-over-TLS (DNS privé Android 9+), null si non supporté. */
    val dotHost: String?,
    val note: String = "",
)

data class DnsResult(
    val server: DnsServer,
    val medianMs: Double?,
    val minMs: Double?,
    val lossPct: Int,
)

/**
 * Mesure la latence réelle de résolution DNS (requêtes UDP/53 brutes),
 * plus représentative qu'un simple ping ICMP souvent bloqué sur Android.
 */
class DnsTester {

    val servers = listOf(
        DnsServer("Cloudflare", "1.1.1.1", "one.one.one.one"),
        DnsServer("Cloudflare", "1.0.0.1", "one.one.one.one"),
        DnsServer("Google", "8.8.8.8", "dns.google"),
        DnsServer("Google", "8.8.4.4", "dns.google"),
        DnsServer("Quad9", "9.9.9.9", "dns.quad9.net", "malware"),
        DnsServer("AdGuard", "94.140.14.14", "dns.adguard-dns.com", "ads"),
        DnsServer("OpenDNS", "208.67.222.222", null),
        DnsServer("CleanBrowsing", "185.228.168.9", "security-filter-dns.cleanbrowsing.org", "malware"),
        DnsServer("Control D", "76.76.2.0", "p0.freedns.controld.com"),
        DnsServer("Mullvad", "194.242.2.2", "dns.mullvad.net", "privacy"),
    )

    /** DNS actuellement fourni par le réseau (box Topnet / Ooredoo / Orange / TT…). */
    fun systemDnsServers(context: Context): List<DnsServer> {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return emptyList()
        val lp = runCatching { cm.getLinkProperties(cm.activeNetwork) }.getOrNull() ?: return emptyList()
        return lp.dnsServers.filterIsInstance<Inet4Address>().mapNotNull { it.hostAddress }
            .distinct().map { DnsServer("ISP / Box", it, null, "current") }
    }

    private val domains = listOf("google.com", "youtube.com", "facebook.com", "netflix.com", "wikipedia.org")

    suspend fun test(server: DnsServer, rounds: Int = 2): DnsResult = withContext(Dispatchers.IO) {
        val samples = mutableListOf<Double>()
        var lost = 0
        val address = InetAddress.getByName(server.ip)
        runCatching {
            DatagramSocket().use { socket ->
                socket.soTimeout = 1500
                repeat(rounds) {
                    for (domain in domains) {
                        ensureActive()
                        val id = Random.nextInt(1, 65535)
                        val query = buildQuery(id, domain)
                        val buffer = ByteArray(1024)
                        try {
                            val t0 = System.nanoTime()
                            socket.send(DatagramPacket(query, query.size, address, 53))
                            while (true) {
                                val packet = DatagramPacket(buffer, buffer.size)
                                socket.receive(packet)
                                val rid = ((buffer[0].toInt() and 0xff) shl 8) or (buffer[1].toInt() and 0xff)
                                if (packet.length >= 12 && rid == id) break
                            }
                            samples += (System.nanoTime() - t0) / 1_000_000.0
                        } catch (e: SocketTimeoutException) {
                            lost++
                        } catch (e: IOException) {
                            lost++
                        }
                    }
                }
            }
        }
        val total = rounds * domains.size
        val sorted = samples.sorted()
        DnsResult(
            server = server,
            medianMs = sorted.takeIf { it.isNotEmpty() }?.let { it[it.size / 2] },
            minMs = sorted.firstOrNull(),
            lossPct = if (samples.isEmpty()) 100 else (lost * 100 / total),
        )
    }

    /** Requête DNS de type A, classe IN, récursion demandée. */
    private fun buildQuery(id: Int, domain: String): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(id shr 8); out.write(id and 0xff)
        out.write(0x01); out.write(0x00)       // RD = 1
        out.write(0x00); out.write(0x01)       // QDCOUNT = 1
        repeat(6) { out.write(0x00) }          // AN/NS/AR = 0
        domain.split('.').forEach { label ->
            val bytes = label.toByteArray(Charsets.US_ASCII)
            out.write(bytes.size); out.write(bytes)
        }
        out.write(0x00)
        out.write(0x00); out.write(0x01)       // QTYPE A
        out.write(0x00); out.write(0x01)       // QCLASS IN
        return out.toByteArray()
    }
}
