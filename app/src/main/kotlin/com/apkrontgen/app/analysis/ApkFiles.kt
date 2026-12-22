package com.apkrontgen.app.analysis

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.apkrontgen.rules.RuleSet
import com.apkrontgen.rules.RuleSource
import java.io.File
import java.util.zip.ZipException
import com.apkrontgen.core.i18n.t

/** Kural seti tek sefer yüklenir (assets/rules). */
/**
 * Kural kümesi: yerleşik (assets) veya V18 içe aktarılmış imzalı kural paketi (files/kurallar/aktif.arpack).
 * Paket her yüklemede yeniden doğrulanır; doğrulanamazsa yerleşik kurallar kullanılır.
 */
object RuleSets {
    @Volatile private var cached: RuleSet? = null

    data class Info(val fromPack: Boolean, val rulesVersion: String, val packVersion: Int?, val createdAt: String?, val digest: String?, val testKey: Boolean)

    private fun packFile(ctx: Context) = File(ctx.applicationContext.filesDir, "kurallar/aktif.arpack")
    private fun publicKey() = com.apkrontgen.rules.RulePack.publicKey(com.apkrontgen.app.BuildConfig.RULEPACK_PUB)

    private fun builtin(ctx: Context): RuleSet = RuleSet.load(RuleSource { name ->
        ctx.applicationContext.assets.open("rules/$name").bufferedReader().use { it.readText() }
    })

    private fun activePack(ctx: Context): com.apkrontgen.rules.RulePack.Payload? = packFile(ctx).takeIf { it.isFile }?.let { f ->
        runCatching { com.apkrontgen.rules.RulePack.verify(f.readText(), publicKey()) }.getOrNull()
    }

    fun get(ctx: Context): RuleSet = cached ?: synchronized(this) {
        cached ?: (activePack(ctx)?.let { p ->
            runCatching { RuleSet.load(com.apkrontgen.rules.RulePack.source(p), t(" · paket ${p.packVersion}", " · pack ${p.packVersion}")) }.getOrNull()
        } ?: builtin(ctx)).also { cached = it }
    }

    fun info(ctx: Context): Info {
        val p = activePack(ctx)
        return if (p != null) Info(true, p.rulesVersion, p.packVersion, p.createdAt, com.apkrontgen.rules.RulePack.digest(p), com.apkrontgen.app.BuildConfig.RULEPACK_TEST_KEY)
        else Info(false, builtin(ctx).version, null, null, null, com.apkrontgen.app.BuildConfig.RULEPACK_TEST_KEY)
    }

    /**
     * Seçilen .arpack dosyasını doğrular ve etkinleştirir. Daha eski bir paket (geri alma saldırısı) reddedilir.
     * Başarıda kısa açıklama, hatada okunur bir neden döner.
     */
    fun import(ctx: Context, uri: Uri): Result<String> = runCatching {
        val text = ctx.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { t("Dosya açılamadı", "Couldn't open the file") }
            val bytes = input.readBytes()
            if (bytes.size > 8 * 1024 * 1024) throw com.apkrontgen.rules.RulePack.InvalidPack(t("Dosya kural paketi için çok büyük.", "The file is too large for a rule pack."))
            bytes.decodeToString()
        }
        val p = com.apkrontgen.rules.RulePack.verify(text, publicKey())
        val current = activePack(ctx)
        if (current != null && p.packVersion <= current.packVersion) throw com.apkrontgen.rules.RulePack.InvalidPack(
            t("Bu paket (sürüm ${p.packVersion}) kullanılan paketten (sürüm ${current.packVersion}) eski veya aynı.",
                "This pack (version ${p.packVersion}) is older than or the same as the one in use (version ${current.packVersion})."))
        packFile(ctx).apply { parentFile?.mkdirs() }.writeText(text)
        synchronized(this) { cached = null }
        t("Kural paketi ${p.packVersion} etkin (kurallar ${p.rulesVersion}).", "Rule pack ${p.packVersion} is active (rules ${p.rulesVersion}).")
    }

    fun resetToBuiltin(ctx: Context) {
        packFile(ctx).delete()
        synchronized(this) { cached = null }
    }
}

/** İçerik URI'sinden gelen APK'yi geçici olarak önbelleğe kopyalayıp işler; iş bitince kopyayı siler. */
object ApkFiles {
    private const val MAX_BYTES = 1536L * 1024 * 1024

    class TooLargeException : RuntimeException()

    fun <T> withCopy(ctx: Context, uri: Uri, block: (File) -> T): T {
        val dir = File(ctx.cacheDir, "tarama").apply { mkdirs() }
        val tmp = File.createTempFile("apk", ".apk", dir)
        try {
            ctx.contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { t("Dosya açılamadı", "Couldn't open the file") }
                tmp.outputStream().use { out ->
                    val buf = ByteArray(256 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_BYTES) throw TooLargeException()
                        out.write(buf, 0, n)
                    }
                }
            }
            return block(tmp)
        } finally {
            tmp.delete()
        }
    }

    /** Önceki oturumlardan yarım kalmış kopyaları temizler. */
    fun cleanCache(ctx: Context) {
        File(ctx.cacheDir, "tarama").listFiles()?.forEach { it.delete() }
    }

    fun displayName(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    fun friendlyError(err: Throwable): String = when (err) {
        is TooLargeException -> t("Dosya çok büyük (1,5 GB üstü). Bu sürüm bu boyuttaki dosyaları incelemiyor.", "The file is too large (over 1.5 GB). This version doesn't check files this big.")
        is ZipException -> t("Bu dosya geçerli bir APK değil veya bozuk (ZIP olarak açılamadı).", "This file isn't a valid APK or is damaged (it couldn't be opened as a ZIP).")
        is SecurityException -> t("Dosyaya erişim izni alınamadı. Dosyayı yeniden seçin.", "Couldn't get permission to access the file. Choose the file again.")
        is java.io.FileNotFoundException -> t("Dosya bulunamadı veya okunamadı.", "The file wasn't found or couldn't be read.")
        else -> t("Dosya incelenemedi: ${err.message ?: err.javaClass.simpleName}", "Couldn't check the file: ${err.message ?: err.javaClass.simpleName}")
    }
}
