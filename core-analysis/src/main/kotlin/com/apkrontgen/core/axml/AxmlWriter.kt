package com.apkrontgen.core.axml

import java.io.ByteArrayOutputStream
import com.apkrontgen.core.i18n.t

/**
 * [AxmlDocument] → Android ikili XML (AXML).
 *
 * Temizlenmiş kopya (V7) için manifesti yeniden yazar. Biçim aapt2 çıktısını izler:
 * UTF-16 string havuzu, kaynak kimliği olan öznitelik adları havuzun başında ve kaynak
 * haritasıyla eşli, öznitelikler kaynak kimliğine göre sıralı, id/class/style dizinleri dolu.
 */
object AxmlWriter {
    private const val RES_XML_TYPE = 0x0003
    private const val RES_STRING_POOL_TYPE = 0x0001
    private const val RES_XML_RESOURCE_MAP_TYPE = 0x0180
    private const val RES_XML_START_NAMESPACE = 0x0100
    private const val RES_XML_END_NAMESPACE = 0x0101
    private const val RES_XML_START_ELEMENT = 0x0102
    private const val RES_XML_END_ELEMENT = 0x0103
    private const val RES_XML_CDATA = 0x0104

    fun write(doc: AxmlDocument): ByteArray {
        val pool = PoolBuilder()
        // 1) Kaynak kimlikli öznitelik adları: havuzun başında, kaynak haritasıyla aynı sırada.
        val resIds = LinkedHashMap<Int, String>()
        doc.root.walk().forEach { el ->
            el.attributes.filter { it.resourceId != 0 }.sortedBy { it.resourceId.toUInt() }.forEach { a ->
                resIds.getOrPut(a.resourceId) { a.poolName ?: AndroidAttrs.names[a.resourceId] ?: a.name }
            }
        }
        resIds.entries.sortedBy { it.key.toUInt() }.forEach { pool.addResAttr(it.key, it.value) }
        // 2) Diğer tüm dizgiler.
        doc.namespaces.forEach { (p, u) -> pool.add(p); pool.add(u) }
        doc.root.walk().forEach { el ->
            el.namespace?.let(pool::add)
            pool.add(el.name)
            el.attributes.forEach { a ->
                a.namespace?.let(pool::add)
                if (a.resourceId == 0) pool.add(a.poolName ?: a.name)
                a.rawValue?.let(pool::add)
            }
            el.text?.let(pool::add)
        }

        val body = ByteArrayOutputStream()
        body.write(pool.toChunk())
        if (pool.resMap.isNotEmpty()) {
            val c = Chunk(RES_XML_RESOURCE_MAP_TYPE, 8)
            pool.resMap.forEach { c.i32(it) }
            body.write(c.bytes())
        }
        val firstLine = doc.root.line.coerceAtLeast(1)
        for ((p, u) in doc.namespaces) body.write(nsChunk(RES_XML_START_NAMESPACE, firstLine, pool.idx(p), pool.idx(u)))
        writeElement(body, doc.root, pool)
        for ((p, u) in doc.namespaces.asReversed()) body.write(nsChunk(RES_XML_END_NAMESPACE, firstLine, pool.idx(p), pool.idx(u)))

        val out = Chunk(RES_XML_TYPE, 8)
        out.raw(body.toByteArray())
        return out.bytes()
    }

    private fun writeElement(out: ByteArrayOutputStream, el: XmlElement, pool: PoolBuilder) {
        val attrs = el.attributes.sortedWith(compareBy<XmlAttr>({ if (it.resourceId == 0) 1 else 0 }, { it.resourceId.toUInt() }))
        val line = el.line.coerceAtLeast(1)
        val c = Chunk(RES_XML_START_ELEMENT, 16)
        c.i32(line); c.i32(-1)
        c.i32(el.namespace?.let(pool::idx) ?: -1)
        c.i32(pool.idx(el.name))
        c.u16(20); c.u16(20); c.u16(attrs.size)
        fun special(n: String) = attrs.indexOfFirst { it.resourceId == 0 && it.namespace.isNullOrEmpty() && it.name == n } + 1
        c.u16(special("id")); c.u16(special("class")); c.u16(special("style"))
        for (a in attrs) {
            c.i32(a.namespace?.let(pool::idx) ?: -1)
            c.i32(if (a.resourceId != 0) pool.resAttrIdx(a.resourceId) else pool.idx(a.poolName ?: a.name))
            val rawIdx = a.rawValue?.let(pool::idx) ?: -1
            c.i32(rawIdx)
            c.u16(8); c.u8(0); c.u8(a.dataType)
            c.i32(if (a.dataType == ResType.STRING) rawIdx else a.data)
        }
        out.write(c.bytes())
        el.text?.let { t ->
            val cd = Chunk(RES_XML_CDATA, 16)
            cd.i32(line); cd.i32(-1); cd.i32(pool.idx(t))
            cd.u16(8); cd.u8(0); cd.u8(ResType.NULL); cd.i32(0)
            out.write(cd.bytes())
        }
        el.children.forEach { writeElement(out, it, pool) }
        val e = Chunk(RES_XML_END_ELEMENT, 16)
        e.i32(line); e.i32(-1)
        e.i32(el.namespace?.let(pool::idx) ?: -1)
        e.i32(pool.idx(el.name))
        out.write(e.bytes())
    }

    private fun nsChunk(type: Int, line: Int, prefix: Int, uri: Int): ByteArray {
        val c = Chunk(type, 16)
        c.i32(line); c.i32(-1); c.i32(prefix); c.i32(uri)
        return c.bytes()
    }

    /** Dizgi havuzu: kaynak kimlikli adlar ayrı girdiler (aynı metin başka yerde de geçebilir). */
    private class PoolBuilder {
        val strings = ArrayList<String>()
        val resMap = ArrayList<Int>()
        private val index = HashMap<String, Int>()
        private val resIndex = HashMap<Int, Int>()

        fun addResAttr(id: Int, name: String) {
            resIndex[id] = strings.size
            strings += name
            resMap += id
        }

        fun add(s: String) {
            if (s !in index) { index[s] = strings.size; strings += s }
        }

        fun idx(s: String): Int = index[s] ?: error(t("Havuzda yok: $s", "Not in string pool: $s"))
        fun resAttrIdx(id: Int): Int = resIndex[id] ?: error(t("Kaynak kimliği havuzda yok: $id", "Resource ID not in pool: $id"))

        fun toChunk(): ByteArray {
            val data = ByteArrayOutputStream()
            val offsets = IntArray(strings.size)
            strings.forEachIndexed { i, s ->
                offsets[i] = data.size()
                val n = s.length
                if (n > 0x7FFF) {
                    le16(data, 0x8000 or (n ushr 16)); le16(data, n and 0xFFFF)
                } else le16(data, n)
                s.forEach { ch -> le16(data, ch.code) }
                le16(data, 0)
            }
            while (data.size() % 4 != 0) data.write(0)
            val c = Chunk(RES_STRING_POOL_TYPE, 28)
            c.i32(strings.size); c.i32(0); c.i32(0) // stringCount, styleCount, flags (UTF-16)
            c.i32(28 + strings.size * 4); c.i32(0) // stringsStart, stylesStart
            offsets.forEach { c.i32(it) }
            c.raw(data.toByteArray())
            return c.bytes()
        }

        private fun le16(o: ByteArrayOutputStream, v: Int) { o.write(v and 0xFF); o.write((v ushr 8) and 0xFF) }
    }

    /** Başlık (tür, başlık boyutu, toplam boyut) + gövde; boyut bytes() anında yazılır. */
    private class Chunk(private val type: Int, private val headerSize: Int) {
        private val buf = ByteArrayOutputStream()
        fun u8(v: Int) = buf.write(v and 0xFF)
        fun u16(v: Int) { u8(v); u8(v ushr 8) }
        fun i32(v: Int) { u16(v and 0xFFFF); u16(v ushr 16) }
        fun raw(b: ByteArray) = buf.write(b)
        fun bytes(): ByteArray {
            val body = buf.toByteArray()
            val total = 8 + body.size
            val o = ByteArrayOutputStream(total)
            fun w16(v: Int) { o.write(v and 0xFF); o.write((v ushr 8) and 0xFF) }
            w16(type); w16(headerSize); w16(total and 0xFFFF); w16(total ushr 16)
            o.write(body)
            return o.toByteArray()
        }
    }
}
