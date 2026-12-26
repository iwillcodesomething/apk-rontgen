package com.apkrontgen.core.dex

import com.apkrontgen.core.io.LeReader
import com.apkrontgen.core.io.MalformedDataException
import com.apkrontgen.core.i18n.t

/**
 * Asgari DEX okuyucusu: string, tür ve metot tabloları ile sınıf tanımları; ayrıca her metodun bayt kodunu
 * yürüterek "hangi sınıf hangi metodu çağırıyor / hangi string sabitini kullanıyor" ilişkisini çıkarır.
 * Bayt kodu çözülmez, yalnızca invoke-* ve const-string komutlarının hedefleri okunur.
 */
class DexFile private constructor(private val r: LeReader) {
    val stringCount = r.u32(56).toInt()
    private val stringIdsOff = r.u32(60).toInt()
    val typeCount = r.u32(64).toInt()
    private val typeIdsOff = r.u32(68).toInt()
    val fieldCount = r.u32(80).toInt()
    private val fieldIdsOff = r.u32(84).toInt()
    val methodCount = r.u32(88).toInt()
    private val methodIdsOff = r.u32(92).toInt()
    val classDefCount = r.u32(96).toInt()
    private val classDefsOff = r.u32(100).toInt()

    private val stringCache = arrayOfNulls<String>(stringCount.coerceIn(0, 5_000_000))

    /**
     * V23: iş bütçesi. Geçerli bir DEX'te her metot kendi kodunu taşır; toplam taranan komut birimi dosya boyutunu
     * aşamaz. Bozuk bir dosya aynı kodu milyonlarca metoda gösterebilir; aynı kod bir kez taranır ve toplam iş
     * dosya boyutuyla sınırlanır (zaman sınırı: kötü niyetli dosya taramayı kilitleyemez).
     */
    private var budget: Long = 4L * r.size + 1_000_000
    private class CodeScan(val invoked: IntArray, val strings: IntArray, val fields: IntArray)
    private val codeCache = HashMap<Int, CodeScan>()

    private fun spend(n: Long) {
        budget -= n
        if (budget < 0) throw MalformedDataException(t("DEX iş sınırı aşıldı (bozuk veya kasıtlı şişirilmiş dosya)", "DEX work limit exceeded (corrupt or deliberately inflated file)"))
    }

    init {
        if (stringCount !in 0..5_000_000 || typeCount !in 0..1_000_000 || methodCount !in 0..1_000_000 || classDefCount !in 0..1_000_000 ||
            fieldCount !in 0..1_000_000)
            throw MalformedDataException(t("DEX tablo boyutları geçersiz", "Invalid DEX table sizes"))
    }

    fun string(idx: Int): String? {
        if (idx !in 0 until stringCount) return null
        stringCache[idx]?.let { return it }
        val s = runCatching {
            var p = r.u32(stringIdsOff + idx * 4).toInt()
            // uleb128 utf16 uzunluğu
            var shift = 0
            var len = 0
            while (true) {
                val b = r.u8(p++)
                len = len or ((b and 0x7F) shl shift)
                if (b and 0x80 == 0 || shift > 28) break
                shift += 7
            }
            Mutf8.decode(r, p, len)
        }.getOrNull()
        stringCache[idx] = s
        return s
    }

    /** "Lcom/ornek/Sinif;" biçiminde tür tanımlayıcısı. */
    fun typeDescriptor(idx: Int): String? = if (idx in 0 until typeCount) string(r.i32(typeIdsOff + idx * 4)) else null

    fun methodRef(idx: Int): MethodRef? {
        if (idx !in 0 until methodCount) return null
        val o = methodIdsOff + idx * 8
        val cls = typeDescriptor(r.u16(o)) ?: return null
        val name = string(r.i32(o + 4)) ?: return null
        return MethodRef(descriptorToClassName(cls), name)
    }

    /** V31: statik alan okumasının (sget) ait olduğu sınıf, ör. android.provider.ContactsContract${'$'}Contacts. */
    fun fieldClass(idx: Int): String? {
        if (idx !in 0 until fieldCount) return null
        return runCatching { typeDescriptor(r.u16(fieldIdsOff + idx * 8))?.let(::descriptorToClassName) }.getOrNull()
    }

    /** Tanımlı her sınıf için: ad, çağırdığı metotlar, kullandığı string sabitleri ve okuduğu statik alanlar. */
    fun forEachClass(block: (ClassCode) -> Unit) {
        for (i in 0 until classDefCount) {
            val o = classDefsOff + i * 32
            val name = typeDescriptor(r.i32(o))?.let(::descriptorToClassName) ?: continue
            val classDataOff = r.u32(o + 24).toInt()
            val sc = Scan()
            val defined = ArrayList<Int>()
            if (classDataOff != 0) runCatching { scanClassData(classDataOff, sc, defined) }
            block(ClassCode(name, sc.invoked, sc.strings, defined, sc.fields))
        }
    }

    private class Scan {
        val invoked = HashSet<Int>(); val strings = HashSet<Int>(); val fields = HashSet<Int>()
    }

    private fun scanClassData(off: Int, sc: Scan, defined: MutableList<Int>) {
        val p = intArrayOf(off)
        val staticFields = uleb(p); val instanceFields = uleb(p)
        val direct = uleb(p); val virtual = uleb(p)
        // Her alan/metot kaydı en az 2-3 bayt tutar: kalan bayttan fazla kayıt olamaz.
        val left = (r.size - off).toLong()
        if (staticFields < 0 || instanceFields < 0 || direct < 0 || virtual < 0 ||
            2L * (staticFields.toLong() + instanceFields) + 3L * (direct.toLong() + virtual) > left)
            throw MalformedDataException(t("DEX sınıf verisi sayıları geçersiz", "Invalid DEX class data counts"))
        spend(staticFields.toLong() + instanceFields + direct + virtual)
        repeat(staticFields + instanceFields) { uleb(p); uleb(p) }
        for (list in listOf(direct, virtual)) {
            var idx = 0
            repeat(list) {
                idx += uleb(p); uleb(p) // method_idx_diff, access_flags
                defined += idx
                val codeOff = uleb(p)
                if (codeOff != 0) scanCode(codeOff, sc)
            }
        }
    }

    private fun scanCode(codeOff: Int, sc: Scan) {
        codeCache[codeOff]?.let { c ->
            c.invoked.forEach { sc.invoked += it }; c.strings.forEach { sc.strings += it }
            c.fields.forEach { sc.fields += it }; spend(1); return
        }
        val one = Scan()
        try { scanCodeOnce(codeOff, one) } finally {
            if (codeCache.size < 200_000) codeCache[codeOff] = CodeScan(one.invoked.toIntArray(), one.strings.toIntArray(), one.fields.toIntArray())
            sc.invoked += one.invoked; sc.strings += one.strings; sc.fields += one.fields
        }
    }

    private fun scanCodeOnce(codeOff: Int, sc: Scan) {
        val invoked = sc.invoked; val strings = sc.strings
        val insnsSize = r.u32(codeOff + 12).toInt()
        val base = codeOff + 16
        if (insnsSize < 0 || !r.inBounds(base, insnsSize * 2)) return
        spend(insnsSize.toLong())
        var pc = 0
        while (pc < insnsSize) {
            val unit = r.u16(base + pc * 2)
            val op = unit and 0xFF
            val width = when {
                op == 0x00 && unit != 0 -> payloadWidth(base + pc * 2, unit)
                else -> OP_WIDTH[op]
            }
            when (op) {
                0x1a -> strings += r.u16(base + pc * 2 + 2)
                0x1b -> strings += r.i32(base + pc * 2 + 2)
                in 0x60..0x66 -> sc.fields += r.u16(base + pc * 2 + 2)
                in 0x6e..0x72, in 0x74..0x78, 0xfa, 0xfb -> invoked += r.u16(base + pc * 2 + 2)
            }
            // Taşmaya karşı: genişlik kalan koddan büyükse (bozuk payload boyutu) dur.
            if (width <= 0 || width > insnsSize - pc) return
            pc += width
        }
    }

    private fun payloadWidth(at: Int, unit: Int): Int = when (unit) {
        0x0100 -> 4 + r.u16(at + 2) * 2
        0x0200 -> 2 + r.u16(at + 2) * 4
        0x0300 -> {
            val w = r.u16(at + 2); val n = r.u32(at + 4)
            (4 + (n * w + 1) / 2).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }
        else -> 1
    }

    private fun uleb(p: IntArray): Int {
        var result = 0
        var shift = 0
        while (true) {
            val b = r.u8(p[0]++)
            result = result or ((b and 0x7F) shl shift)
            if (b and 0x80 == 0 || shift > 28) return result
            shift += 7
        }
    }

    data class MethodRef(val className: String, val name: String) {
        override fun toString() = "$className.$name"
    }

    class ClassCode(
        val name: String, val invokedMethods: Set<Int>, val stringIds: Set<Int>, val definedMethods: List<Int>,
        val staticFieldIds: Set<Int> = emptySet(),
    )

    companion object {
        fun parse(bytes: ByteArray): DexFile {
            if (bytes.size < 112 || bytes[0] != 'd'.code.toByte() || bytes[1] != 'e'.code.toByte() || bytes[2] != 'x'.code.toByte())
                throw MalformedDataException(t("DEX değil", "Not a DEX file"))
            return DexFile(LeReader(bytes))
        }

        fun descriptorToClassName(d: String): String =
            if (d.startsWith("L") && d.endsWith(";")) d.substring(1, d.length - 1).replace('/', '.') else d

        /** Dalvik komut genişlikleri (16 bitlik birim). Kullanılmayan kodlar 1 sayılır. */
        private val OP_WIDTH = IntArray(256) { 1 }.also { w ->
            fun set(range: IntRange, v: Int) = range.forEach { w[it] = v }
            set(0x02..0x02, 2); set(0x03..0x03, 3); set(0x05..0x05, 2); set(0x06..0x06, 3); set(0x08..0x08, 2); set(0x09..0x09, 3)
            set(0x13..0x13, 2); set(0x14..0x14, 3); set(0x15..0x16, 2); set(0x17..0x17, 3); set(0x18..0x18, 5); set(0x19..0x19, 2)
            set(0x1a..0x1a, 2); set(0x1b..0x1b, 3); set(0x1c..0x1c, 2); set(0x1f..0x20, 2); set(0x22..0x23, 2); set(0x24..0x26, 3)
            set(0x29..0x29, 2); set(0x2a..0x2c, 3); set(0x2d..0x3d, 2); set(0x44..0x6d, 2); set(0x6e..0x72, 3); set(0x74..0x78, 3)
            set(0x90..0xaf, 2); set(0xd0..0xe2, 2); set(0xfa..0xfb, 4); set(0xfc..0xfd, 3); set(0xfe..0xff, 2)
        }
    }
}

/** Değiştirilmiş UTF-8 (DEX string kodlaması) çözücüsü. */
internal object Mutf8 {
    fun decode(r: LeReader, start: Int, utf16Len: Int): String {
        val sb = StringBuilder(utf16Len.coerceIn(0, 1 shl 16))
        var p = start
        while (true) {
            val a = r.u8(p++)
            if (a == 0) break
            when {
                a < 0x80 -> sb.append(a.toChar())
                a and 0xE0 == 0xC0 -> { val b = r.u8(p++); sb.append((((a and 0x1F) shl 6) or (b and 0x3F)).toChar()) }
                a and 0xF0 == 0xE0 -> {
                    val b = r.u8(p++); val c = r.u8(p++)
                    sb.append((((a and 0x0F) shl 12) or ((b and 0x3F) shl 6) or (c and 0x3F)).toChar())
                }
                else -> sb.append('\uFFFD')
            }
            if (sb.length > 1_000_000) break
        }
        return sb.toString()
    }
}
