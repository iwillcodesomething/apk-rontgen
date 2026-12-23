package com.apkrontgen.app

import android.content.Context
import android.content.Intent
import com.apkrontgen.app.analysis.ReportShare
import com.apkrontgen.app.isolation.PermissionPolicy
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ShareAndPolicyTest {
    private val ctx: Context = RuntimeEnvironment.getApplication()
    @org.junit.Before fun turkce() { com.apkrontgen.core.i18n.Tr.lang = "tr" }

    @Test
    fun sharedTextNeverSaysSafeAndStaysInCache() {
        val r = TestSupport.report("olcum-sdk/banka.facts.json")
        val chooser = ReportShare.shareText(ctx, r, null)
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertEquals("text/plain", send.type)
        val files = File(ctx.cacheDir, "paylas").listFiles()!!.toList()
        assertEquals(1, files.size)
        val text = files.single().readText()
        assertFalse(Regex("(?i)kesin(likle)? güvenli(dir)?\\b(?! değil)").containsMatchIn(text.replace("kesin güvenli değil", "")), text)
        assertTrue(text.contains("statik", ignoreCase = true) || text.contains("Statik"))
        // Yeni paylaşım eskisini siler (önbellekte rapor birikmez).
        ReportShare.shareText(ctx, TestSupport.report("kalip2/pano-korsani.facts.json"), null)
        assertEquals(1, File(ctx.cacheDir, "paylas").listFiles()!!.size)
    }

    @Test
    fun permissionSuggestionsOnlyDeclaredRuntime() {
        val r = TestSupport.report("kalip/banka-truva.facts.json")
        val s = PermissionPolicy.suggestions(r)
        val declared = r.facts.manifest.usesPermissions.map { it.name }.toSet()
        assertTrue(s.isNotEmpty())
        assertTrue(s.keys.all { it in declared })
        assertTrue("android.permission.SYSTEM_ALERT_WINDOW" !in s)
        assertTrue(PermissionPolicy.notBlockable(r).none { it in s })
    }
}
