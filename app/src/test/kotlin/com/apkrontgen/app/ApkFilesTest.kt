package com.apkrontgen.app

import android.content.Context
import android.net.Uri
import com.apkrontgen.app.analysis.ApkFiles
import com.apkrontgen.core.io.BoundedCopy
import java.io.File
import java.util.zip.ZipException
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** V28: dışarıdan gelen APK'nin geçici kopyası her durumda silinir; hatalar okunur bir cümleye çevrilir. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ApkFilesTest {
    private val ctx: Context = RuntimeEnvironment.getApplication()
    @org.junit.Before fun turkce() { com.apkrontgen.core.i18n.Tr.lang = "tr" }
    private fun copies() = File(ctx.cacheDir, "tarama").listFiles().orEmpty().toList()

    @Test
    fun copyIsDeletedAfterUseAndOnError() {
        val src = File(ctx.filesDir, "girdi.apk").apply { writeBytes(ByteArray(4096) { 1 }) }
        val size = ApkFiles.withCopy(ctx, Uri.fromFile(src)) { f -> assertTrue(f.exists()); f.length() }
        assertEquals(4096, size)
        assertTrue(copies().isEmpty())
        assertFailsWith<IllegalStateException> { ApkFiles.withCopy(ctx, Uri.fromFile(src)) { error("inceleme hatası") } }
        assertTrue(copies().isEmpty())
    }

    @Test
    fun cleanCacheRemovesLeftovers() {
        File(ctx.cacheDir, "tarama").apply { mkdirs() }.resolve("yarim.apk").writeText("x")
        ApkFiles.cleanCache(ctx)
        assertTrue(copies().isEmpty())
    }

    @Test
    fun friendlyErrors() {
        assertTrue("1,5 GB" in ApkFiles.friendlyError(BoundedCopy.TooLargeException(1)))
        assertTrue("ZIP" in ApkFiles.friendlyError(ZipException("x")))
        assertTrue("izni" in ApkFiles.friendlyError(SecurityException()))
        assertTrue("bulunamadı" in ApkFiles.friendlyError(java.io.FileNotFoundException()))
        assertTrue("incelenemedi" in ApkFiles.friendlyError(RuntimeException("kırık")))
    }
}
