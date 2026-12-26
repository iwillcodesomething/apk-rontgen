package com.apkrontgen.core

import com.apkrontgen.core.dex.DexFile
import com.apkrontgen.core.dex.StringClassifier
import com.apkrontgen.core.io.MalformedDataException
import java.util.zip.ZipFile
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CodeExtractorTest {
    @Test
    fun urlClassifier() {
        assertEquals(listOf("http://node19.ornek.invalid:61151"), StringClassifier.urls("http://node19.ornek.invalid:61151"))
        assertEquals(listOf("10.1.2.3:8080/x"), StringClassifier.urls("10.1.2.3:8080/x"))
        assertTrue(StringClassifier.urls("1.2.3.4-beta").isEmpty())
        assertTrue(StringClassifier.urls("http://schemas.android.com/apk/res/android").isEmpty())
        assertTrue(StringClassifier.urls("kısa").isEmpty())
    }

    @Test
    fun riskliCodeFacts() {
        val code = ApkAnalyzer.analyze(TestApks.file("riskli")).facts.code!!
        assertEquals(1, code.dexFiles)
        val calls = code.apiCalls.associateBy { it.value }
        assertEquals(listOf("com.example.riskli.MainActivity"), calls.getValue("android.webkit.WebView.addJavascriptInterface").sources)
        assertEquals(listOf("com.google.android.gms.dynamite.DynamiteModule"), calls.getValue("dalvik.system.DexClassLoader.<init>").sources)
        assertTrue("com.example.riskli.update.AppUpdateManager.installApk" in code.appMethods)
        assertTrue(code.urls.any { it.value == "http://node19.ornek-sunucu.invalid:61151/panel" })
        assertTrue("com.google.firebase.analytics" in code.packages)
    }

    /** V31: aynı sınıfta birlikte görülen davranışlar kaynak sınırı olmadan tutulur. */
    @Test
    fun behaviourClassesFromRealDex() {
        val code = ApkAnalyzer.analyze(TestApks.file("tehlikeli")).facts.code!!
        val casus = code.behaviourClasses!!.single { it.name == "com.example.tehlikeli.Casus" }
        for (item in listOf("java.lang.Runtime.exec", "dalvik.system.DexClassLoader.<init>", "string:su-binary", "android.telephony.SmsManager.sendTextMessage"))
            assertTrue(item in casus.items, "$item yok: ${casus.items}")
        // Tek davranışı olan sınıflar listeye girmez.
        assertTrue(code.behaviourClasses!!.all { it.items.size >= 2 })
        val temiz = ApkAnalyzer.analyze(TestApks.file("temiz")).facts.code!!
        assertTrue(temiz.behaviourClasses!!.isEmpty(), "${temiz.behaviourClasses}")
    }

    @Test
    fun suBinaryOnlyAsPath() {
        val re = com.apkrontgen.core.dex.CodeExtractor.SU_BINARY
        assertTrue(re.matches("/system/xbin/su")); assertTrue(re.matches("/sbin/su")); assertTrue(re.matches("/data/local/xbin/su"))
        // Tek başına "su" (ör. Sundaca dil kodu) sayılmaz.
        assertTrue(!re.matches("su")); assertTrue(!re.matches("/system/xbin/sudo"))
    }

    @Test
    fun fuzzedDexNeverThrowsUnexpectedError() {
        val original = ZipFile(TestApks.file("riskli")).use { z -> z.getInputStream(z.getEntry("classes.dex")).readBytes() }
        val rnd = Random(7)
        repeat(300) {
            val b = original.copyOf()
            repeat(1 + rnd.nextInt(16)) { b[112 + rnd.nextInt(b.size - 112)] = rnd.nextInt(256).toByte() }
            val e = runCatching {
                val dex = DexFile.parse(b)
                dex.forEachClass { c ->
                    c.invokedMethods.forEach { dex.methodRef(it) }; c.stringIds.forEach { dex.string(it) }; c.staticFieldIds.forEach { dex.fieldClass(it) }
                }
            }.exceptionOrNull()
            if (e != null && e !is MalformedDataException) throw AssertionError("Bozuk DEX'te beklenmeyen hata: $e", e)
        }
    }
}
