package com.apkrontgen.rules

import java.io.File

/**
 * V26: tarama geçmişinin dosya düzeni (uygulamadan ayrıldı, testlenebilir). Her tarama özeti
 * `<kök>/<paket>/<zaman>.json` olarak tutulur. Aynı dosya + aynı kurallar yeni kayıt açmaz;
 * paket başına en fazla [maxPerPackage], toplam en fazla [maxPackages] paket.
 */
class HistoryRepository(private val root: File, private val maxPerPackage: Int = 20, private val maxPackages: Int = 500) {
    private fun dir(pkg: String) = File(root, safeName(pkg))

    @Synchronized
    fun record(s: ScanSummary): ScanSummary? {
        if (s.packageName.isBlank()) return null
        val last = scans(s.packageName).firstOrNull()
        if (last != null && last.sha256 == s.sha256 && last.rulesVersion == s.rulesVersion) return last
        val d = dir(s.packageName).apply { mkdirs() }
        var f = File(d, "${s.scannedAt}.json")
        // Aynı milisaniyede iki tarama: üzerine yazma yerine sonraki boş adı kullan.
        var t = s.scannedAt
        while (f.exists()) { t++; f = File(d, "$t.json") }
        f.writeText(RuleJson.json.encodeToString(ScanSummary.serializer(), s))
        d.listFiles { x -> x.name.endsWith(".json") }?.sortedByDescending { order(it) }?.drop(maxPerPackage)?.forEach { it.delete() }
        trimPackages()
        return s
    }

    /** Bir paketin taramaları, yeniden eskiye. Okunamayan kayıtlar atlanır. */
    fun scans(pkg: String): List<ScanSummary> =
        dir(pkg).listFiles { f -> f.name.endsWith(".json") }.orEmpty()
            .sortedByDescending { order(it) }
            .mapNotNull { read(it) }

    /** Her paketin son taraması, yeniden eskiye. */
    fun latestPerPackage(): List<ScanSummary> =
        root.listFiles { f -> f.isDirectory }.orEmpty().mapNotNull { d ->
            d.listFiles { f -> f.name.endsWith(".json") }.orEmpty().sortedByDescending { order(it) }.firstNotNullOfOrNull { read(it) }
        }.sortedByDescending { it.scannedAt }

    /** [report]'un aynı paketin farklı bir dosyasıyla yapılmış önceki taramaya göre farkı. */
    fun diffWithPrevious(current: ScanSummary): VersionDiff? {
        val prev = scans(current.packageName).firstOrNull { it.sha256 != current.sha256 } ?: return null
        return VersionDiff.compare(prev, current)
    }

    /** Son taramadan sonra güncellenmiş paketler. [updateTime] kurulu değilse null döner. */
    fun updatedSinceLastScan(updateTime: (String) -> Long?): List<ScanSummary> =
        latestPerPackage().filter { s ->
            val t = updateTime(s.packageName) ?: return@filter false
            t > (s.installedUpdateTime ?: s.scannedAt)
        }

    fun clear() { root.deleteRecursively() }
    fun deletePackage(pkg: String) { dir(pkg).deleteRecursively() }

    private fun read(f: File) = runCatching { RuleJson.json.decodeFromString(ScanSummary.serializer(), f.readText()) }.getOrNull()

    /** Dosya adındaki zaman damgası sayısal sıralanır (ad uzunluğu değişse de doğru). */
    private fun order(f: File) = f.name.removeSuffix(".json").toLongOrNull() ?: Long.MIN_VALUE

    private fun trimPackages() {
        val dirs = root.listFiles { f -> f.isDirectory }.orEmpty()
        if (dirs.size <= maxPackages) return
        dirs.sortedBy { d -> d.listFiles()?.maxOfOrNull { order(it) } ?: Long.MIN_VALUE }.take(dirs.size - maxPackages).forEach { it.deleteRecursively() }
    }

    companion object {
        /** Paket adı klasör adına güvenle çevrilir (yol ayırıcı ve ".." kaçamaz). */
        fun safeName(pkg: String): String = pkg.replace(Regex("[^A-Za-z0-9._]"), "_").let { if (it.isEmpty() || it.all { c -> c == '.' }) "_$it" else it }
    }
}
