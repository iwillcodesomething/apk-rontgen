package com.apkrontgen.core.arsc

import com.apkrontgen.core.axml.ResType
import com.apkrontgen.core.axml.StringPool
import com.apkrontgen.core.io.LeReader
import com.apkrontgen.core.io.MalformedDataException
import com.apkrontgen.core.i18n.t

/**
 * resources.arsc için asgari çözücü: bir kaynak kimliğini (0xPPTTEEEE) basit değere
 * (string, dosya yolu, sayı, boolean) çevirir. Varsayılan yapılandırma tercih edilir.
 * Stiller/diziler gibi karmaşık girdiler çözülmez (gerekmiyor).
 */
class ArscTable private constructor(
    private val globalPool: StringPool?,
    private val entries: Map<Int, List<Candidate>>,
    private val typeNames: Map<Int, String>,
) {
    data class Value(val dataType: Int, val data: Int, val string: String?, val typeName: String?)

    private data class Candidate(val isDefault: Boolean, val dataType: Int, val data: Int)

    fun resolve(resId: Int, depth: Int = 0): Value? {
        val list = entries[resId] ?: return null
        val c = list.firstOrNull { it.isDefault } ?: list.first()
        if (c.dataType == ResType.REFERENCE && depth < 5 && c.data != resId) return resolve(c.data, depth + 1)
        val s = if (c.dataType == ResType.STRING) globalPool?.get(c.data) else null
        return Value(c.dataType, c.data, s, typeNames[resId and 0xFFFF0000.toInt()])
    }

    fun resolveString(resId: Int): String? = resolve(resId)?.string

    /** Genel string havuzundaki tüm değerler (adres taraması için). */
    fun allStrings(): Sequence<String> = sequence {
        val p = globalPool ?: return@sequence
        for (i in 0 until p.count) p[i]?.let { yield(it) }
    }

    companion object {
        private const val RES_TABLE_TYPE = 0x0002
        private const val RES_TABLE_PACKAGE_TYPE = 0x0200
        private const val RES_TABLE_TYPE_TYPE = 0x0201
        private const val FLAG_SPARSE = 0x01
        private const val FLAG_OFFSET16 = 0x02
        private const val ENTRY_FLAG_COMPLEX = 0x0001
        private const val ENTRY_FLAG_COMPACT = 0x0008

        fun parse(bytes: ByteArray): ArscTable {
            val r = LeReader(bytes)
            if (r.u16(0) != RES_TABLE_TYPE) throw MalformedDataException(t("resources.arsc değil", "Not a resources.arsc file"))
            var off = r.u16(2)
            var global: StringPool? = null
            val entries = HashMap<Int, MutableList<Candidate>>()
            val typeNames = HashMap<Int, String>()
            while (off + 8 <= r.size) {
                val type = r.u16(off)
                val size = r.u32(off + 4).toInt()
                if (size < 8 || off.toLong() + size > r.size) break
                when (type) {
                    StringPool.TYPE -> if (global == null) global = StringPool.parse(r, off)
                    RES_TABLE_PACKAGE_TYPE -> runCatching { parsePackage(r, off, size, entries, typeNames) }
                }
                off += size
            }
            return ArscTable(global, entries, typeNames)
        }

        private fun parsePackage(
            r: LeReader, p: Int, size: Int,
            entries: HashMap<Int, MutableList<Candidate>>, typeNames: HashMap<Int, String>,
        ) {
            val pkgId = r.u32(p + 8).toInt() and 0xFF
            val headerSize = r.u16(p + 2)
            val typeStringsOff = r.u32(p + 268).toInt()
            val typePool = if (typeStringsOff > 0 && r.inBounds(p + typeStringsOff, 28) &&
                r.u16(p + typeStringsOff) == StringPool.TYPE
            ) StringPool.parse(r, p + typeStringsOff) else null
            var off = p + headerSize
            val end = p + size
            while (off + 8 <= end) {
                val type = r.u16(off)
                val csize = r.u32(off + 4).toInt()
                if (csize < 8 || off.toLong() + csize > end) break
                if (type == RES_TABLE_TYPE_TYPE) runCatching { parseType(r, off, pkgId, typePool, entries, typeNames) }
                off += csize
            }
        }

        private fun parseType(
            r: LeReader, t: Int, pkgId: Int, typePool: StringPool?,
            entries: HashMap<Int, MutableList<Candidate>>, typeNames: HashMap<Int, String>,
        ) {
            val headerSize = r.u16(t + 2)
            val typeId = r.u8(t + 8)
            val flags = r.u8(t + 9)
            val entryCount = r.u32(t + 12).toInt()
            val entriesStart = r.u32(t + 16).toInt()
            val configSize = r.u32(t + 20).toInt()
            var isDefault = true
            for (i in 4 until configSize.coerceAtMost(headerSize - 20)) if (r.u8(t + 20 + i) != 0) { isDefault = false; break }
            val prefix = (pkgId shl 24) or (typeId shl 16)
            typePool?.get(typeId - 1)?.let { typeNames[prefix] = it }
            val idx = t + headerSize
            val base = t + entriesStart
            fun add(entryIndex: Int, entryOff: Int) {
                val e = base + entryOff
                if (!r.inBounds(e, 8)) return
                val eflags = r.u16(e + 2)
                val (dt, data) = when {
                    eflags and ENTRY_FLAG_COMPACT != 0 -> (eflags ushr 8) to r.i32(e + 4)
                    eflags and ENTRY_FLAG_COMPLEX != 0 -> return
                    else -> {
                        val v = e + r.u16(e)
                        r.u8(v + 3) to r.i32(v + 4)
                    }
                }
                entries.getOrPut(prefix or (entryIndex and 0xFFFF)) { mutableListOf() } += Candidate(isDefault, dt, data)
            }
            when {
                flags and FLAG_SPARSE != 0 -> for (i in 0 until entryCount) {
                    add(r.u16(idx + i * 4), r.u16(idx + i * 4 + 2) * 4)
                }
                flags and FLAG_OFFSET16 != 0 -> for (i in 0 until entryCount) {
                    val v = r.u16(idx + i * 2)
                    if (v != 0xFFFF) add(i, v * 4)
                }
                else -> for (i in 0 until entryCount) {
                    val v = r.u32(idx + i * 4)
                    if (v != 0xFFFFFFFFL) add(i, v.toInt())
                }
            }
        }
    }
}
