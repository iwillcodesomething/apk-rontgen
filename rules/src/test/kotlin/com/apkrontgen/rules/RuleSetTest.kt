package com.apkrontgen.rules

import kotlin.test.Test
import kotlin.test.assertTrue

class RuleSetTest {
    @Test
    fun allRulesLoadAndAreWellFormed() {
        val rs = Fixtures.ruleSet
        assertTrue(rs.rules.size >= 30, "Kural sayısı beklenenden az: ${rs.rules.size}")
        for (r in rs.rules) {
            assertTrue(r.id.matches(Regex("[A-Z0-9_]+")), "Kural kimliği biçimi: ${r.id}")
            assertTrue(r.title.isNotBlank() && r.description.isNotBlank() && r.advice.isNotBlank(), "Boş metin: ${r.id}")
            assertTrue(r.weight in 0..100, "Ağırlık aralık dışı: ${r.id}")
            // Değişmez kural 3: hiçbir metin "kesin güvenli" / "virüs yok" demez.
            val text = (r.title + r.description + r.advice).lowercase()
            assertTrue("kesin güvenli" !in text && "virüs yok" !in text, "Yasak ifade: ${r.id}")
        }
    }
}
