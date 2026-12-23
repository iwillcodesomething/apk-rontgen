package com.apkrontgen.rules

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** V26: kural paketi içe aktarma kararı (boyut, imza, geri alma koruması). */
class RulePackImportTest {
    private val repo = File(System.getProperty("fixtures.dir")).parentFile
    private val priv = RulePack.privateKey(File(repo, "signing/kural-paketi-test.pem").readText())
    private val pub = RulePack.publicKey(File(repo, "signing/kural-paketi-test.pub").readText())
    private fun pack(v: Int) = RulePack.build(ClasspathRuleSource, v, "2026-12-23T00:00:00Z", priv).toByteArray()

    @Test
    fun firstPackAccepted() {
        assertEquals(5, RulePack.acceptImport(pack(5), pub, null).packVersion)
    }

    @Test
    fun newerAcceptedOlderOrSameRejected() {
        val cur = RulePack.verify(pack(5).decodeToString(), pub)
        assertEquals(6, RulePack.acceptImport(pack(6), pub, cur).packVersion)
        val same = assertFailsWith<RulePack.InvalidPack> { RulePack.acceptImport(pack(5), pub, cur) }
        assertTrue("eski veya aynı" in same.message!! || "older" in same.message!!)
        assertFailsWith<RulePack.InvalidPack> { RulePack.acceptImport(pack(2), pub, cur) }
    }

    @Test
    fun oversizeRejectedBeforeParsing() {
        val big = ByteArray(RulePack.MAX_BYTES + 1) { ' '.code.toByte() }
        val e = assertFailsWith<RulePack.InvalidPack> { RulePack.acceptImport(big, pub, null) }
        assertTrue("büyük" in e.message!! || "large" in e.message!!)
    }

    @Test
    fun tamperedRejected() {
        val b = pack(7).decodeToString()
        val i = b.indexOf("\"payload\":\"") + 20
        val t = b.substring(0, i) + (if (b[i] == 'A') 'B' else 'A') + b.substring(i + 1)
        assertFailsWith<RulePack.InvalidPack> { RulePack.acceptImport(t.toByteArray(), pub, null) }
        assertFailsWith<RulePack.InvalidPack> { RulePack.acceptImport("çöp".toByteArray(), pub, null) }
    }
}
