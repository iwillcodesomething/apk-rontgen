package com.apkrontgen.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ScoreModelTest {
    private val model = assertNotNull(Fixtures.ruleSet.scoreModel)

    private fun f(id: String, w: Int, cat: Category) =
        Finding(id, id, "", "", w, Severity.fromWeight(w), cat, listOf(Evidence(EvidenceType.STRING, "x")))

    @Test
    fun syntheticBands() {
        fun level(name: String) = ReportBuilder.build(Fixtures.load("sentetik/$name.facts.json"), Fixtures.ruleSet)
        assertEquals(RiskLevel.VERY_HIGH, level("riskli").level)
        assertEquals(RiskLevel.VERY_HIGH, level("tehlikeli").level) // V31: root yükleyici kalıbı
        val temiz = level("temiz")
        assertEquals(RiskLevel.LOW, temiz.level)
        assertTrue(temiz.score < 10, "temiz puanı: ${temiz.score}")
    }

    @Test
    fun noFindingsIsZero() = assertEquals(0, model.score(emptyList()).score)

    @Test
    fun sameCategoryFindingsAreCapped() {
        val many = (1..20).map { f("T$it", 8, Category.TRACKING) }
        val r = model.score(many)
        // TRACKING tavanı 20: yirmi takip bulgusu tek başına "yüksek" seviyeye çıkaramaz.
        assertTrue(r.raw <= 20.0 + 1e-9, "ham: ${r.raw}")
        assertTrue(ReportBuilder.levelOf(r.score) <= RiskLevel.MEDIUM)
    }

    @Test
    fun unverifiedSignatureFloor() {
        val r = model.score(listOf(f("SIG_NOT_VERIFIED", 40, Category.INTEGRITY)))
        assertTrue(r.score >= 75)
        assertNotNull(r.floorReason)
    }

    @Test
    fun patternRequiresAllGroups() {
        // V15: banka truva atı kalıbı = erişilebilirlik + (üstte pencere, SMS, bildirim okuma, banka listesi)'nden en az ikisi.
        val acc = f("COMP_ACCESSIBILITY", 40, Category.CONTROL)
        val partial = model.score(listOf(acc, f("PERM_OVERLAY", 20, Category.CONTROL)))
        assertTrue(partial.patterns.isEmpty())
        val noIntent = model.score(listOf(acc, f("PERM_OVERLAY", 20, Category.CONTROL), f("PERM_SMS", 35, Category.PRIVACY)))
        // V30: yetkiler tek başına kalıp oluşturmaz; kötü niyet işareti (ör. banka hedef listesi) gerekir.
        assertTrue(noIntent.patterns.isEmpty())
        assertTrue(noIntent.score <= 49)
        val full = model.score(listOf(acc, f("PERM_OVERLAY", 20, Category.CONTROL), f("PERM_SMS", 35, Category.PRIVACY), f("CODE_BANK_TARGETS", 25, Category.PRIVACY)))
        assertEquals(listOf("PAT_BANKER"), full.patterns.map { it.id })
        assertTrue(full.score >= 80 && full.score > partial.score)
    }

    @Test
    fun onlyLowFindingsStayLow() {
        val lows = listOf(f("A", 8, Category.PRIVACY), f("B", 8, Category.INSTALL), f("C", 6, Category.CONTROL), f("D", 2, Category.BLIND_SPOT))
        assertEquals(RiskLevel.LOW, ReportBuilder.levelOf(model.score(lows).score))
        val manyLows = lows + f("E", 8, Category.NETWORK) + f("F", 8, Category.TRACKING)
        assertTrue(ReportBuilder.levelOf(model.score(manyLows).score) >= RiskLevel.MEDIUM, "Çok sayıda düşük bulgu birikince orta olabilmeli")
    }

    @Test
    fun singleMediumCannotBeHigh() {
        val r = model.score(listOf(f("A", 18, Category.INSTALL), f("B", 8, Category.PRIVACY), f("C", 8, Category.INSTALL), f("D", 6, Category.CONTROL)))
        assertTrue(r.score <= 49, "puan ${r.score}")
    }

    @Test
    fun monotonic() {
        val base = listOf(f("A", 10, Category.PRIVACY))
        val more = base + f("B", 10, Category.NETWORK)
        assertTrue(model.score(more).score >= model.score(base).score)
    }

    @Test
    fun verdictNeverSaysSafe() {
        for (name in listOf("riskli", "temiz", "tehlikeli")) {
            val v = assertNotNull(ReportBuilder.build(Fixtures.load("sentetik/$name.facts.json"), Fixtures.ruleSet).verdict)
            val text = (v.headline + v.summary + v.steps.joinToString()).lowercase()
            assertTrue("virüs yok" !in text && "güvenlidir" !in text, "Yasak ifade ($name): $text")
        }
    }
}
