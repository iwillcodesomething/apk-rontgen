package com.apkrontgen.cleaner

import com.android.apksig.ApkSigner
import com.apkrontgen.core.axml.AxmlParser
import com.apkrontgen.core.axml.AxmlWriter
import java.io.File
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Yeniden imzalama anahtarı: cihazda yerel olarak üretilir, cihazdan çıkmaz. */
class SigningKey(val privateKey: PrivateKey, val certificates: List<X509Certificate>)

data class CleanResult(
    val output: File,
    /** Yapılan her değişiklik, düz Türkçe. */
    val changes: List<String>,
    /** Derin temizlik yapıldı mı (DEX değişti, etkisiz sarmalayıcılar eklendi). */
    val deep: Boolean = false,
    /** Kapatılan bileşenler ve yeniden açılmaları kodda engellendiyse true. */
    val componentsLocked: Boolean = false,
)

class CleanException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Temizlenmiş kopya üretir: manifesti değiştirir, eski imzaları atar, yeniden paketler ve
 * yerel anahtarla imzalar. DEX koduna, kaynaklara ve yerel kütüphanelere dokunmaz.
 */
object ApkCleaner {
    /** Atılacak eski imza dosyaları (v1). Diğer META-INF dosyaları korunur. */
    private val OLD_SIGNATURE = Regex("""META-INF/([^/]+\.(SF|RSA|DSA|EC)|MANIFEST\.MF)""", RegexOption.IGNORE_CASE)

    /** Kullanıcıya her zaman gösterilen uyarılar (değişmez kural 3: "kesin güvenli" denmez). */
    val WARNINGS = listOf(
        "Temizlenmiş kopya tamamen güvenli değildir: yalnızca manifestteki izinler ve bileşenler değişir, uygulamanın kodu aynı kalır.",
        "Bazı özellikler çalışmayabilir; kendi imzasını denetleyen uygulamalar hiç açılmayabilir.",
        "Kaldırılan izinler geri gelmez, ama kapatılan bileşenleri uygulama kendi kodundan yeniden açabilir.",
        "Derin temizlik yalnızca bulunan çağrıları etkisizleştirir; şifrelenmiş, sonradan indirilen veya yansıma (reflection) ile yapılan çağrılara ulaşamaz.",
        "Kopya farklı bir imzayla imzalanır: orijinalin güncellemeleri bunun üzerine kurulamaz, orijinal yüklüyse önce kaldırılmalıdır.",
        "Bu kopya yalnızca kendi cihazınızda kişisel kullanım içindir; başkalarıyla paylaşmayın.",
        "Önerilen: temizlenmiş kopyayı da yalıtılmış alana kurun.",
    )

    fun clean(input: File, options: List<CleanOption>, key: SigningKey, workDir: File, outName: String = "temiz-kopya.apk"): CleanResult {
        workDir.mkdirs()
        val unsigned = File(workDir, "imzasiz.tmp")
        val output = File(workDir, outName)
        try {
            val changes = ZipFile(input).use { zip ->
                val manifestEntry = zip.getEntry("AndroidManifest.xml") ?: throw CleanException("APK'de AndroidManifest.xml yok.")
                val doc = AxmlParser.parseDocument(zip.getInputStream(manifestEntry).use { it.readBytes() })
                if (doc.root.attributes.any { it.name == "isSplitRequired" || it.name == "requiredSplitTypes" } ||
                    doc.root.childrenNamed("application").firstOrNull()?.attributes?.any { it.name == "isSplitRequired" } == true
                ) throw CleanException("Bu uygulama parçalı (split) APK olarak dağıtılıyor; tek dosyalık temiz kopya kurulamaz.")
                val changes = ManifestCleaner.apply(doc, options).toMutableList()
                val deepOpts = options.filter { it.kind == CleanOption.Kind.DEX_NEUTRALIZE }
                var dexOut: Map<String, ByteArray> = emptyMap()
                if (deepOpts.isNotEmpty()) {
                    val dexes = zip.entries().asSequence().filter { DEX_NAME.matches(it.name) }
                        .associate { it.name to zip.getInputStream(it).use { s -> s.readBytes() } }
                    val r = DexNeutralizer.patch(dexes, deepOpts.mapNotNull { it.dexCategory }.toSet(), deepOpts.flatMap { it.dexAppMethods }.toSet())
                    dexOut = r.dexes
                    changes += r.changes
                }
                if (changes.isEmpty()) throw CleanException("Seçili değişiklik yok.")
                val manifest = AxmlWriter.write(doc)
                repack(zip, manifest, dexOut, unsigned)
                Triple(changes, dexOut.isNotEmpty(),
                    dexOut.isNotEmpty() && deepOpts.any { it.dexCategory == DexCategory.COMPONENT_TOGGLE })
            }
            sign(unsigned, output, key)
            return CleanResult(output, changes.first, changes.second, changes.third)
        } catch (e: CleanException) {
            throw e
        } catch (e: Exception) {
            throw CleanException("Temiz kopya üretilemedi: ${e.message ?: e.javaClass.simpleName}", e)
        } finally {
            unsigned.delete()
        }
    }

    private val DEX_NAME = Regex("classes\\d*\\.dex")

    private fun repack(zip: ZipFile, manifest: ByteArray, replaced: Map<String, ByteArray>, out: File) {
        ZipOutputStream(out.outputStream().buffered()).use { zos ->
            val seen = HashSet<String>()
            for (e in zip.entries()) {
                val name = e.name
                if (e.isDirectory || OLD_SIGNATURE.matches(name) || !seen.add(name)) continue
                val data = when (name) {
                    "AndroidManifest.xml" -> manifest
                    in replaced -> replaced.getValue(name)
                    else -> zip.getInputStream(e).use { it.readBytes() }
                }
                val ne = ZipEntry(name)
                if (e.method == ZipEntry.STORED && name != "AndroidManifest.xml" && name !in replaced) {
                    ne.method = ZipEntry.STORED
                    ne.size = data.size.toLong(); ne.compressedSize = data.size.toLong()
                    ne.crc = CRC32().apply { update(data) }.value
                } else ne.method = ZipEntry.DEFLATED
                ne.time = e.time
                zos.putNextEntry(ne)
                zos.write(data)
                zos.closeEntry()
            }
            // Derin temizlikte eklenen sarmalayıcı DEX'i.
            replaced.filterKeys { it !in seen }.forEach { (name, data) ->
                zos.putNextEntry(ZipEntry(name).apply { method = ZipEntry.DEFLATED })
                zos.write(data)
                zos.closeEntry()
            }
        }
    }

    private fun sign(input: File, output: File, key: SigningKey) {
        val signer = ApkSigner.SignerConfig.Builder("APKRONTGEN", key.privateKey, key.certificates).build()
        ApkSigner.Builder(listOf(signer))
            .setInputApk(input)
            .setOutputApk(output)
            .setCreatedBy("APK Rontgen")
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .build()
            .sign()
    }
}
