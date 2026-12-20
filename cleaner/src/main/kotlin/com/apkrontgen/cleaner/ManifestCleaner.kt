package com.apkrontgen.cleaner

import com.apkrontgen.core.axml.AndroidAttrs
import com.apkrontgen.core.axml.AxmlDocument
import com.apkrontgen.core.axml.ResType
import com.apkrontgen.core.axml.XmlAttr
import com.apkrontgen.core.axml.XmlElement

/** Manifest üzerinde seçilen değişiklikleri uygular; yapılan her değişikliği düz Türkçe listeler. */
object ManifestCleaner {
    private val COMPONENT_TAGS = setOf("activity", "activity-alias", "service", "receiver", "provider")
    private val PERMISSION_TAGS = setOf("uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m")

    fun apply(doc: AxmlDocument, options: List<CleanOption>): List<String> {
        val changes = mutableListOf<String>()
        val root = doc.root
        val pkg = root.plainAttr("package")?.valueString().orEmpty()
        val app = root.childrenNamed("application").firstOrNull()

        val removePerms = options.filter { it.kind == CleanOption.Kind.REMOVE_PERMISSION }.map { it.target }.toSet()
        if (removePerms.isNotEmpty()) {
            val removed = root.children.filter { it.name in PERMISSION_TAGS && nameOf(it) in removePerms }
            root.children.removeAll(removed)
            removed.mapNotNull(::nameOf).distinct().forEach { changes += "İzin kaldırıldı: $it" }
        }

        val disable = options.filter { it.kind == CleanOption.Kind.DISABLE_COMPONENT }.map { it.target }.toSet()
        if (disable.isNotEmpty() && app != null) {
            app.children.filter { it.name in COMPONENT_TAGS }.forEach { c ->
                val full = qualify(pkg, nameOf(c)) ?: return@forEach
                if (full in disable) {
                    setBool(c, AndroidAttrs.ENABLED, "enabled", false)
                    changes += "Bileşen kapatıldı: $full"
                }
            }
        }

        val unexport = options.filter { it.kind == CleanOption.Kind.UNEXPORT_COMPONENT }.map { it.target }.toSet()
        if (unexport.isNotEmpty() && app != null) {
            app.children.filter { it.name in COMPONENT_TAGS }.forEach { c ->
                val full = qualify(pkg, nameOf(c)) ?: return@forEach
                if (full in unexport) {
                    setBool(c, AndroidAttrs.EXPORTED, "exported", false)
                    changes += "Bileşen dışa kapatıldı: $full"
                }
            }
        }

        if (app != null) {
            if (options.any { it.kind == CleanOption.Kind.DEBUGGABLE_OFF }) {
                setBool(app, AndroidAttrs.DEBUGGABLE, "debuggable", false)
                changes += "Hata ayıklama modu kapatıldı (android:debuggable=\"false\")"
            }
            if (options.any { it.kind == CleanOption.Kind.ALLOW_BACKUP_OFF }) {
                setBool(app, AndroidAttrs.ALLOW_BACKUP, "allowBackup", false)
                changes += "Yedekten veri çıkarma kapatıldı (android:allowBackup=\"false\")"
            }
            if (options.any { it.kind == CleanOption.Kind.CLEARTEXT_OFF }) {
                setBool(app, AndroidAttrs.USES_CLEARTEXT_TRAFFIC, "usesCleartextTraffic", false)
                changes += "Şifresiz (http) bağlantı izni kapatıldı (android:usesCleartextTraffic=\"false\")"
                if (app.attributes.any { it.resourceId == AndroidAttrs.NETWORK_SECURITY_CONFIG }) {
                    app.attributes = app.attributes.filterNot { it.resourceId == AndroidAttrs.NETWORK_SECURITY_CONFIG }
                    changes += "Gevşek ağ güvenliği yapılandırması devreden çıkarıldı (Android'in güvenli varsayılanı kullanılır)"
                }
            }
            options.filter { it.kind == CleanOption.Kind.TRACKER_OPT_OUT }.flatMap { o ->
                o.target.split(',').filter { '=' in it }.map { it.substringBefore('=') to (it.substringAfter('=') == "true") }
            }.distinctBy { it.first }.forEach { (key, value) ->
                run {
                    val existing = app.childrenNamed("meta-data").firstOrNull { nameOf(it) == key }
                    if (existing != null) {
                        existing.attributes = existing.attributes.filterNot { it.resourceId == AndroidAttrs.VALUE || it.resourceId == AndroidAttrs.RESOURCE }
                        setBool(existing, AndroidAttrs.VALUE, "value", value)
                    } else {
                        val md = XmlElement(null, "meta-data", listOf(stringAttr(AndroidAttrs.NAME, "name", key), boolAttr(AndroidAttrs.VALUE, "value", value)))
                        md.line = app.line
                        app.children.add(0, md)
                    }
                    changes += "Takipçi kapatma ayarı eklendi: $key=$value"
                }
            }
        }
        return changes
    }

    private fun nameOf(el: XmlElement): String? = el.androidAttr(AndroidAttrs.NAME, "name")?.valueString()

    private fun qualify(pkg: String, name: String?): String? = when {
        name == null -> null
        name.startsWith(".") -> pkg + name
        !name.contains('.') && pkg.isNotEmpty() -> "$pkg.$name"
        else -> name
    }

    private fun setBool(el: XmlElement, resId: Int, name: String, value: Boolean) {
        el.attributes = el.attributes.filterNot { it.resourceId == resId || (it.resourceId == 0 && it.isAndroid && it.name == name) } +
            boolAttr(resId, name, value)
    }

    private fun boolAttr(resId: Int, name: String, value: Boolean) =
        XmlAttr(AndroidAttrs.NS, name, resId, null, ResType.INT_BOOLEAN, if (value) -1 else 0, name)

    private fun stringAttr(resId: Int, name: String, value: String) =
        XmlAttr(AndroidAttrs.NS, name, resId, value, ResType.STRING, 0, name)
}
