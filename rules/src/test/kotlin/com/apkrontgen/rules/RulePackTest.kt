package com.apkrontgen.rules

import java.io.File
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RulePackTest {
    private val repo = File(System.getProperty("fixtures.dir")).parentFile
    private val testPriv = RulePack.privateKey(File(repo, "signing/kural-paketi-test.pem").readText())
    private val testPub = RulePack.publicKey(File(repo, "signing/kural-paketi-test.pub").readText())

    private fun pack() = RulePack.build(ClasspathRuleSource, 3, "2026-12-22T00:00:00Z", testPriv)

    @Test
    fun signedPackLoadsSameRules() {
        val p = RulePack.verify(pack(), testPub)
        val rs = RuleSet.load(RulePack.source(p))
        assertEquals(Fixtures.ruleSet.version, rs.version)
        assertEquals(Fixtures.ruleSet.rules.map { it.id }, rs.rules.map { it.id })
        assertEquals(3, p.packVersion)
    }

    @Test
    fun tamperedPackRejected() {
        val env = pack()
        val payload = Regex("\"payload\":\"([^\"]+)\"").find(env)!!.groupValues[1]
        val orig = Base64.getDecoder().decode(payload).decodeToString()
        val text = orig.replace("\"packVersion\":3", "\"packVersion\":99")
        kotlin.test.assertNotEquals(orig, text)
        val forged = env.replace(payload, Base64.getEncoder().encodeToString(text.toByteArray()))
        assertFailsWith<RulePack.InvalidPack> { RulePack.verify(forged, testPub) }
    }

    @Test
    fun otherKeyRejected() {
        val other = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val env = RulePack.build(ClasspathRuleSource, 1, "x", other.private)
        assertFailsWith<RulePack.InvalidPack> { RulePack.verify(env, testPub) }
    }

    @Test
    fun garbageRejected() {
        assertFailsWith<RulePack.InvalidPack> { RulePack.verify("{\"rules\":[]}", testPub) }
        assertFailsWith<RulePack.InvalidPack> { RulePack.verify("bozuk", testPub) }
    }
}
