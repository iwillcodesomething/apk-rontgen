package com.apkrontgen.core.axml

/** Res_value veri türleri (yalnızca kullandıklarımız). */
object ResType {
    const val NULL = 0x00
    const val REFERENCE = 0x01
    const val ATTRIBUTE = 0x02
    const val STRING = 0x03
    const val FLOAT = 0x04
    const val INT_DEC = 0x10
    const val INT_HEX = 0x11
    const val INT_BOOLEAN = 0x12
}

data class XmlAttr(
    val namespace: String?,
    /** Çözülmüş ad: bilinen android öznitelik kimliği varsa ondan, yoksa string havuzundan. */
    val name: String,
    /** android:* özniteliklerinin kaynak kimliği (0 = yok). Karartılmış adlara karşı asıl dayanak budur. */
    val resourceId: Int,
    val rawValue: String?,
    val dataType: Int,
    val data: Int,
    /** String havuzundaki özgün ad (yeniden yazarken korunur; çözülmüş addan farklı olabilir). */
    val poolName: String? = null,
) {
    val isAndroid: Boolean get() = resourceId ushr 24 == 0x01 || namespace == AndroidAttrs.NS

    /** Değeri metin olarak: string ise string, boolean ise true/false, referans ise @0x7f... */
    fun valueString(): String = when {
        rawValue != null -> rawValue
        dataType == ResType.INT_BOOLEAN -> (data != 0).toString()
        dataType == ResType.REFERENCE -> "@0x%08x".format(data)
        dataType == ResType.ATTRIBUTE -> "?0x%08x".format(data)
        dataType == ResType.INT_HEX -> "0x%x".format(data)
        dataType == ResType.FLOAT -> java.lang.Float.intBitsToFloat(data).toString()
        else -> data.toString()
    }

    fun boolValue(): Boolean? = when {
        dataType == ResType.INT_BOOLEAN -> data != 0
        rawValue == "true" -> true
        rawValue == "false" -> false
        else -> null
    }

    fun intValue(): Int? = when (dataType) {
        ResType.INT_DEC, ResType.INT_HEX -> data
        else -> rawValue?.toIntOrNull()
    }
}

data class XmlElement(
    val namespace: String?,
    val name: String,
    var attributes: List<XmlAttr>,
    val children: MutableList<XmlElement> = mutableListOf(),
) {
    /** Eleman içindeki metin (AXML CDATA chunk'ı), ör. <domain>ornek.com</domain>. */
    var text: String? = null

    /** Kaynak satır numarası (yeniden yazarken korunur). */
    var line: Int = 0

    /** android: özniteliği, önce kaynak kimliğiyle, bulunamazsa adla. */
    fun androidAttr(id: Int, name: String): XmlAttr? =
        attributes.firstOrNull { it.resourceId == id } ?: attributes.firstOrNull { it.isAndroid && it.name == name && it.resourceId == 0 }

    fun plainAttr(name: String): XmlAttr? = attributes.firstOrNull { it.name == name && it.resourceId == 0 && it.namespace.isNullOrEmpty() }

    fun childrenNamed(n: String): List<XmlElement> = children.filter { it.name == n }

    /** Ön sıralı gezinme. V23: yinelemeli (açık yığınla); kasıtlı derin iç içe dosyada yığın taşmaz, süre doğrusal. */
    fun walk(): Sequence<XmlElement> = sequence {
        val stack = ArrayDeque<XmlElement>()
        stack.addLast(this@XmlElement)
        while (stack.isNotEmpty()) {
            val el = stack.removeLast()
            yield(el)
            for (i in el.children.indices.reversed()) stack.addLast(el.children[i])
        }
    }

    /** İnsan okuyabilir XML (fikstür ve hata ayıklama için). */
    fun toXmlString(indent: String = ""): String = buildString {
        append(indent).append('<').append(name)
        if (indent.isEmpty()) append(" xmlns:android=\"${AndroidAttrs.NS}\"")
        for (a in attributes) {
            val prefix = if (a.isAndroid) "android:" else ""
            append(' ').append(prefix).append(a.name).append("=\"").append(escape(a.valueString())).append('"')
        }
        if (children.isEmpty()) append(" />\n") else {
            append(">\n")
            children.forEach { append(it.toXmlString("$indent  ")) }
            append(indent).append("</").append(name).append(">\n")
        }
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")
}

/** Ayrıştırılmış AXML belgesi: kök + ad alanı bildirimleri (önek → URI). */
data class AxmlDocument(val root: XmlElement, val namespaces: List<Pair<String, String>>, val skippedDeepElements: Int = 0)
