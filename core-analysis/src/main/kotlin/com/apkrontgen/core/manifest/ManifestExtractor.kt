package com.apkrontgen.core.manifest

import com.apkrontgen.core.arsc.ArscTable
import com.apkrontgen.core.axml.AndroidAttrs
import com.apkrontgen.core.axml.ResType
import com.apkrontgen.core.axml.XmlAttr
import com.apkrontgen.core.axml.XmlElement
import com.apkrontgen.core.model.ApplicationFlags
import com.apkrontgen.core.model.Component
import com.apkrontgen.core.model.ComponentKind
import com.apkrontgen.core.model.DeclaredPermission
import com.apkrontgen.core.model.IntentFilterFacts
import com.apkrontgen.core.model.ManifestFacts
import com.apkrontgen.core.model.UsesPermission

/** Ayrıştırılmış manifest ağacından [ManifestFacts] üretir. */
object ManifestExtractor {

    fun extract(root: XmlElement, arsc: ArscTable?): ManifestFacts {
        val pkg = root.plainAttr("package")?.valueString().orEmpty()
        val usesSdk = root.childrenNamed("uses-sdk").firstOrNull()
        val minSdk = usesSdk?.androidAttr(AndroidAttrs.MIN_SDK_VERSION, "minSdkVersion")?.let { sdkValue(it, arsc) }
        val targetSdk = usesSdk?.androidAttr(AndroidAttrs.TARGET_SDK_VERSION, "targetSdkVersion")?.let { sdkValue(it, arsc) }
            ?: minSdk
        val app = root.childrenNamed("application").firstOrNull()

        val usesPermissions = root.children
            .filter { it.name == "uses-permission" || it.name == "uses-permission-sdk-23" || it.name == "uses-permission-sdk-m" }
            .mapNotNull { el ->
                val n = el.androidAttr(AndroidAttrs.NAME, "name")?.let { resolveString(it, arsc) } ?: return@mapNotNull null
                UsesPermission(n, el.androidAttr(AndroidAttrs.MAX_SDK_VERSION, "maxSdkVersion")?.intValue())
            }
            .distinctBy { it.name }

        val declared = root.childrenNamed("permission").mapNotNull { el ->
            val n = el.androidAttr(AndroidAttrs.NAME, "name")?.let { resolveString(it, arsc) } ?: return@mapNotNull null
            DeclaredPermission(n, el.androidAttr(AndroidAttrs.PROTECTION_LEVEL, "protectionLevel")?.intValue())
        }

        val flags = ApplicationFlags(
            debuggable = app?.androidAttr(AndroidAttrs.DEBUGGABLE, "debuggable")?.let { bool(it, arsc) },
            allowBackup = app?.androidAttr(AndroidAttrs.ALLOW_BACKUP, "allowBackup")?.let { bool(it, arsc) },
            usesCleartextTraffic = app?.androidAttr(AndroidAttrs.USES_CLEARTEXT_TRAFFIC, "usesCleartextTraffic")?.let { bool(it, arsc) },
            networkSecurityConfig = app?.androidAttr(AndroidAttrs.NETWORK_SECURITY_CONFIG, "networkSecurityConfig")?.let { a ->
                if (a.dataType == ResType.REFERENCE) arsc?.resolve(a.data)?.string ?: a.valueString() else a.valueString()
            },
            testOnly = app?.androidAttr(AndroidAttrs.TEST_ONLY, "testOnly")?.let { bool(it, arsc) },
            requestLegacyExternalStorage = app?.androidAttr(AndroidAttrs.REQUEST_LEGACY_EXTERNAL_STORAGE, "requestLegacyExternalStorage")
                ?.let { bool(it, arsc) },
            applicationClass = app?.androidAttr(AndroidAttrs.NAME, "name")?.let { qualify(pkg, resolveString(it, arsc)) },
        )

        val components = app?.children.orEmpty().mapNotNull { el ->
            val kind = when (el.name) {
                "activity" -> ComponentKind.ACTIVITY
                "activity-alias" -> ComponentKind.ACTIVITY_ALIAS
                "service" -> ComponentKind.SERVICE
                "receiver" -> ComponentKind.RECEIVER
                "provider" -> ComponentKind.PROVIDER
                else -> return@mapNotNull null
            }
            component(kind, el, pkg, targetSdk, arsc)
        }

        val label = app?.androidAttr(AndroidAttrs.LABEL, "label")?.let { resolveString(it, arsc) }

        return ManifestFacts(
            packageName = pkg,
            versionCode = root.androidAttr(AndroidAttrs.VERSION_CODE, "versionCode")?.intValue()?.toLong()?.and(0xFFFFFFFFL),
            versionName = root.androidAttr(AndroidAttrs.VERSION_NAME, "versionName")?.let { resolveString(it, arsc) },
            minSdk = minSdk,
            targetSdk = targetSdk,
            label = label,
            usesPermissions = usesPermissions,
            declaredPermissions = declared,
            application = flags,
            components = components,
        )
    }

    private fun component(kind: ComponentKind, el: XmlElement, pkg: String, targetSdk: Int?, arsc: ArscTable?): Component {
        val name = qualify(pkg, el.androidAttr(AndroidAttrs.NAME, "name")?.let { resolveString(it, arsc) }) ?: "?"
        val filters = el.childrenNamed("intent-filter").map { f ->
            val data = f.childrenNamed("data")
            IntentFilterFacts(
                actions = f.childrenNamed("action").mapNotNull { it.androidAttr(AndroidAttrs.NAME, "name")?.let { a -> resolveString(a, arsc) } },
                categories = f.childrenNamed("category").mapNotNull { it.androidAttr(AndroidAttrs.NAME, "name")?.let { a -> resolveString(a, arsc) } },
                schemes = data.mapNotNull { it.androidAttr(AndroidAttrs.SCHEME, "scheme")?.let { a -> resolveString(a, arsc) } },
                hosts = data.mapNotNull { it.androidAttr(AndroidAttrs.HOST, "host")?.let { a -> resolveString(a, arsc) } },
                mimeTypes = data.mapNotNull { it.androidAttr(AndroidAttrs.MIME_TYPE, "mimeType")?.let { a -> resolveString(a, arsc) } },
            )
        }
        val exportedAttr = el.androidAttr(AndroidAttrs.EXPORTED, "exported")?.let { bool(it, arsc) }
        val exported = exportedAttr ?: when (kind) {
            ComponentKind.PROVIDER -> (targetSdk ?: 1) < 17
            else -> filters.isNotEmpty()
        }
        return Component(
            kind = kind,
            name = name,
            exportedAttr = exportedAttr,
            exported = exported,
            permission = el.androidAttr(AndroidAttrs.PERMISSION, "permission")?.let { resolveString(it, arsc) },
            enabled = el.androidAttr(AndroidAttrs.ENABLED, "enabled")?.let { bool(it, arsc) },
            authorities = el.androidAttr(AndroidAttrs.AUTHORITIES, "authorities")?.let { resolveString(it, arsc) },
            intentFilters = filters,
            metaData = el.childrenNamed("meta-data").mapNotNull { md ->
                val key = md.androidAttr(AndroidAttrs.NAME, "name")?.let { resolveString(it, arsc) } ?: return@mapNotNull null
                val v = (md.androidAttr(AndroidAttrs.RESOURCE, "resource") ?: md.androidAttr(AndroidAttrs.VALUE, "value"))
                    ?.let { resolveString(it, arsc) } ?: return@mapNotNull null
                key to v
            }.toMap(),
        )
    }

    private fun qualify(pkg: String, name: String?): String? = when {
        name == null -> null
        name.startsWith(".") -> pkg + name
        !name.contains('.') && pkg.isNotEmpty() -> "$pkg.$name"
        else -> name
    }

    private fun resolveString(a: XmlAttr, arsc: ArscTable?): String? =
        if (a.dataType == ResType.REFERENCE) arsc?.resolve(a.data)?.let { it.string ?: it.data.toString() } ?: a.valueString()
        else a.valueString()

    private fun bool(a: XmlAttr, arsc: ArscTable?): Boolean? =
        if (a.dataType == ResType.REFERENCE) arsc?.resolve(a.data)?.let { it.dataType == ResType.INT_BOOLEAN && it.data != 0 }
        else a.boolValue()

    private fun sdkValue(a: XmlAttr, arsc: ArscTable?): Int? = when {
        a.dataType == ResType.REFERENCE -> arsc?.resolve(a.data)?.data
        a.dataType == ResType.STRING || a.rawValue != null -> a.rawValue?.toIntOrNull() ?: codenameSdk(a.rawValue)
        else -> a.intValue()
    }

    /** Önizleme sürümleri kod adıyla yazılır ("Baklava" gibi); en yeni bilinen API'yi varsay. */
    private fun codenameSdk(v: String?): Int? = if (v.isNullOrBlank()) null else 10_000
}
