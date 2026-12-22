package com.apkrontgen.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AutoScanPolicyTest {
    private fun c(p: String, installed: Boolean = true, system: Boolean = false, scanned: Boolean = false) =
        AutoScanPolicy.Candidate(p, installed, system, scanned)

    @Test
    fun queueFiltersAndDedups() {
        val (now, later) = AutoScanPolicy.queue(
            listOf(c("a"), c("self"), c("gone", installed = false), c("sys", system = true), c("done", scanned = true), c("a"), c("b")),
            self = "self", pending = listOf("b", "old"),
        )
        assertEquals(listOf("b", "old", "a"), now)
        assertTrue(later.isEmpty())
    }

    @Test
    fun queueIsCapped() {
        val many = (1..30).map { c("p$it") }
        val (now, later) = AutoScanPolicy.queue(many, self = "x")
        assertEquals(AutoScanPolicy.MAX_PER_RUN, now.size)
        assertEquals(30 - AutoScanPolicy.MAX_PER_RUN, later.size)
        assertEquals("p${AutoScanPolicy.MAX_PER_RUN + 1}", later.first())
    }

    @Test
    fun noticeTexts() {
        val bad = ReportBuilder.build(Fixtures.load("kalip/banka-truva.facts.json"), Fixtures.ruleSet)
        val n1 = AutoScanPolicy.notice(bad, "Fatura Öde", updated = false)
        assertEquals(AutoScanPolicy.Outcome.MALICIOUS, n1.outcome)
        assertTrue("Zararlı görünüyor" in n1.title || "Looks malicious" in n1.title)
        val clean = ReportBuilder.build(Fixtures.load("gercek/1000kitap-2.47.3.facts.json"), Fixtures.ruleSet)
        val n2 = AutoScanPolicy.notice(clean, "1000Kitap", updated = true)
        assertEquals(AutoScanPolicy.Outcome.NO_SIGNS, n2.outcome)
        assertTrue("kanıtlamaz" in n2.text || "doesn't prove" in n2.text)
        listOf(n1, n2).forEach { n -> assertTrue("güvenli" !in (n.title + n.text).lowercase() && "safe" !in (n.title + n.text).lowercase()) }
    }
}
