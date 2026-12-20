package com.apkrontgen.core.io

import com.apkrontgen.core.i18n.t

/** Little-endian, sınır denetimli bayt okuyucu. Bozuk/kasıtlı bozulmuş dosyalarda istisna fırlatır, çökmez. */
class LeReader(val bytes: ByteArray) {
    val size: Int get() = bytes.size

    fun u8(off: Int): Int {
        check(off, 1); return bytes[off].toInt() and 0xFF
    }

    fun u16(off: Int): Int {
        check(off, 2)
        return (bytes[off].toInt() and 0xFF) or ((bytes[off + 1].toInt() and 0xFF) shl 8)
    }

    fun u32(off: Int): Long {
        check(off, 4)
        return (bytes[off].toLong() and 0xFF) or
            ((bytes[off + 1].toLong() and 0xFF) shl 8) or
            ((bytes[off + 2].toLong() and 0xFF) shl 16) or
            ((bytes[off + 3].toLong() and 0xFF) shl 24)
    }

    /** İşaretli 32 bit (indeks alanlarında -1 = "yok"). */
    fun i32(off: Int): Int = u32(off).toInt()

    fun inBounds(off: Int, len: Int): Boolean = off >= 0 && len >= 0 && off.toLong() + len <= bytes.size

    private fun check(off: Int, len: Int) {
        if (!inBounds(off, len)) throw MalformedDataException(t("Okuma sınır dışı: $off+$len / ${bytes.size}", "Read out of bounds: $off+$len / ${bytes.size}"))
    }
}

class MalformedDataException(message: String) : RuntimeException(message)
