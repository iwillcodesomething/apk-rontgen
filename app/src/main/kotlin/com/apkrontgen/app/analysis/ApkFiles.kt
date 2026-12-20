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
object RuleSets {
    @Volatile private var cached: RuleSet? = null

    fun get(ctx: Context): RuleSet = cached ?: synchronized(this) {
        cached ?: RuleSet.load(RuleSource { name ->
            ctx.applicationContext.assets.open("rules/$name").bufferedReader().use { it.readText() }
        }).also { cached = it }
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
