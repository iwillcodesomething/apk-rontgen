package com.apkrontgen.app

import android.content.Context
import android.net.Uri
import com.apkrontgen.app.analysis.RuleSets
import com.apkrontgen.rules.ClasspathRuleSource
import com.apkrontgen.rules.RulePack
import com.apkrontgen.rules.RuleSet
import java.io.File
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** V28: kural paketi içe aktarma uçtan uca (uygulama dosyası, geri alma koruması, yerleşik kurallara dönüş). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RuleSetsTest {
    private val ctx: Context = RuntimeEnvironment.getApplication()
    private val key by lazy { RulePack.privateKey(File(System.getProperty("rulepack.pem")).readText()) }
    @After fun reset() = RuleSets.resetToBuiltin(ctx)

    private fun packUri(v: Int): Uri {
        val f = File(ctx.cacheDir, "paket-$v.arpack").apply { writeText(RulePack.build(ClasspathRuleSource, v, "2026-12-23T00:00:00Z", key)) }
        return Uri.fromFile(f)
    }

    @Test
    fun builtinRulesMatchRepoRules() {
        RuleSets.resetToBuiltin(ctx)
        assertEquals(RuleSet.load(ClasspathRuleSource).version, RuleSets.get(ctx).version)
        assertFalse(RuleSets.info(ctx).fromPack)
    }

    @Test
    fun importThenRollbackRejected() {
        assertTrue(RuleSets.import(ctx, packUri(5)).isSuccess)
        val info = RuleSets.info(ctx)
        assertTrue(info.fromPack); assertEquals(5, info.packVersion)
        assertTrue(RuleSets.import(ctx, packUri(5)).isFailure)
        assertTrue(RuleSets.import(ctx, packUri(4)).isFailure)
        assertTrue(RuleSets.import(ctx, packUri(6)).isSuccess)
        assertEquals(6, RuleSets.info(ctx).packVersion)
    }

    @Test
    fun garbageKeepsCurrentPack() {
        assertTrue(RuleSets.import(ctx, packUri(7)).isSuccess)
        val junk = Uri.fromFile(File(ctx.cacheDir, "cop.arpack").apply { writeText("{\"payload\":\"AAAA\",\"sig\":\"AAAA\"}") })
        assertTrue(RuleSets.import(ctx, junk).isFailure)
        assertEquals(7, RuleSets.info(ctx).packVersion)
        RuleSets.resetToBuiltin(ctx)
        assertFalse(RuleSets.info(ctx).fromPack)
    }
}
