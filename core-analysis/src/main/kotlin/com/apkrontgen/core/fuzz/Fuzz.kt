package com.apkrontgen.core.fuzz

import com.apkrontgen.core.ApkAnalyzer
import com.apkrontgen.core.arsc.ArscTable
import com.apkrontgen.core.axml.AxmlParser
import com.apkrontgen.core.dex.CodeExtractor
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.random.Random

/**
 * V23: bozuk ve kasıtlı bozulmuş girdilere dayanıklılık denetimi. Tohum APK'lerin parçaları (manifest, resources.arsc,
 * classes.dex) ve APK'nin kendisi rastgele bozulur; ayrıştırıcıların
 *  - çökmeden (yalnızca kontrollü istisna; OutOfMemoryError / StackOverflowError yok),
 *  - zaman sınırı içinde ([timeoutMs])
 * bittiği doğrulanır. Tekrarlanabilir: aynı tohum aynı girdileri üretir.
 */
class Fuzz(private val seeds: List<File>, private val seed: Long = 1, private val timeoutMs: Long = 3_000, private val work: File) {
    data class Failure(val target: String, val iteration: Int, val kind: String, val message: String, val input: File?)
    data class Result(val runs: Int, val failures: List<Failure>, val slowestMs: Long, val byTarget: Map<String, Int>)

    private val rnd = Random(seed)
    private fun newPool() = Executors.newSingleThreadExecutor { r -> Thread(null, r, "fuzz", 1024L * 1024).apply { isDaemon = true } }
    private var pool = newPool()

    private class Parts(val apk: File, val entries: List<Pair<String, ByteArray>>) {
        fun get(n: String) = entries.firstOrNull { it.first == n }?.second
    }

    private val parts: List<Parts> = seeds.map { f ->
        ZipFile(f).use { z -> Parts(f, z.entries().asSequence().filter { !it.isDirectory }.map { e -> e.name to z.getInputStream(e).readBytes() }.toList()) }
    }

    fun mutate(src: ByteArray): ByteArray {
        val b = src.copyOf()
        if (b.isEmpty()) return b
        when (rnd.nextInt(7)) {
            0 -> repeat(1 + rnd.nextInt(8)) { val i = rnd.nextInt(b.size); b[i] = (b[i].toInt() xor (1 shl rnd.nextInt(8))).toByte() }
            1 -> repeat(1 + rnd.nextInt(4)) { b[rnd.nextInt(b.size)] = rnd.nextInt(256).toByte() }
            // "İlginç" değerler: sayaç/ofset alanlarını aşırı uçlara çeker.
            2 -> repeat(1 + rnd.nextInt(3)) {
                val i = rnd.nextInt(b.size).let { it - it % 4 }.coerceAtMost(b.size - 4).coerceAtLeast(0)
                val v = listOf(0, -1, 0x7FFFFFFF, 0x80000000.toInt(), 0xFFFF, 0x10000, b.size, b.size + 1, 8)[rnd.nextInt(9)]
                if (b.size >= 4) for (k in 0 until 4) b[i + k] = (v ushr (8 * k)).toByte()
            }
            3 -> return b.copyOf(rnd.nextInt(b.size))
            4 -> { val i = rnd.nextInt(b.size); val n = rnd.nextInt(minOf(4096, b.size - i) + 1); return b.copyOfRange(0, i) + b.copyOfRange(i, i + n) + b.copyOfRange(i, b.size) }
            5 -> { val i = rnd.nextInt(b.size); val n = rnd.nextInt(minOf(256, b.size - i) + 1); return b.copyOfRange(0, i) + b.copyOfRange(i + n, b.size) }
            else -> { val i = rnd.nextInt(b.size); val n = minOf(64, b.size - i); for (k in i until i + n) b[k] = 0 }
        }
        return b
    }

    private fun zip(entries: List<Pair<String, ByteArray>>, out: File) {
        ZipOutputStream(out.outputStream()).use { z ->
            entries.forEach { (n, d) ->
                val e = ZipEntry(n)
                if (n.endsWith(".arsc")) { e.method = ZipEntry.STORED; e.size = d.size.toLong(); e.compressedSize = d.size.toLong(); e.crc = CRC32().apply { update(d) }.value }
                z.putNextEntry(e); z.write(d); z.closeEntry()
            }
        }
    }

    /** Bir hedefi zaman sınırıyla çalıştırır. Kontrollü istisna (Exception) kabul; Error veya zaman aşımı hatadır. */
    private fun guard(target: String, it: Int, input: () -> ByteArray?, block: () -> Unit, failures: MutableList<Failure>, slowest: LongArray) {
        val t0 = System.nanoTime()
        val f = pool.submit(Callable { runCatching(block).exceptionOrNull() })
        val err: Throwable? = try { f.get(timeoutMs, TimeUnit.MILLISECONDS) } catch (e: TimeoutException) { f.cancel(true); pool.shutdownNow(); pool = newPool(); e }
        val ms = (System.nanoTime() - t0) / 1_000_000
        slowest[0] = maxOf(slowest[0], ms)
        val bad = when (err) { null, is Exception -> err is TimeoutException; else -> true }
        if (bad) {
            val saved = input()?.let { b -> File(work, "hata-$target-$it.bin").apply { writeBytes(b) } }
            failures += Failure(target, it, if (err is TimeoutException) "zaman aşımı (> $timeoutMs ms)" else err!!::class.java.simpleName, err.message ?: "", saved)
        }
    }

    fun run(iterations: Int): Result {
        work.mkdirs()
        val failures = mutableListOf<Failure>()
        val slowest = longArrayOf(0)
        val count = HashMap<String, Int>()
        for (i in 0 until iterations) {
            val p = parts[rnd.nextInt(parts.size)]
            val target = listOf("manifest", "arsc", "dex", "apk")[i % 4]
            count[target] = (count[target] ?: 0) + 1
            when (target) {
                "manifest" -> p.get("AndroidManifest.xml")?.let(::mutate)?.let { b -> guard(target, i, { b }, { AxmlParser.parse(b) }, failures, slowest) }
                "arsc" -> p.get("resources.arsc")?.let(::mutate)?.let { b -> guard(target, i, { b }, { ArscTable.parse(b).allStrings().count() }, failures, slowest) }
                "dex" -> p.get("classes.dex")?.let(::mutate)?.let { b -> guard(target, i, { b }, { CodeExtractor().apply { addDex("classes.dex", b) }.build() }, failures, slowest) }
                "apk" -> {
                    val which = rnd.nextInt(p.entries.size)
                    val entries = p.entries.mapIndexed { k, e -> if (k == which) e.first to mutate(e.second) else e }
                    val f = File(work, "girdi.apk"); zip(entries, f)
                    // Ara sıra ZIP'in kendisini (merkezi dizin dahil) boz.
                    if (rnd.nextInt(4) == 0) f.writeBytes(mutate(f.readBytes()))
                    val bytes = f.readBytes()
                    guard(target, i, { bytes }, { ApkAnalyzer.analyze(f) }, failures, slowest)
                }
            }
        }
        return Result(iterations, failures, slowest[0], count)
    }

    companion object {
        /** Bilinçli olarak üretilmiş saldırgan girdiler (rastgele değil). Her biri: ad → APK dosyası. */
        fun crafted(dir: File, seedApk: File): Map<String, File> {
            dir.mkdirs()
            val base = ZipFile(seedApk).use { z -> z.entries().asSequence().filter { !it.isDirectory }.map { e -> e.name to z.getInputStream(e).readBytes() }.toList() }
            fun write(name: String, entries: List<Pair<String, ByteArray>>, stored: Boolean = false): File = File(dir, "$name.apk").also { f ->
                ZipOutputStream(f.outputStream()).use { z ->
                    if (!stored) z.setLevel(9)
                    entries.forEach { (n, d) -> z.putNextEntry(ZipEntry(n)); z.write(d); z.closeEntry() }
                }
            }
            val out = LinkedHashMap<String, File>()
            // Sıkıştırma bombası: 200 MB sıfır → birkaç yüz KB.
            out["zip-bombasi"] = File(dir, "zip-bombasi.apk").also { f ->
                ZipOutputStream(f.outputStream()).use { z ->
                    z.setLevel(9); base.forEach { (n, d) -> z.putNextEntry(ZipEntry(n)); z.write(d); z.closeEntry() }
                    z.putNextEntry(ZipEntry("assets/bos.bin")); val zero = ByteArray(1 shl 20); repeat(200) { z.write(zero) }; z.closeEntry()
                }
            }
            // Manifest bombası: classes.dex yerine 200 MB'a açılan dex.
            out["dex-bombasi"] = File(dir, "dex-bombasi.apk").also { f ->
                ZipOutputStream(f.outputStream()).use { z ->
                    z.setLevel(9); base.filter { it.first != "classes.dex" }.forEach { (n, d) -> z.putNextEntry(ZipEntry(n)); z.write(d); z.closeEntry() }
                    z.putNextEntry(ZipEntry("classes.dex")); val zero = ByteArray(1 shl 20); repeat(200) { z.write(zero) }; z.closeEntry()
                }
            }
            // Çok sayıda girdi (60 000 boş dosya).
            out["cok-girdi"] = write("cok-girdi", base + (0 until 60_000).map { "assets/d$it" to ByteArray(0) })
            // Çok sayıda DEX (classes2..classes200.dex, aynı içerik).
            base.firstOrNull { it.first == "classes.dex" }?.let { dex ->
                out["cok-dex"] = write("cok-dex", base + (2..200).map { "classes$it.dex" to dex.second })
            }
            // Derin iç içe manifest: 200 000 seviye.
            out["derin-manifest"] = write("derin-manifest", base.map { if (it.first == "AndroidManifest.xml") it.first to deepAxml(200_000) else it })
            return out
        }

        /** Kök altında [depth] seviye iç içe eleman içeren geçerli bir AXML üretir. */
        fun deepAxml(depth: Int): ByteArray {
            val strings = listOf("manifest", "a", "package", "com.ornek.derin")
            val pool = stringPool(strings)
            val body = ByteArrayOutputStream()
            fun startEl(nameIdx: Int, attrs: List<Pair<Int, Int>> = emptyList()) {
                val size = 36 + attrs.size * 20
                le16(body, 0x0102); le16(body, 16); le32(body, size); le32(body, 1); le32(body, -1)
                le32(body, -1); le32(body, nameIdx); le16(body, 20); le16(body, 20); le16(body, attrs.size); le16(body, 0); le16(body, 0); le16(body, 0)
                attrs.forEach { (n, v) -> le32(body, -1); le32(body, n); le32(body, v); le16(body, 8); body.write(0); body.write(3); le32(body, v) }
            }
            fun endEl(nameIdx: Int) { le16(body, 0x0103); le16(body, 16); le32(body, 24); le32(body, 1); le32(body, -1); le32(body, -1); le32(body, nameIdx) }
            startEl(0, listOf(2 to 3))
            repeat(depth) { startEl(1) }
            repeat(depth) { endEl(1) }
            endEl(0)
            val total = 8 + pool.size + body.size()
            val out = ByteArrayOutputStream()
            le16(out, 0x0003); le16(out, 8); le32(out, total); out.write(pool); body.writeTo(out)
            return out.toByteArray()
        }

        private fun stringPool(strings: List<String>): ByteArray {
            val data = ByteArrayOutputStream(); val offs = mutableListOf<Int>()
            strings.forEach { s -> offs += data.size(); le16(data, s.length); s.forEach { c -> le16(data, c.code) }; le16(data, 0) }
            while (data.size() % 4 != 0) data.write(0)
            val header = 28; val stringsStart = header + offs.size * 4
            val out = ByteArrayOutputStream()
            le16(out, 0x0001); le16(out, header); le32(out, stringsStart + data.size()); le32(out, strings.size); le32(out, 0); le32(out, 0); le32(out, stringsStart); le32(out, 0)
            offs.forEach { le32(out, it) }; data.writeTo(out)
            return out.toByteArray()
        }

        private fun le16(o: ByteArrayOutputStream, v: Int) { o.write(v and 0xFF); o.write((v ushr 8) and 0xFF) }
        private fun le32(o: ByteArrayOutputStream, v: Int) { for (k in 0 until 4) o.write((v ushr (8 * k)) and 0xFF) }
    }
}
