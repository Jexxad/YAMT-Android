package com.yamt.android

import org.junit.Assert.assertEquals
import org.junit.Test

// Expected values generated from the original C# Crypto.cs.
class SkylanderTest {
    private fun hex(b: ByteArray) = b.joinToString("") { "%02X".format(it) }
    private val uid = Skylander.bytes(0x12, 0x34, 0x56, 0x78)

    @Test fun keys() {
        assertEquals("4B0B20107CCB", hex(Skylander.keyA(0, uid)))
        assertEquals("231550B9AF28", hex(Skylander.keyA(1, uid)))
        assertEquals("2897EB5F19C6", hex(Skylander.keyA(15, uid)))
    }

    @Test fun crc16() {
        val d = ByteArray(32)
        d[16] = 0x1C; d[29] = 0x30
        assertEquals(0xCC2F, Skylander.crc16(d, 30))
    }

    @Test fun fromScratchKeepsCardUid() {
        val block0 = ByteArray(16) { it.toByte() }
        val dump = ByteArray(1024).also { it[16] = 0x1C; it[29] = 0x30 }
        val d = Skylander.fromScratch(block0, dump)
        assertEquals(hex(block0), hex(d.copyOf(16)))
        assertEquals(0x1C, Skylander.id(d))
        assertEquals(hex(Skylander.keyA(1, block0.copyOf(4))), hex(d.copyOfRange(112, 118)))
        assertEquals(hex(Skylander.UNLOCKED_ACS), hex(d.copyOfRange(54, 58)))
    }
}
