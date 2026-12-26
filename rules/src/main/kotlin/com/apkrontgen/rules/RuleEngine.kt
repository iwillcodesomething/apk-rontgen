package com.apkrontgen.rules

import com.apkrontgen.core.model.ApkFacts
import com.apkrontgen.core.model.Component
import com.apkrontgen.core.model.ComponentKind
import com.apkrontgen.core.i18n.t

/** [ApkFacts] üzerinde kuralları çalıştırır; her bulgu kanıtıyla döner. Saf, yan etkisiz. */
class RuleEngine(
    private val rules: List<Rule>,
    private val domainLists: Map<String, DomainListFile> = emptyMap(),
    private val trackerList: TrackerListFile? = null,
    private val libraryPrefixes: List<String> = emptyList(),
) {
    private val trackerDetector = TrackerDetector(trackerList)

    fun detectTrackers(facts: ApkFacts): List<DetectedTracker> = trackerDetector.detect(facts)


    fun evaluate(facts: ApkFacts, trackers: List<DetectedTracker> = detectTrackers(facts)): List<Finding> {
        val sdk = hasSdkFootprint(facts, trackers)
        return rules.mapNotNull { rule ->
            val libs = if (rule.libraryAware) libraryPrefixes else emptyList()
            val evidence = evidenceFor(rule.condition, facts, trackers, libs).distinct()
            if (evidence.isEmpty()) return@mapNotNull null
            if (rule.unless != null && evidenceFor(rule.unless, facts, trackers, libs).isNotEmpty()) return@mapNotNull null
            // V22: küçültülmüş (R8) uygulamalarda kütüphane sınıfları da kısa adlar alır; önek listesi onları tanıyamaz.
            val code = evidence.filter { it.sources != null }
            val uncertain = rule.libraryAware && sdk && code.isNotEmpty() && code.size == evidence.size &&
                code.all { e -> e.sources!!.isNotEmpty() && e.sources.all(::isObfuscatedName) }
            val weight = if (uncertain) (rule.weight + 1) / 2 else rule.weight
            Finding(
                ruleId = rule.id,
                title = rule.localTitle,
                description = rule.localDescription,
                advice = rule.localAdvice,
                weight = weight,
                severity = Severity.fromWeight(weight),
                category = rule.category,
                evidence = if (!uncertain) evidence else evidence.map { e ->
                    e.copy(detail = listOfNotNull(e.detail, t("karartılmış sınıf; uygulamadaki bir kütüphaneye ait olabilir", "obfuscated class; may belong to a library in the app")).joinToString(" · "))
                },
                uncertainOrigin = uncertain,
            )
        }.sortedWith(compareByDescending<Finding> { it.weight }.thenBy { it.ruleId })
    }

    /** Uygulamada bilinen bir kütüphane veya takip bileşeni izi var mı (karartılmış kanıtın kütüphaneden gelme olasılığı). */
    private fun hasSdkFootprint(f: ApkFacts, trackers: List<DetectedTracker>): Boolean =
        trackers.isNotEmpty() || f.code?.packages.orEmpty().keys.any { p -> libraryPrefixes.any { lib -> "$p.".startsWith(lib) && !lib.startsWith("kotlin") && !lib.startsWith("androidx.") } }

    /** R8/ProGuard ile kısaltılmış sınıf adı mı (ör. "o51", "a.b.c"): her parça en çok 3 karakter. */
    fun isObfuscatedName(cls: String): Boolean = cls.split('.', '$').all { it.length in 1..3 }

    /** Kaynak sınıf bilinen bir kütüphaneye (veya [extra] öneklerine) mi ait. */
    private fun isLib(src: String, libs: List<String>, extra: List<String> = emptyList()) =
        libs.any { src.startsWith(it) } || extra.any { src == it || src.startsWith(it) }

    private fun evidenceFor(cond: Condition, f: ApkFacts, trackers: List<DetectedTracker>, libs: List<String> = emptyList()): List<Evidence> = when (val c = cond) {
        is Condition.PermissionAny -> {
            val requested = f.manifest.usesPermissions.associateBy { it.name }
            c.permissions.mapNotNull { p ->
                requested[p]?.let { Evidence(EvidenceType.PERMISSION, p, it.maxSdk?.let { m -> t("yalnızca Android API $m ve altı", "only Android API $m and below") }) }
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
                val detail = if (stated == null) t("manifestte yazmıyor; Android varsayılanı", "not set in the manifest; Android default") else null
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
            .map { Evidence(EvidenceType.COMPONENT, it.name, t("${it.kind.tr()}, korunma izni: ${c.permission}", "${it.kind.tr()}, protected by permission: ${c.permission}")) }

        is Condition.DeviceAdmin -> f.deviceAdmins.filter { a ->
            val managedOnly = a.managedProfileProvisioning && a.policies.isEmpty()
            if (c.mode == "managed_profile") managedOnly else !managedOnly
        }.map { a ->
            Evidence(
                EvidenceType.COMPONENT, a.receiver,
                if (a.policies.isEmpty()) (if (a.managedProfileProvisioning) t("yalnızca iş profili kurulumu", "work profile setup only") else t("cihaz yöneticisi alıcısı", "device admin receiver"))
                else t("istenen yetkiler: ", "requested powers: ") + a.policies.joinToString(),
            )
        }

        is Condition.ExportedUnprotected -> f.manifest.components
            .filter { it.kind.matches(c.kinds) && it.exported && it.permission == null && !it.isLauncher() && it.enabled != false }
            .map { Evidence(EvidenceType.COMPONENT, it.name, t("${it.kind.tr()}, dışa açık, izin yok", "${it.kind.tr()}, open to other apps, no permission") + it.authorities.orEmpty().let { a -> if (a.isNotEmpty()) " ($a)" else "" }) }

        is Condition.TargetSdkRange -> {
            val t = f.manifest.targetSdk
            if (t != null && t >= c.min && t < c.max) listOf(Evidence(EvidenceType.MANIFEST, "targetSdkVersion=$t")) else emptyList()
        }

        is Condition.ApiAny -> f.code?.apiCalls.orEmpty().mapNotNull { call ->
            if (c.apis.none { pat -> matchesPattern(call.value, pat) }) return@mapNotNull null
            val src = call.sources.filter { s -> !isLib(s, libs, c.excludeSources) }
            // Kaynakların hepsi dışlanan kütüphanelerdense say(ma); kaynak listesi kesilmişse (5'ten fazla) temkinli davran.
            if (src.isEmpty() && call.sourceCount <= call.sources.size) null
            else src.ifEmpty { call.sources }.let { s -> Evidence(EvidenceType.API, call.value, t("çağıran: ", "called by: ") + s.joinToString(), sources = if (call.sourceCount <= call.sources.size) s else null) }
        }

        is Condition.StringAny -> {
            val re = c.regex?.let { Regex(it) }
            f.code?.notableStrings.orEmpty()
                .filter { it.value in c.values || (re != null && re.containsMatchIn(it.value)) ||
                    (c.cryptoAddress && com.apkrontgen.core.dex.StringClassifier.isCryptoAddress(it.value)) }
                .mapNotNull { ref ->
                    val src = ref.sources.filter { s -> !isLib(s, libs) }
                    if (src.isEmpty() && ref.sources.isNotEmpty() && ref.sourceCount <= ref.sources.size) null
                    else src.ifEmpty { ref.sources }.let { s -> Evidence(EvidenceType.STRING, ref.value, t("kullanan: ", "used by: ") + s.joinToString(), sources = s.takeIf { ref.sourceCount <= ref.sources.size }) }
                }
                // V15: en az minCount farklı değer gerekir (ör. 3 farklı banka uygulaması adı).
                .let { ev -> if (ev.map { it.value }.distinct().size >= c.minCount) ev else emptyList() }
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
                        str.sources.filter { s -> !isLib(s, libs) }.mapNotNull { src ->
                            apiByClass[src]?.let { apis -> Evidence(EvidenceType.STRING, str.value, t("$src içinde, birlikte: ${apis.distinct().joinToString()}", "in $src, together with: ${apis.distinct().joinToString()}")) }
                        }
                    }
            }
        }

        is Condition.UrlMatch -> {
            val re = Regex(c.regex)
            val ex = c.excludeRegex?.let { Regex(it) }
            f.code?.urls.orEmpty()
                .filter { re.containsMatchIn(it.value) && (ex == null || !ex.containsMatchIn(it.value)) }
                .mapNotNull { ref ->
                    // V12: kütüphane sınıflarında veya yok sayılan yerlerde (ör. resources.arsc) geçen adres sayılmaz.
                    val src = ref.sources.filter { s -> !isLib(s, libs, c.ignoreSources) }
                    if (src.isEmpty() && ref.sources.isNotEmpty() && ref.sourceCount <= ref.sources.size) null else ref.copy(sources = src.ifEmpty { ref.sources })
                }
                .take(c.max)
                .map { Evidence(EvidenceType.URL, it.value, t("geçtiği yer: ", "found in: ") + it.sources.joinToString(), sources = it.sources.takeIf { s -> it.sourceCount <= s.size && s.none { x -> '/' in x || x.endsWith(".arsc") } }) }
        }

        is Condition.DomainList -> {
            val list = domainLists[c.list]
            if (list == null) emptyList() else f.code?.urls.orEmpty().mapNotNull { u ->
                val host = hostOf(u.value) ?: return@mapNotNull null
                val hit = list.domains.firstOrNull { d -> host == d.domain || host.endsWith("." + d.domain) } ?: return@mapNotNull null
                Evidence(EvidenceType.URL, u.value, t("listede: ${hit.domain} (${list.title})", "on list: ${hit.domain} (${list.title})"))
            }.take(10)
        }

        is Condition.AppMethod -> {
            val re = Regex(c.regex)
            f.code?.appMethods.orEmpty().filter { re.containsMatchIn(it.substringAfterLast('.')) }
                .take(10).map { Evidence(EvidenceType.API, it, t("uygulamanın kendi metodu", "the app's own method")) }
        }

        is Condition.NativeLibs -> {
            val re = c.regex?.let { Regex(it) }
            val nat = f.archive.nativeLibraries.filter { re == null || re.containsMatchIn(it) }
            if (re == null) nat.map { it.substringAfterLast('/') }.distinct().take(10).map { Evidence(EvidenceType.STRING, it, t("yerel kütüphane", "native library")) }
            else nat.take(10).map { Evidence(EvidenceType.STRING, it, t("bilinen paketleyici/koruyucu kütüphanesi", "known packer/protector library")) }
        }

        is Condition.PackageAny -> f.code?.packages.orEmpty().keys
            .filter { p -> c.prefixes.any { pre -> p == pre.trimEnd('.') || p.startsWith(pre.trimEnd('.') + ".") } }
            .take(10).map { Evidence(EvidenceType.STRING, it, t("paket (${f.code?.packages?.get(it)} sınıf)", "package (${f.code?.packages?.get(it)} classes)")) }

        is Condition.Obfuscation -> {
            val code = f.code
            if (code == null || code.classCount < c.minClasses) emptyList() else {
                val ratio = code.shortNamedClasses.toDouble() / code.classCount
                if (ratio >= c.minShortRatio) listOf(
                    Evidence(EvidenceType.STRING, t("%${"%.0f".format(ratio * 100)} sınıfın adı 1–2 harf", "%${"%.0f".format(ratio * 100)} of class names are 1–2 letters"), t("${code.shortNamedClasses}/${code.classCount} sınıf", "${code.shortNamedClasses}/${code.classCount} classes")),
                ) else emptyList()
            }
        }

        is Condition.AllOf -> {
            val parts = c.conditions.map { evidenceFor(it, f, trackers, libs) }
            if (parts.any { it.isEmpty() }) emptyList() else parts.flatten()
        }

        is Condition.AnyOf -> c.conditions.flatMap { evidenceFor(it, f, trackers, libs) }

        is Condition.PermissionNone -> {
            val declared = f.manifest.usesPermissions.map { it.name }.toSet()
            if (c.permissions.none { it in declared }) c.permissions.map { Evidence(EvidenceType.PERMISSION, it, t("bu izin istenmiyor", "this permission isn't requested")) } else emptyList()
        }

        is Condition.TrackerCategory -> trackers.filter { it.category in c.categories }
            .map { Evidence(EvidenceType.TRACKER, it.name, it.matches.joinToString()) }

        is Condition.TrackerCount -> if (trackers.size >= c.min)
            listOf(Evidence(EvidenceType.TRACKER, t("${trackers.size} takipçi", "${trackers.size} trackers"), trackers.joinToString { it.name })) else emptyList()

        is Condition.SameClass -> sameClassEvidence(c, f, libs)

        is Condition.IntentAction -> f.manifest.components
            .filter { it.kind.matches(c.kinds) && it.intentFilters.any { i -> i.actions.any { a -> a in c.actions } } }
            .take(10).map { Evidence(EvidenceType.COMPONENT, it.name, t("${it.kind.tr()}, karşıladığı eylem: ", "${it.kind.tr()}, handles action: ") + c.actions.joinToString()) }

        Condition.EmbeddedPackages -> f.archive.embeddedPackages.take(20).map { Evidence(EvidenceType.STRING, it, t("APK içinde gömülü paket/kod dosyası", "package/code file embedded in the APK")) }
    }

    /**
     * V31: "aynı kod yolunda" kanıtı. Yeni çıkarılmış olgularda [com.apkrontgen.core.model.CodeFacts.behaviourClasses]
     * kullanılır (kaynak sınırı yok). Eski olgularda API çağıran sınıfların (en çok 5) kesişimine bakılır; liste
     * kesilmişse kesişim eksik kalabilir, bu yüzden eski olgular bu kurallarda temkinli (eksik) sonuç verir.
     */
    private fun sameClassEvidence(c: Condition.SameClass, f: ApkFacts, libs: List<String>): List<Evidence> {
        val code = f.code ?: return emptyList()
        fun detail(items: Collection<String>) = items.joinToString { it.substringAfterLast('.').let { n -> if (it.startsWith("android.") || it.startsWith("java.") || it.startsWith("dalvik.")) it.substringBeforeLast('.').substringAfterLast('.') + "." + n else it } }
        val classes: List<Pair<String, Set<String>>> = code.behaviourClasses?.map { it.name to it.items.toSet() } ?: run {
            val by = HashMap<String, MutableSet<String>>()
            code.apiCalls.filter { it.value in c.items }.forEach { call -> call.sources.forEach { by.getOrPut(it) { HashSet() } += call.value } }
            if (com.apkrontgen.core.dex.CodeExtractor.STRING_SU in c.items) code.notableStrings
                .filter { com.apkrontgen.core.dex.CodeExtractor.SU_BINARY.matches(it.value) }
                .forEach { s -> s.sources.forEach { by.getOrPut(it) { HashSet() } += com.apkrontgen.core.dex.CodeExtractor.STRING_SU } }
            by.map { it.key to it.value }
        }
        return classes.filter { (name, items) ->
            !isLib(name, libs) && items.containsAll(c.items)
        }.take(10).map { (name, _) ->
            Evidence(EvidenceType.API, name, t("aynı sınıfta birlikte: ", "together in the same class: ") + detail(c.items), sources = listOf(name))
        }
    }

    private fun cleartextEvidence(f: ApkFacts): List<Evidence> {
        val out = mutableListOf<Evidence>()
        val nsc = f.networkSecurity
        val target = f.manifest.targetSdk ?: 1
        if (nsc != null) {
            // NSC varsa Android 7+ cihazlarda usesCleartextTraffic yok sayılır; NSC belirleyicidir.
            val base = nsc.baseCleartextPermitted ?: (target < 28)
            if (base) out += Evidence(EvidenceType.NETWORK_CONFIG, "base-config cleartextTrafficPermitted=true", nsc.path)
            nsc.cleartextDomains.forEach { out += Evidence(EvidenceType.NETWORK_CONFIG, it, t("bu alan adına şifresiz bağlantıya izin var", "unencrypted connections allowed to this domain")) }
            if (f.manifest.application.usesCleartextTraffic == true)
                out += Evidence(EvidenceType.MANIFEST, "android:usesCleartextTraffic=true")
        } else {
            when (f.manifest.application.usesCleartextTraffic) {
                true -> out += Evidence(EvidenceType.MANIFEST, "android:usesCleartextTraffic=true")
                null -> if (target < 28) out += Evidence(EvidenceType.MANIFEST, "targetSdkVersion=$target", t("Android 9 öncesini hedeflediği için varsayılan olarak şifresiz trafiğe izin var", "targets versions before Android 9, so unencrypted traffic is allowed by default"))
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
            "v1_only" -> if (s.verified && s.schemes == listOf(1)) listOf(Evidence(EvidenceType.SIGNATURE, t("Yalnızca v1 (JAR) imza şeması", "Only the v1 (JAR) signature scheme"))) else emptyList()
            "not_verified" -> if (!s.verified && certs.isNotEmpty())
                listOf(Evidence(EvidenceType.SIGNATURE, t("İmza doğrulanamadı", "Signature couldn't be verified"), s.errors.firstOrNull())) else emptyList()
            "no_certificate" -> if (certs.isEmpty()) listOf(Evidence(EvidenceType.SIGNATURE, t("İmza/sertifika yok", "No signature/certificate"), s.errors.firstOrNull())) else emptyList()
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
            ComponentKind.ACTIVITY, ComponentKind.ACTIVITY_ALIAS -> t("ekran", "screen")
            ComponentKind.SERVICE -> t("servis", "service")
            ComponentKind.RECEIVER -> t("yayın alıcısı", "broadcast receiver")
            ComponentKind.PROVIDER -> t("içerik sağlayıcı", "content provider")
        }
    }
}
