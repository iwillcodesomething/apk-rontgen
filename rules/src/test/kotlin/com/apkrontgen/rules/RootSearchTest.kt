package com.apkrontgen.rules

import com.apkrontgen.core.model.CodeRef
import kotlin.test.Test
import kotlin.test.assertTrue

/** "su"/"magisk" stringinin yalnızca varlığı root araması sayılmaz; aynı sınıfta dosya kontrolü/komut çalıştırma gerekir. */
class RootSearchTest {
    private val base = Fixtures.load("sentetik/temiz.facts.json")

    private fun ids(strings: List<CodeRef>, apis: List<CodeRef>) = Fixtures.findingIds(
        base.copy(code = base.code!!.copy(notableStrings = strings, apiCalls = apis)),
    )

    @Test
    fun stringListWithoutUsageIsNotAFinding() {
        // Ör. bir güvenlik tarayıcısının kendi arama listesi: stringler var, kullanım yok.
        val s = listOf("su", "magisk", "/system/xbin/su").map { CodeRef(it, listOf("com.ornek.Tarayici"), 1) }
        assertTrue("CODE_ROOT_SEARCH" !in ids(s, emptyList()))
        // Başka bir sınıfta File.exists olması da yetmez.
        val other = listOf(CodeRef("java.io.File.exists", listOf("com.ornek.Baska"), 1))
        assertTrue("CODE_ROOT_SEARCH" !in ids(s, other))
    }

    @Test
    fun stringWithUsageInSameClassIsAFinding() {
        val s = listOf(CodeRef("/system/xbin/su", listOf("com.ornek.Kok"), 1))
        val a = listOf(CodeRef("java.io.File.exists", listOf("com.ornek.Kok"), 1))
        assertTrue("CODE_ROOT_SEARCH" in ids(s, a))
    }
}
