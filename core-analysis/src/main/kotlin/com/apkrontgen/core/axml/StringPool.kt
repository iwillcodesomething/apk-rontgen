package com.apkrontgen.core.axml

import com.apkrontgen.core.io.LeReader
import com.apkrontgen.core.io.MalformedDataException
import com.apkrontgen.core.i18n.t

/** ResStringPool (hem AXML hem resources.arsc içinde). UTF-8 ve UTF-16 destekler; bozuk girdide boş string döner. */
class StringPool private constructor(private val strings: Array<String?>) {
    val count: Int get() = strings.size

    operator fun get(index: Int): String? = if (index in strings.indices) strings[index] else null

    companion object {
        const val TYPE = 0x0001
        private const val UTF8_FLAG = 0x100

        /** [start] chunk başlangıcı. */
        fun parse(r: LeReader, start: Int): StringPool {
            val headerSize = r.u16(start + 2)
            val chunkSize = r.u32(start + 4).toInt()
            val count = r.u32(start + 8).toInt()
            val flags = r.u32(start + 16).toInt()
            val stringsStart = r.u32(start + 20).toInt()
            if (count < 0 || count > 2_000_000) throw MalformedDataException(t("String sayısı geçersiz: $count", "Invalid string count: $count"))
            val utf8 = flags and UTF8_FLAG != 0
            val offsetsBase = start + headerSize
            val dataBase = start + stringsStart
            val end = (start.toLong() + chunkSize).coerceAtMost(r.size.toLong()).toInt()
            val out = arrayOfNulls<String>(count)
            for (i in 0 until count) {
                out[i] = runCatching {
                    val off = dataBase + r.u32(offsetsBase + i * 4).toInt()
                    if (off < 0 || off >= end) null else if (utf8) readUtf8(r, off) else readUtf16(r, off)
                }.getOrNull()
            }
            return StringPool(out)
        }

        private fun readUtf8(r: LeReader, off: Int): String {
            var p = off
            // utf16 uzunluğu (1 veya 2 bayt), sonra utf8 bayt uzunluğu (1 veya 2 bayt)
            p += if (r.u8(p) and 0x80 != 0) 2 else 1
            var len = r.u8(p)
            if (len and 0x80 != 0) {
                len = ((len and 0x7F) shl 8) or r.u8(p + 1); p += 2
            } else p += 1
            if (!r.inBounds(p, len)) throw MalformedDataException(t("UTF-8 string sınır dışı", "UTF-8 string out of bounds"))
            return String(r.bytes, p, len, Charsets.UTF_8)
        }

        private fun readUtf16(r: LeReader, off: Int): String {
            var p = off
            var len = r.u16(p)
            if (len and 0x8000 != 0) {
                len = ((len and 0x7FFF) shl 16) or r.u16(p + 2); p += 4
            } else p += 2
            if (!r.inBounds(p, len * 2)) throw MalformedDataException(t("UTF-16 string sınır dışı", "UTF-16 string out of bounds"))
            return String(r.bytes, p, len * 2, Charsets.UTF_16LE)
        }
    }
}
