package com.bravia.remote.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

object Wol {
    /** Builds the 102-byte magic packet. Throws IllegalArgumentException on a malformed MAC. */
    fun packet(mac: String): ByteArray {
        val parts = mac.trim().split(':', '-')
        require(parts.size == 6) { "MAC address must have 6 bytes" }
        val macBytes = ByteArray(6) { i ->
            parts[i].toInt(16).also { require(it in 0..255) { "Bad MAC byte" } }.toByte()
        }
        val out = ByteArray(6 + 16 * 6)
        for (i in 0 until 6) out[i] = 0xFF.toByte()
        for (r in 0 until 16) macBytes.copyInto(out, 6 + r * 6)
        return out
    }

    suspend fun send(mac: String) = withContext(Dispatchers.IO) {
        val data = packet(mac)
        DatagramSocket().use { s ->
            s.broadcast = true
            val addr = InetAddress.getByName("255.255.255.255")
            for (port in intArrayOf(9, 7)) s.send(DatagramPacket(data, data.size, addr, port))
        }
    }
}
