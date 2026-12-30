package com.turbodns.app.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DotWireCodecTest {

    @Test
    fun `buildTcpDnsQuery produces valid RFC 7858 framed query`() {
        val framed = DotWireCodec.buildTcpDnsQuery("example.com", 0x1234)
        val declaredLen = ((framed[0].toInt() and 0xFF) shl 8) or (framed[1].toInt() and 0xFF)
        assertEquals(framed.size - 2, declaredLen)

        // Transaction ID matches
        assertEquals(0x12, framed[2].toInt() and 0xFF)
        assertEquals(0x34, framed[3].toInt() and 0xFF)

        // QDCOUNT = 1
        assertEquals(0x00, framed[6].toInt() and 0xFF)
        assertEquals(0x01, framed[7].toInt() and 0xFF)

        // QNAME starts with length 7 ("example"), then length 3 ("com"), then 0
        assertEquals(7, framed[14].toInt() and 0xFF)
        val firstLabel = String(framed, 15, 7, Charsets.US_ASCII)
        assertEquals("example", firstLabel)
        assertEquals(3, framed[22].toInt() and 0xFF)
        val secondLabel = String(framed, 23, 3, Charsets.US_ASCII)
        assertEquals("com", secondLabel)
        assertEquals(0, framed[26].toInt() and 0xFF)
    }

    @Test
    fun `isValidDnsResponse validates transaction ID, QR bit, and length`() {
        val valid = byteArrayOf(
            0x12, 0x34, 0x81.toByte(), 0x80.toByte(),
            0x00, 0x01, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00
        )
        assertTrue(DotWireCodec.isValidDnsResponse(valid, 0x1234))
        assertFalse(DotWireCodec.isValidDnsResponse(valid, 0x9999))

        val queryNotResponse = valid.clone().apply { this[2] = 0x01 }
        assertFalse(DotWireCodec.isValidDnsResponse(queryNotResponse, 0x1234))

        val truncated = ByteArray(8)
        assertFalse(DotWireCodec.isValidDnsResponse(truncated, 0x1234))
    }
}
