package com.apkrontgen.core.manifest

import com.apkrontgen.core.axml.XmlElement
import com.apkrontgen.core.model.NetworkSecurityFacts

/** res/xml/network_security_config.xml (ağ güvenliği yapılandırması) okuyucusu. */
object NetworkSecurityExtractor {
    fun extract(root: XmlElement, path: String?): NetworkSecurityFacts? {
        if (root.name != "network-security-config") return null
        val base = root.childrenNamed("base-config").firstOrNull()
        val cleartextDomains = root.walk()
            .filter { it.name == "domain-config" && it.plainAttr("cleartextTrafficPermitted")?.boolValue() == true }
            .flatMap { dc -> dc.walk().filter { it.name == "domain" }.mapNotNull { it.text?.trim()?.takeIf { t -> t.isNotEmpty() } } }
            .toList()
        val userCerts = root.walk()
            .filter { it.name == "certificates" && it.parentIsTrustAnchorsOutsideDebug(root) }
            .any { it.plainAttr("src")?.valueString() == "user" }
        return NetworkSecurityFacts(
            path = path,
            baseCleartextPermitted = base?.plainAttr("cleartextTrafficPermitted")?.boolValue(),
            cleartextDomains = cleartextDomains,
            trustsUserCertificates = userCerts,
            debugOverridesPresent = root.childrenNamed("debug-overrides").isNotEmpty(),
        )
    }

    private fun XmlElement.parentIsTrustAnchorsOutsideDebug(root: XmlElement): Boolean {
        for (dbg in root.childrenNamed("debug-overrides")) if (dbg.walk().any { it === this }) return false
        return true
    }
}
