package com.bravia.remote

import com.bravia.remote.model.AppMatcher
import com.bravia.remote.model.CapabilityResolver
import com.bravia.remote.model.Key
import com.bravia.remote.model.KeyStatus
import com.bravia.remote.model.TvApp
import com.bravia.remote.net.Ssdp
import com.bravia.remote.net.Wol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {
    @Test
    fun tvListDecidesSupport() {
        val list = mapOf("Confirm" to "CODE_OK", "volumeup" to "CODE_VOL", "Netflix" to "CODE_NF")
        val (codes, statuses) = CapabilityResolver.resolve(list)
        assertEquals("CODE_OK", codes[Key.OK])
        assertEquals(KeyStatus.SUPPORTED, statuses[Key.OK])
        assertEquals("CODE_VOL", codes[Key.VOL_UP]) // case-insensitive
        assertEquals(KeyStatus.UNSUPPORTED, statuses[Key.GUIDE])
        assertNull(codes[Key.GUIDE])
    }

    @Test
    fun fallbackIsMarkedUnverified() {
        val (codes, statuses) = CapabilityResolver.resolve(null)
        assertEquals(KeyStatus.UNVERIFIED, statuses[Key.MUTE])
        assertEquals("AAAAAQAAAAEAAAAUAw==", codes[Key.MUTE])
        assertEquals(KeyStatus.UNSUPPORTED, statuses[Key.SETTINGS]) // no known code
    }

    @Test
    fun digitFallbackCodes() {
        assertEquals("AAAAAQAAAAEAAAAAAw==", Key.NUM1.fallback)
        assertEquals("AAAAAQAAAAEAAAAIAw==", Key.NUM9.fallback)
        assertEquals("AAAAAQAAAAEAAAAJAw==", Key.NUM0.fallback)
    }

    @Test
    fun wakeOnLanPacket() {
        val p = Wol.packet("00:11:22:33:44:55")
        assertEquals(102, p.size)
        assertEquals(0xFF.toByte(), p[0])
        assertEquals(0x55.toByte(), p[101])
        assertEquals(0x11.toByte(), p[6 + 1])
    }

    @Test(expected = IllegalArgumentException::class)
    fun badMacRejected() {
        Wol.packet("00:11:22")
    }

    @Test
    fun appMatchingPrefersExactTitle() {
        val apps = listOf(TvApp("YouTube Kids", "kids"), TvApp("YouTube", "yt"))
        assertEquals("yt", AppMatcher.find(apps, listOf("YouTube"))?.uri)
        assertNull(AppMatcher.find(apps, listOf("Netflix")))
    }

    @Test
    fun ssdpParsing() {
        val reply = "HTTP/1.1 200 OK\r\nST: urn:schemas-sony-com:service:IRCC:1\r\nSERVER: Linux UPnP/1.0 Sony-BRAVIA/1.0\r\n\r\n"
        val h = Ssdp.parse(reply)
        assertTrue(Ssdp.looksLikeSony(h))
        assertFalse(Ssdp.looksLikeSony(mapOf("server" to "SomeRouter")))
    }
}
