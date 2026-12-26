package com.apkrontgen.core

import com.apkrontgen.core.arsc.ArscTable
import com.apkrontgen.core.axml.AxmlParser
import com.apkrontgen.core.axml.XmlElement
import com.apkrontgen.core.dex.CodeExtractor
import com.apkrontgen.core.manifest.ManifestExtractor
import com.apkrontgen.core.manifest.NetworkSecurityExtractor
import com.apkrontgen.core.model.ApkFacts
import com.apkrontgen.core.model.ArchiveFacts
import com.apkrontgen.core.model.ComponentKind
import com.apkrontgen.core.model.DeviceAdminFacts
import com.apkrontgen.core.model.ManifestFacts
import com.apkrontgen.core.model.NetworkSecurityFacts
import com.apkrontgen.core.model.SourceInfo
import com.apkrontgen.core.signing.SigningExtractor
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import com.apkrontgen.core.i18n.t

/** APK dosyasından [ApkFacts] çıkarır. Tamamen yerel; ağ erişimi yok. */
object ApkAnalyzer {
    /** Manifest/arsc gibi tek bir girdinin açılmış hali için üst sınır (zip bombasına karşı). */
    private const val MAX_ENTRY_BYTES = 64L * 1024 * 1024

    private val DEX_NAME = Regex("classes\\d*\\.dex")

    class Result(val facts: ApkFacts, val manifestXml: XmlElement?)

    /** V24: APKS/XAPK/APKM paketi açılırken parça başına ve toplam üst sınır. */
    private const val MAX_BUNDLE_BYTES = 1L shl 30
    private const val MAX_BUNDLE_PARTS = 64

    /**
     * [apk]: tek APK veya bölünmüş paket (APKS/XAPK/APKM: içinde base.apk ve parça APK'leri olan ZIP).
     * [splits]: kurulu uygulamanın parça APK'leri (ApplicationInfo.splitSourceDirs). Parçalardaki DEX'ler de taranır;
     * imzası ana APK'den farklı parça uyarı olarak raporlanır.
     */
    fun analyze(apk: File, displayName: String? = null, splits: List<File> = emptyList()): Result {
        bundleParts(apk)?.let { (dir, base, parts) ->
            try {
                val r = analyze(base, displayName ?: apk.name, parts)
                val f = r.facts
                return Result(f.copy(source = SourceInfo(displayName ?: apk.name, apk.length(), sha256(apk))), r.manifestXml)
            } finally { dir.deleteRecursively() }
        }
        val warnings = mutableListOf<String>()
        val sha256 = sha256(apk)
        ZipFile(apk).use { zip ->
            val entries = zip.entries().asSequence().toList()
            val arsc = entries.firstOrNull { it.name == "resources.arsc" }?.let { e ->
                runCatching { ArscTable.parse(read(zip, e)) }
                    .onFailure { warnings += t("resources.arsc okunamadı: ${it.message}", "Couldn't read resources.arsc: ${it.message}") }.getOrNull()
            }
            val manifestEntry = entries.firstOrNull { it.name == "AndroidManifest.xml" }
            val manifestXml = manifestEntry?.let { e ->
                runCatching {
                    AxmlParser.parseDocument(read(zip, e)).also { d ->
                        if (d.skippedDeepElements > 0) warnings += t(
                            "AndroidManifest.xml olağandışı derin iç içe (${d.skippedDeepElements} eleman ${AxmlParser.MAX_DEPTH}. seviyenin altında; incelenmedi). Ayrıştırıcıları yanıltmak için yapılmış olabilir.",
                            "AndroidManifest.xml is unusually deeply nested (${d.skippedDeepElements} elements below level ${AxmlParser.MAX_DEPTH}; not inspected). It may be built to confuse parsers.")
                    }.root
                }
                    .onFailure { warnings += t("AndroidManifest.xml ayrıştırılamadı: ${it.message}", "Couldn't parse AndroidManifest.xml: ${it.message}") }.getOrNull()
            }
            if (manifestEntry == null) warnings += t("APK içinde AndroidManifest.xml yok", "No AndroidManifest.xml in the APK")
            val manifest = manifestXml?.let { ManifestExtractor.extract(it, arsc) } ?: ManifestFacts(packageName = "?")

            val nsc = networkSecurity(zip, entries, manifest.application.networkSecurityConfig, warnings)

            val signing = SigningExtractor.extract(apk, manifest.minSdk)
            val deviceAdmins = deviceAdmins(zip, manifest)

            val splitNames = mutableListOf<String>()
            val splitEntries = mutableListOf<String>()
            val code = CodeExtractor().apply {
                entries.filter { it.name.matches(DEX_NAME) }.sortedBy { it.name }.forEach { e ->
                    runCatching { addDex(e.name, read(zip, e)) }.onFailure { warnings += t("${e.name} okunamadı: ${it.message}", "Couldn't read ${e.name}: ${it.message}") }
                }
                arsc?.let { addResourceStrings("resources.arsc", it.allStrings()) }
                // V24: parça APK'ler (özellik modülleri kendi DEX'lerini taşır; yerel kütüphaneler parçalarda olabilir).
                for (s in splits) {
                    val label = s.name
                    splitNames += label
                    runCatching {
                        ZipFile(s).use { sz ->
                            val se = sz.entries().asSequence().toList()
                            se.filter { it.name.matches(DEX_NAME) }.sortedBy { it.name }.forEach { e ->
                                runCatching { addDex("$label!${e.name}", read(sz, e)) }.onFailure { warnings += t("$label!${e.name} okunamadı: ${it.message}", "Couldn't read $label!${e.name}: ${it.message}") }
                            }
                            se.forEach { splitEntries += "$label!${it.name}" }
                        }
                        val ss = SigningExtractor.extract(s, manifest.minSdk)
                        val baseCerts = signing.certificates.map { it.sha256 }.toSet()
                        if (ss.certificates.isNotEmpty() && baseCerts.isNotEmpty() && ss.certificates.none { it.sha256 in baseCerts })
                            warnings += t("Parça $label ana APK'den farklı bir anahtarla imzalı. Paket sonradan değiştirilmiş olabilir.",
                                "Part $label is signed with a different key than the base APK. The package may have been modified.")
                    }.onFailure { warnings += t("Parça $label okunamadı: ${it.message}", "Couldn't read part $label: ${it.message}") }
                }
            }.build()
            val names = entries.map { it.name } + splitEntries
            val archive = ArchiveFacts(
                entryCount = entries.size,
                dexFiles = names.filter { it.matches(DEX_NAME) },
                nativeLibraries = names.filter { it.substringAfter('!').startsWith("lib/") && it.endsWith(".so") },
                embeddedPackages = names.filter { n ->
                    !n.substringAfter('!').matches(DEX_NAME) &&
                        (n.endsWith(".apk", true) || n.endsWith(".dex", true) || n.endsWith(".jar", true))
                },
                splits = splitNames,
            )
            return Result(
                ApkFacts(
                    schemaVersion = CoreInfo.FACTS_SCHEMA_VERSION,
                    source = SourceInfo(displayName ?: apk.name, apk.length(), sha256),
                    manifest = manifest,
                    networkSecurity = nsc,
                    signing = signing,
                    archive = archive,
                    code = code,
                    deviceAdmins = deviceAdmins,
                    extractionWarnings = warnings,
                ),
                manifestXml,
            )
        }
    }

    /**
     * APKS/XAPK/APKM: kökte AndroidManifest.xml yoksa ve içinde APK'ler varsa, geçici klasöre açar.
     * Ana APK: base.apk ya da adı "split_config"/"config." ile başlamayan ve manifestinde split niteliği olmayan ilk APK.
     */
    private fun bundleParts(file: File): Triple<File, File, List<File>>? {
        val apks = runCatching {
            ZipFile(file).use { z ->
                val es = z.entries().asSequence().toList()
                if (es.any { it.name == "AndroidManifest.xml" }) return null
                es.filter { !it.isDirectory && it.name.endsWith(".apk", true) && !it.name.contains("..") }
            }
        }.getOrNull() ?: return null
        if (apks.isEmpty()) return null
        if (apks.size > MAX_BUNDLE_PARTS) throw IllegalStateException(t("Pakette çok fazla APK var (${apks.size})", "Too many APKs in the bundle (${apks.size})"))
        val dir = File(System.getProperty("java.io.tmpdir"), "apk-rontgen-paket-" + System.nanoTime()).apply { mkdirs() }
        var total = 0L
        val files = ZipFile(file).use { z ->
            apks.mapIndexed { i, e ->
                val out = File(dir, "%02d-".format(i) + e.name.substringAfterLast('/'))
                z.getInputStream(e).use { input -> out.outputStream().use { o ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        total += n
                        if (total > MAX_BUNDLE_BYTES) { dir.deleteRecursively(); throw IllegalStateException(t("Paket açıldığında çok büyük (> 1 GB)", "The bundle is too large when unpacked (> 1 GB)")) }
                        o.write(buf, 0, n)
                    }
                } }
                out
            }
        }
        fun isConfig(f: File) = f.name.substringAfter('-').let { it.startsWith("split_config") || it.startsWith("config.") || it.startsWith("split_") }
        val base = files.firstOrNull { it.name.substringAfter('-') == "base.apk" } ?: files.firstOrNull { !isConfig(it) } ?: files.first()
        return Triple(dir, base, files - base)
    }

    private fun deviceAdmins(zip: ZipFile, m: ManifestFacts): List<DeviceAdminFacts> {
        val profileDpcActivity = m.components.any { c -> c.intentFilters.any { "android.app.action.GET_PROVISIONING_MODE" in it.actions } }
        return m.components
            .filter { it.kind == ComponentKind.RECEIVER && it.permission == "android.permission.BIND_DEVICE_ADMIN" }
            .map { r ->
                val path = r.metaData["android.app.device_admin"]
                val policies = path?.let { p -> zip.getEntry(p) }?.let { e ->
                    runCatching { AxmlParser.parse(read(zip, e)) }.getOrNull()
                }?.walk()?.filter { it.name == "uses-policies" }?.flatMap { it.children.asSequence() }?.map { it.name }?.toList().orEmpty()
                val provisioning = profileDpcActivity ||
                    r.intentFilters.any { "android.app.action.PROFILE_PROVISIONING_COMPLETE" in it.actions }
                DeviceAdminFacts(r.name, policies.distinct(), provisioning)
            }
    }

    private fun networkSecurity(
        zip: ZipFile, entries: List<ZipEntry>, ref: String?, warnings: MutableList<String>,
    ): NetworkSecurityFacts? {
        if (ref == null) return null
        // Önce manifestin gösterdiği dosya; çözülemediyse res/ altındaki network-security-config kök elemanlı XML'ler.
        val direct = entries.firstOrNull { it.name == ref }
        val candidates = listOfNotNull(direct) + if (direct == null) entries.filter {
            it.name.startsWith("res/") && it.name.endsWith(".xml") && it.size in 1..(256 * 1024)
        } else emptyList()
        for (e in candidates) {
            val xml = runCatching { AxmlParser.parse(read(zip, e)) }.getOrNull() ?: continue
            NetworkSecurityExtractor.extract(xml, e.name)?.let { return it }
        }
        warnings += t("Ağ güvenliği yapılandırması bulunamadı: $ref", "Network security config not found: $ref")
        return null
    }

    private fun read(zip: ZipFile, e: ZipEntry): ByteArray = zip.getInputStream(e).use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > MAX_ENTRY_BYTES) throw IllegalStateException(t("${e.name} çok büyük (> 64 MB)", "${e.name} is too large (> 64 MB)"))
            out.write(buf, 0, n)
        }
        out.toByteArray()
    }

    fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                val n = input.read(buf); if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
