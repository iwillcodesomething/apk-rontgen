package com.apkrontgen.rules

import com.apkrontgen.core.model.ApkFacts
import com.apkrontgen.core.model.Component
import com.apkrontgen.core.model.ComponentKind

/** [ApkFacts] üzerinde kuralları çalıştırır; her bulgu kanıtıyla döner. Saf, yan etkisiz. */
class RuleEngine(
    private val rules: List<Rule>,
    private val domainLists: Map<String, DomainListFile> = emptyMap(),
    private val trackerList: TrackerListFile? = null,
) {
    private val trackerDetector = TrackerDetector(trackerList)

    fun detectTrackers(facts: ApkFacts): List<DetectedTracker> = trackerDetector.detect(facts)


    fun evaluate(facts: ApkFacts, trackers: List<DetectedTracker> = detectTrackers(facts)): List<Finding> = rules.mapNotNull { rule ->
        val evidence = evidenceFor(rule.condition, facts, trackers).distinct()
        if (evidence.isEmpty()) null else Finding(
            ruleId = rule.id,
            title = rule.localTitle,
            description = rule.localDescription,
            advice = rule.localAdvice,
            weight = rule.weight,
            severity = Severity.fromWeight(rule.weight),
            category = rule.category,
            evidence = evidence,
        )
    }.sortedWith(compareByDescending<Finding> { it.weight }.thenBy { it.ruleId })

    private fun evidenceFor(cond: Condition, f: ApkFacts, trackers: List<DetectedTracker>): List<Evidence> = when (val c = cond) {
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

        is Condition.DeviceAdmin -> f.deviceAdmins.filter { a ->
            val managedOnly = a.managedProfileProvisioning && a.policies.isEmpty()
            if (c.mode == "managed_profile") managedOnly else !managedOnly
        }.map { a ->
            Evidence(
                EvidenceType.COMPONENT, a.receiver,
                if (a.policies.isEmpty()) (if (a.managedProfileProvisioning) "yalnızca iş profili kurulumu" else "cihaz yöneticisi alıcısı")
                else "istenen yetkiler: " + a.policies.joinToString(),
            )
        }

        is Condition.ExportedUnprotected -> f.manifest.components
            .filter { it.kind.matches(c.kinds) && it.exported && it.permission == null && !it.isLauncher() && it.enabled != false }
            .map { Evidence(EvidenceType.COMPONENT, it.name, "${it.kind.tr()}, dışa açık, izin yok" + it.authorities.orEmpty().let { a -> if (a.isNotEmpty()) " ($a)" else "" }) }

        is Condition.TargetSdkRange -> {
            val t = f.manifest.targetSdk
            if (t != null && t >= c.min && t < c.max) listOf(Evidence(EvidenceType.MANIFEST, "targetSdkVersion=$t")) else emptyList()
        }

        is Condition.ApiAny -> f.code?.apiCalls.orEmpty().mapNotNull { call ->
            if (c.apis.none { pat -> matchesPattern(call.value, pat) }) return@mapNotNull null
            val src = call.sources.filter { s -> c.excludeSources.none { s.startsWith(it) } }
            // Kaynakların hepsi dışlanan kütüphanelerdense say(ma); kaynak listesi kesilmişse (5'ten fazla) temkinli davran.
            if (src.isEmpty() && call.sourceCount <= call.sources.size) null
            else Evidence(EvidenceType.API, call.value, "çağıran: " + src.ifEmpty { call.sources }.joinToString())
        }

        is Condition.StringAny -> {
            val re = c.regex?.let { Regex(it) }
            f.code?.notableStrings.orEmpty()
                .filter { it.value in c.values || (re != null && re.containsMatchIn(it.value)) }
                .map { Evidence(EvidenceType.STRING, it.value, "kullanan: " + it.sources.joinToString()) }
        }

        is Condition.StringWithApi -> {
            val re = c.regex?.let { Regex(it) }
            val code = f.code
            if (code == null) emptyList() else {
                val apiByClass = HashMap<String, MutableList<String>>()
                code.apiCalls.filter { call -> c.apis.any { matchesPattern(call.value, it) } }
                    .forEach { call -> call.sources.forEach { src -> apiByClass.getOrPut(src) { mutableListOf() } += call.value } }
                code.notableStrings
                    .filter { it.value in c.values || (re != null && re.containsMatchIn(it.value)) }
                    .flatMap { str ->
                        str.sources.mapNotNull { src ->
                            apiByClass[src]?.let { apis -> Evidence(EvidenceType.STRING, str.value, "$src içinde, birlikte: ${apis.distinct().joinToString()}") }
                        }
                    }
            }
        }

        is Condition.UrlMatch -> {
            val re = Regex(c.regex)
            val ex = c.excludeRegex?.let { Regex(it) }
            f.code?.urls.orEmpty()
                .filter { re.containsMatchIn(it.value) && (ex == null || !ex.containsMatchIn(it.value)) }
                .take(c.max)
                .map { Evidence(EvidenceType.URL, it.value, "geçtiği yer: " + it.sources.joinToString()) }
        }

        is Condition.DomainList -> {
            val list = domainLists[c.list]
            if (list == null) emptyList() else f.code?.urls.orEmpty().mapNotNull { u ->
                val host = hostOf(u.value) ?: return@mapNotNull null
                val hit = list.domains.firstOrNull { d -> host == d.domain || host.endsWith("." + d.domain) } ?: return@mapNotNull null
                Evidence(EvidenceType.URL, u.value, "listede: ${hit.domain} (${list.title})")
            }.take(10)
        }

        is Condition.AppMethod -> {
            val re = Regex(c.regex)
            f.code?.appMethods.orEmpty().filter { re.containsMatchIn(it.substringAfterLast('.')) }
                .take(10).map { Evidence(EvidenceType.API, it, "uygulamanın kendi metodu") }
        }

        is Condition.NativeLibs -> {
            val re = c.regex?.let { Regex(it) }
            val libs = f.archive.nativeLibraries.filter { re == null || re.containsMatchIn(it) }
            if (re == null) libs.map { it.substringAfterLast('/') }.distinct().take(10).map { Evidence(EvidenceType.STRING, it, "yerel kütüphane") }
            else libs.take(10).map { Evidence(EvidenceType.STRING, it, "bilinen paketleyici/koruyucu kütüphanesi") }
        }

        is Condition.PackageAny -> f.code?.packages.orEmpty().keys
            .filter { p -> c.prefixes.any { pre -> p == pre.trimEnd('.') || p.startsWith(pre.trimEnd('.') + ".") } }
            .take(10).map { Evidence(EvidenceType.STRING, it, "paket (${f.code?.packages?.get(it)} sınıf)") }

        is Condition.Obfuscation -> {
            val code = f.code
            if (code == null || code.classCount < c.minClasses) emptyList() else {
                val ratio = code.shortNamedClasses.toDouble() / code.classCount
                if (ratio >= c.minShortRatio) listOf(
                    Evidence(EvidenceType.STRING, "%${"%.0f".format(ratio * 100)} sınıfın adı 1–2 harf", "${code.shortNamedClasses}/${code.classCount} sınıf"),
                ) else emptyList()
            }
        }

        is Condition.AllOf -> {
            val parts = c.conditions.map { evidenceFor(it, f, trackers) }
            if (parts.any { it.isEmpty() }) emptyList() else parts.flatten()
        }

        is Condition.AnyOf -> c.conditions.flatMap { evidenceFor(it, f, trackers) }

        is Condition.PermissionNone -> {
            val declared = f.manifest.usesPermissions.map { it.name }.toSet()
            if (c.permissions.none { it in declared }) c.permissions.map { Evidence(EvidenceType.PERMISSION, it, "bu izin istenmiyor") } else emptyList()
        }

        is Condition.TrackerCategory -> trackers.filter { it.category in c.categories }
            .map { Evidence(EvidenceType.TRACKER, it.name, it.matches.joinToString()) }

        is Condition.TrackerCount -> if (trackers.size >= c.min)
            listOf(Evidence(EvidenceType.TRACKER, "${trackers.size} takipçi", trackers.joinToString { it.name })) else emptyList()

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

    private fun matchesPattern(value: String, pattern: String) =
        if (pattern.endsWith("*")) value.startsWith(pattern.dropLast(1)) else value == pattern

    private fun hostOf(url: String): String? {
        val afterScheme = url.substringAfter("://", url)
        val host = afterScheme.substringBefore('/').substringBefore('?').substringBefore(':').lowercase()
        return host.ifBlank { null }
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
