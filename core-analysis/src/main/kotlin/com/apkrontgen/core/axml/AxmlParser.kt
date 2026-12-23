package com.apkrontgen.core.axml

import com.apkrontgen.core.io.LeReader
import com.apkrontgen.core.io.MalformedDataException
import com.apkrontgen.core.i18n.t

/**
 * Android ikili XML (AXML) ayrıştırıcısı: AndroidManifest.xml ve res/xml altındaki XML dosyaları.
 *
 * Bilinçli olarak hoşgörülü: Android'in kabul edip birçok aracın reddettiği bozulmalara
 * (yanlış başlık boyutları, fazladan chunk'lar, karartılmış öznitelik adları) dayanıklıdır.
 */
object AxmlParser {
    private const val RES_XML_TYPE = 0x0003
    private const val RES_XML_RESOURCE_MAP_TYPE = 0x0180
    private const val RES_XML_START_ELEMENT = 0x0102
    private const val RES_XML_END_ELEMENT = 0x0103
    private const val RES_XML_CDATA = 0x0104
    private const val RES_XML_START_NAMESPACE = 0x0100

    /** V23: gerçek manifestler 10 seviyeyi geçmez; daha derindeki elemanlar ağaca eklenmez (yığın ve süre güvenliği). */
    const val MAX_DEPTH = 256

    fun parse(bytes: ByteArray): XmlElement = parseDocument(bytes).root

    /** Kök eleman + ad alanı bildirimleri (yeniden yazmak için gerekir). */
    fun parseDocument(bytes: ByteArray): AxmlDocument {
        val r = LeReader(bytes)
        if (r.size < 8) throw MalformedDataException(t("AXML çok kısa", "AXML too short"))
        val type = r.u16(0)
        if (type != RES_XML_TYPE && type != 0x0000) throw MalformedDataException(t("AXML değil (tür 0x%04x)", "Not AXML (type 0x%04x)").format(type))
        // Android de dosya başlığının boyutuna değil, chunk'lara bakar; ilk chunk 8. bayttan başlar.
        var off = r.u16(2).coerceIn(8, 64)
        var pool: StringPool? = null
        var resMap = IntArray(0)
        val stack = ArrayDeque<XmlElement>()
        var root: XmlElement? = null
        val namespaces = mutableListOf<Pair<String, String>>()
        var skipDepth = 0
        var skipped = 0

        while (off + 8 <= r.size) {
            val chunkType = r.u16(off)
            val headerSize = r.u16(off + 2)
            val chunkSize = r.u32(off + 4).toInt()
            if (chunkSize < 8 || off.toLong() + chunkSize > r.size) {
                // Son chunk'ın boyutu taşabilir; elimizdekini kullanıp dur.
                if (root != null) break
                throw MalformedDataException(t("Geçersiz chunk boyutu $chunkSize @ $off", "Invalid chunk size $chunkSize @ $off"))
            }
            when (chunkType) {
                StringPool.TYPE -> if (pool == null) pool = StringPool.parse(r, off)
                RES_XML_RESOURCE_MAP_TYPE -> {
                    val n = (chunkSize - headerSize) / 4
                    resMap = IntArray(n.coerceAtLeast(0)) { r.i32(off + headerSize + it * 4) }
                }
                RES_XML_START_NAMESPACE -> {
                    val prefix = str(pool, r.i32(off + headerSize)) ?: ""
                    val uri = str(pool, r.i32(off + headerSize + 4)) ?: ""
                    if (uri.isNotEmpty() && namespaces.none { it.second == uri }) namespaces += prefix to uri
                }
                RES_XML_START_ELEMENT -> if (stack.size >= MAX_DEPTH || skipDepth > 0) { skipDepth++; skipped++ } else {
                    val el = readStartElement(r, off, headerSize, pool, resMap)
                    el.line = r.i32(off + 8)
                    if (stack.isEmpty()) {
                        if (root == null) root = el
                    } else stack.last().children.add(el)
                    stack.addLast(el)
                }
                RES_XML_END_ELEMENT -> if (skipDepth > 0) skipDepth-- else if (stack.isNotEmpty()) stack.removeLast()
                RES_XML_CDATA -> if (stack.isNotEmpty()) {
                    val t = str(pool, r.i32(off + headerSize))
                    if (t != null) stack.last().text = (stack.last().text ?: "") + t
                }
                else -> Unit // namespace, CDATA, bilinmeyen chunk'lar atlanır
            }
            off += chunkSize
        }
        return AxmlDocument(root ?: throw MalformedDataException(t("AXML'de kök eleman yok", "No root element in AXML")), namespaces, skipped)
    }

    private fun readStartElement(r: LeReader, off: Int, headerSize: Int, pool: StringPool?, resMap: IntArray): XmlElement {
        val ext = off + headerSize
        val ns = str(pool, r.i32(ext))
        val name = str(pool, r.i32(ext + 4)) ?: ""
        val attrStart = r.u16(ext + 8)
        val attrSize = r.u16(ext + 10).let { if (it < 20) 20 else it }
        val attrCount = r.u16(ext + 12)
        val attrs = ArrayList<XmlAttr>(attrCount)
        for (i in 0 until attrCount) {
            val a = ext + attrStart + i * attrSize
            if (!r.inBounds(a, 20)) break
            val aNs = str(pool, r.i32(a))
            val nameIdx = r.i32(a + 4)
            val resId = if (nameIdx in resMap.indices) resMap[nameIdx] else 0
            val poolName = str(pool, nameIdx)
            val aName = AndroidAttrs.names[resId] ?: poolName ?: (if (resId != 0) "attr_0x%08x".format(resId) else "?")
            val raw = str(pool, r.i32(a + 8))
            val dataType = r.u8(a + 15)
            val data = r.i32(a + 16)
            val rawValue = raw ?: if (dataType == ResType.STRING) str(pool, data) else null
            attrs += XmlAttr(aNs, aName, resId, rawValue, dataType, data, poolName)
        }
        return XmlElement(ns, name, attrs)
    }

    private fun str(pool: StringPool?, idx: Int): String? = if (idx < 0) null else pool?.get(idx)
}
