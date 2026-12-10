package com.yamt.android

// Port of YetAnotherMifareTool Utils/Crypto.cs, Extensions/MagicExtension.cs and Builder/ToyBuilder.cs.
object Skylander {
    const val DUMP_SIZE = 1024
    val FACTORY_KEY = ByteArray(6) { 0xFF.toByte() }
    val DEFAULT_ACS = bytes(0x7F, 0x0F, 0x08, 0x69)
    val UNLOCKED_ACS = bytes(0xFF, 0x07, 0x80, 0x69)

    fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    fun crc16(data: ByteArray, size: Int): Int {
        var crc = 0xFFFF
        for (i in 0 until size) {
            crc = crc xor ((data[i].toInt() and 0xFF) shl 8)
            repeat(8) { crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x1021 else crc shl 1 }
            crc = crc and 0xFFFF
        }
        return crc
    }

    private fun crc48(data: ByteArray): Long {
        val poly = 0x42f0e1eba9ea3693L
        var crc = 2L * 2 * 3 * 1103 * 12868356821L
        for (b in data) {
            crc = crc xor ((b.toLong() and 0xFF) shl 40)
            repeat(8) {
                crc = if (crc and 0x800000000000L != 0L) (crc shl 1) xor poly else crc shl 1
                crc = crc and 0xFFFFFFFFFFFFL
            }
        }
        return crc
    }

    /** Key A for [sector]; sector 0 is a fixed key, the rest derive from the 4-byte UID. */
    fun keyA(sector: Int, uid: ByteArray): ByteArray {
        if (sector == 0) {
            val k = 73L * 2017 * 560381651
            return ByteArray(6) { ((k shr (8 * (5 - it))) and 0xFF).toByte() }
        }
        if (uid.size != 4) return ByteArray(6)
        val crc = crc48(byteArrayOf(uid[0], uid[1], uid[2], uid[3], sector.toByte()))
        return ByteArray(6) { ((crc shr (8 * it)) and 0xFF).toByte() }
    }

    fun id(dump: ByteArray) = u16(dump, 0x10)
    fun variant(dump: ByteArray) = u16(dump, 0x1C)
    private fun u16(d: ByteArray, o: Int) = (d[o].toInt() and 0xFF) or ((d[o + 1].toInt() and 0xFF) shl 8)

    /** Imaginators carry a signature tied to the original UID, so they can't be re-keyed to another card. */
    fun hasSignature(dump: ByteArray) = id(dump) != 699 && (variant(dump) shr 12) == 5

    /** Sets every sector's key A for [uid] and makes sector 0 writable, others key-A writable. */
    fun prepare(data: ByteArray, uid: ByteArray): ByteArray {
        for (sector in 0 until 16) {
            val t = sector * 64 + 48
            keyA(sector, uid).copyInto(data, t)
            (if (sector == 0) UNLOCKED_ACS else DEFAULT_ACS).copyInto(data, t + 6)
        }
        return data
    }

    /** Dump as-is (keys/ACs fixed for its own UID). */
    fun fromDump(dump: ByteArray) = prepare(dump.copyOf(DUMP_SIZE), dump.copyOf(4))

    /** Fresh toy on a card whose block 0 can't change: keeps the card's block 0, copies id + variant. */
    fun fromScratch(cardBlock0: ByteArray, dump: ByteArray): ByteArray {
        val d = ByteArray(DUMP_SIZE)
        cardBlock0.copyInto(d, 0, 0, 16)
        dump.copyInto(d, 16, 16, 18)
        dump.copyInto(d, 28, 28, 30)
        val crc = crc16(d, 30)
        d[30] = (crc and 0xFF).toByte()
        d[31] = (crc shr 8).toByte()
        return prepare(d, cardBlock0.copyOf(4))
    }
}
