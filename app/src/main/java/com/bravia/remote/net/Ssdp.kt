package com.bravia.remote.net

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

data class SsdpHit(val ip: String, val server: String, val st: String)

object Ssdp {
    private val searchTargets = listOf(
        "urn:schemas-sony-com:service:IRCC:1",
        "urn:schemas-sony-com:service:ScalarWebAPI:1",
        "urn:schemas-upnp-org:device:MediaRenderer:1",
    )

    fun looksLikeSony(headers: Map<String, String>): Boolean {
        val blob = headers.values.joinToString(" ").lowercase()
        return "sony" in blob || "bravia" in blob
    }

    fun parse(text: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        text.lineSequence().drop(1).forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) map[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
        }
        return map
    }

    suspend fun discover(context: Context, timeoutMs: Long = 4000): List<SsdpHit> = withContext(Dispatchers.IO) {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = wifi?.createMulticastLock("bravia-ssdp")?.apply {
            setReferenceCounted(false)
            acquire()
        }
        val found = LinkedHashMap<String, SsdpHit>()
        val socket = DatagramSocket().apply { soTimeout = 600 }
        try {
            val group = InetAddress.getByName("239.255.255.250")
            repeat(2) {
                for (st in searchTargets) {
                    val msg = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n" +
                        "MAN: \"ssdp:discover\"\r\nMX: 2\r\nST: $st\r\n\r\n"
                    val bytes = msg.toByteArray()
                    socket.send(DatagramPacket(bytes, bytes.size, group, 1900))
                }
            }
            val deadline = System.currentTimeMillis() + timeoutMs
            val buf = ByteArray(2048)
            while (System.currentTimeMillis() < deadline) {
                try {
                    val p = DatagramPacket(buf, buf.size)
                    socket.receive(p)
                    val headers = parse(String(p.data, 0, p.length))
                    if (looksLikeSony(headers)) {
                        val ip = p.address.hostAddress ?: continue
                        found.putIfAbsent(ip, SsdpHit(ip, headers["server"] ?: "", headers["st"] ?: ""))
                    }
                } catch (e: SocketTimeoutException) {
                    // keep listening until the deadline
                }
            }
        } finally {
            socket.close()
            if (lock?.isHeld == true) lock.release()
        }
        found.values.toList()
    }
}
