package com.apkrontgen.rules

import com.apkrontgen.core.model.ApkFacts
import com.apkrontgen.core.model.Component
import com.apkrontgen.core.model.ComponentKind

/** [ApkFacts] üzerinde kuralları çalıştırır; her bulgu kanıtıyla döner. Saf, yan etkisiz. */
class RuleEngine(private val rules: List<Rule>) {

    fun evaluate(facts: ApkFacts): List<Finding> = rules.mapNotNull { rule ->
        val evidence = evidenceFor(rule, facts)
        if (evidence.isEmpty()) null else Finding(
            ruleId = rule.id,
            title = rule.title,
            description = rule.description,
            advice = rule.advice,
            weight = rule.weight,
            severity = Severity.fromWeight(rule.weight),
            category = rule.category,
            evidence = evidence,
        )
    }.sortedWith(compareByDescending<Finding> { it.weight }.thenBy { it.ruleId })

    private fun evidenceFor(rule: Rule, f: ApkFacts): List<Evidence> = when (val c = rule.condition) {
        is Condition.PermissionAny -> {
            val requested = f.manifest.usesPermissions.associateBy { it.name }
            c.permissions.mapNotNull { p ->
                requested[p]?.let { Evidence(EvidenceType.PERMISSION, p, it.maxSdk?.let { m -> "yalnızca Android API $m ve altı" }) }
            }
        }

        is Condition.ManifestFlag -> {
            val a = f.manifest.application
            val actual: Boolean? = when (c.flag) {
                "debuggable" -> a.debuggable
                // allowBackup belirtilmemişse Android varsayılanı true'dur.
                "allowBackup" -> a.allowBackup ?: true
                "testOnly" -> a.testOnly
                "requestLegacyExternalStorage" -> a.requestLegacyExternalStorage
                else -> null
            }
            if (actual == c.equals) {
                val stated = when (c.flag) { "allowBackup" -> a.allowBackup; else -> actual }
                val detail = if (stated == null) "manifestte yazmıyor; Android varsayılanı" else null
                listOf(Evidence(EvidenceType.MANIFEST, "android:${c.flag}=$actual", detail))
            } else emptyList()
        }

        Condition.CleartextAllowed -> cleartextEvidence(f)

        Condition.NscTrustsUserCerts -> {
            val nsc = f.networkSecurity
            if (nsc?.trustsUserCertificates == true)
                listOf(Evidence(EvidenceType.NETWORK_CONFIG, "<certificates src=\"user\"/>", nsc.path))
            else emptyList()
        }

        is Condition.Signature -> signatureEvidence(c.check, f)

        is Condition.ComponentWithPermission -> f.manifest.components
            .filter { it.kind.matches(c.kinds) && it.permission == c.permission }
            .map { Evidence(EvidenceType.COMPONENT, it.name, "${it.kind.tr()}, korunma izni: ${c.permission}") }

        is Condition.ExportedUnprotected -> f.manifest.components
            .filter { it.kind.matches(c.kinds) && it.exported && it.permission == null && !it.isLauncher() && it.enabled != false }
            .map { Evidence(EvidenceType.COMPONENT, it.name, "${it.kind.tr()}, dışa açık, izin yok" + it.authorities.orEmpty().let { a -> if (a.isNotEmpty()) " ($a)" else "" }) }

        is Condition.TargetSdkRange -> {
            val t = f.manifest.targetSdk
            if (t != null && t >= c.min && t < c.max) listOf(Evidence(EvidenceType.MANIFEST, "targetSdkVersion=$t")) else emptyList()
        }

        Condition.EmbeddedPackages -> f.archive.embeddedPackages.take(20).map { Evidence(EvidenceType.STRING, it, "APK içinde gömülü paket/kod dosyası") }
    }

    private fun cleartextEvidence(f: ApkFacts): List<Evidence> {
        val out = mutableListOf<Evidence>()
        val nsc = f.networkSecurity
        val target = f.manifest.targetSdk ?: 1
        if (nsc != null) {
            // NSC varsa Android 7+ cihazlarda usesCleartextTraffic yok sayılır; NSC belirleyicidir.
            val base = nsc.baseCleartextPermitted ?: (target < 28)
            if (base) out += Evidence(EvidenceType.NETWORK_CONFIG, "base-config cleartextTrafficPermitted=true", nsc.path)
            nsc.cleartextDomains.forEach { out += Evidence(EvidenceType.NETWORK_CONFIG, it, "bu alan adına şifresiz bağlantıya izin var") }
            if (f.manifest.application.usesCleartextTraffic == true)
                out += Evidence(EvidenceType.MANIFEST, "android:usesCleartextTraffic=true")
        } else {
            when (f.manifest.application.usesCleartextTraffic) {
                true -> out += Evidence(EvidenceType.MANIFEST, "android:usesCleartextTraffic=true")
                null -> if (target < 28) out += Evidence(EvidenceType.MANIFEST, "targetSdkVersion=$target", "Android 9 öncesini hedeflediği için varsayılan olarak şifresiz trafiğe izin var")
                false -> Unit
            }
        }
        return out
    }

    private fun signatureEvidence(check: String, f: ApkFacts): List<Evidence> {
        val s = f.signing
        val certs = s.certificates
        return when (check) {
            "debug_cert" -> certs.filter { it.subject.contains("CN=Android Debug", ignoreCase = true) }
                .map { Evidence(EvidenceType.SIGNATURE, it.subject, "SHA-256: ${it.sha256}") }
            "public_test_key" -> certs.filter { isAospTestSubject(it.subject) }
                .map { Evidence(EvidenceType.SIGNATURE, it.subject, "SHA-256: ${it.sha256}") }
            "v1_only" -> if (s.verified && s.schemes == listOf(1)) listOf(Evidence(EvidenceType.SIGNATURE, "Yalnızca v1 (JAR) imza şeması")) else emptyList()
            "not_verified" -> if (!s.verified && certs.isNotEmpty())
                listOf(Evidence(EvidenceType.SIGNATURE, "İmza doğrulanamadı", s.errors.firstOrNull())) else emptyList()
            "no_certificate" -> if (certs.isEmpty()) listOf(Evidence(EvidenceType.SIGNATURE, "İmza/sertifika yok", s.errors.firstOrNull())) else emptyList()
            "weak_key" -> certs.filter { it.publicKeyAlgorithm == "RSA" && (it.publicKeyBits ?: 4096) < 2048 }
                .map { Evidence(EvidenceType.SIGNATURE, it.subject, "RSA ${it.publicKeyBits} bit") }
            else -> emptyList()
        }
    }

    /** AOSP'nin herkese açık test anahtarlarının (testkey/platform/shared/media) sertifika konusu. */
    private fun isAospTestSubject(subject: String): Boolean =
        subject.contains("CN=Android,OU=Android,O=Android,L=Mountain View,ST=California,C=US", ignoreCase = true)

    companion object {
        private fun ComponentKind.matches(kinds: List<String>) =
            kinds.any { it.equals(name, true) || (it.equals("ACTIVITY", true) && this == ComponentKind.ACTIVITY_ALIAS) }

        private fun Component.isLauncher() = intentFilters.any {
            "android.intent.action.MAIN" in it.actions && "android.intent.category.LAUNCHER" in it.categories
        }

        private fun ComponentKind.tr() = when (this) {
            ComponentKind.ACTIVITY, ComponentKind.ACTIVITY_ALIAS -> "ekran"
            ComponentKind.SERVICE -> "servis"
            ComponentKind.RECEIVER -> "yayın alıcısı"
            ComponentKind.PROVIDER -> "içerik sağlayıcı"
        }
    }
}
