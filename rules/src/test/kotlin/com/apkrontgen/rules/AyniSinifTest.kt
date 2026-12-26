package com.apkrontgen.rules

import com.apkrontgen.core.model.BehaviourClass
import com.apkrontgen.core.model.CodeRef
import com.apkrontgen.core.model.Component
import com.apkrontgen.core.model.ComponentKind
import com.apkrontgen.core.model.IntentFilterFacts
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** V31: "aynı kod yolunda" kuralları ve arama ekranı kuralının istisnası. */
class AyniSinifTest {
    private val sms = "android.telephony.SmsManager.sendTextMessage"
    private val op = "android.telephony.TelephonyManager.getSimOperator"
    private fun ids(f: com.apkrontgen.core.model.ApkFacts) = Fixtures.findingIds(f)

    @Test
    fun behaviourClassesDecideWhenPresent() {
        val base = Fixtures.load("kalip/abonelik.facts.json")
        assertTrue("CODE_SMS_BY_OPERATOR" in ids(base)) // eski olgu: kaynak listelerinin kesişimi
        // Yeni olguda davranış listesi esas alınır: iki API ayrı sınıflardaysa kural tetiklenmez,
        val apart = base.copy(code = base.code!!.copy(behaviourClasses = listOf(BehaviourClass("x.A", listOf(sms, "java.lang.Runtime.exec")))))
        assertFalse("CODE_SMS_BY_OPERATOR" in ids(apart))
        // kaynak listesi kesilmiş olsa bile aynı sınıftaysa tetiklenir.
        val code = base.code!!.copy(
            apiCalls = base.code!!.apiCalls.map { if (it.value == sms || it.value == op) CodeRef(it.value, listOf("a.B"), 40) else it },
            behaviourClasses = listOf(BehaviourClass("com.ornek.duvarkagidi.Gizli", listOf(op, sms))),
        )
        assertTrue("CODE_SMS_BY_OPERATOR" in ids(base.copy(code = code)))
    }

    @Test
    fun defaultSmsAppNotCounted() {
        val base = Fixtures.load("kalip/abonelik.facts.json")
        val smsApp = base.copy(manifest = base.manifest.copy(components = base.manifest.components +
            Component(ComponentKind.RECEIVER, "com.ornek.duvarkagidi.Sms", exported = true, permission = "android.permission.BROADCAST_SMS")))
        assertFalse("CODE_SMS_BY_OPERATOR" in ids(smsApp))
    }

    @Test
    fun contactsToSmsNeedsSameClass() {
        val base = Fixtures.load("kalip2/sms-solucani.facts.json")
        assertFalse("CODE_CONTACTS_TO_SMS" in ids(base)) // fikstürde rehber erişimi olgusu yok
        val same = base.copy(code = base.code!!.copy(behaviourClasses = listOf(BehaviourClass("com.ornek.sesmesaji.Sms", listOf("provider:contacts", sms)))))
        val r = ReportBuilder.build(same, Fixtures.ruleSet)
        assertTrue("CODE_CONTACTS_TO_SMS" in r.findings.map { it.ruleId })
        assertTrue(r.patterns.any { it.id == "PAT_SMS_WORM" }, "${r.patterns}")
        val apart = base.copy(code = base.code!!.copy(behaviourClasses = listOf(
            BehaviourClass("com.ornek.sesmesaji.Rehber", listOf("provider:contacts", "java.lang.Runtime.exec")),
            BehaviourClass("com.ornek.sesmesaji.Sms", listOf(sms, op)))))
        assertFalse("CODE_CONTACTS_TO_SMS" in ids(apart))
    }

    @Test
    fun realDialerNotCallHijacker() {
        val base = Fixtures.load("kalip2/arama-korsani.facts.json")
        assertTrue("COMP_INCALL_NOT_DIALER" in ids(base))
        val dialer = base.copy(manifest = base.manifest.copy(components = base.manifest.components +
            Component(ComponentKind.ACTIVITY, "com.ornek.krediteklif.Tuslar", exported = true,
                intentFilters = listOf(IntentFilterFacts(actions = listOf("android.intent.action.DIAL"))))))
        assertFalse("COMP_INCALL_NOT_DIALER" in ids(dialer))
    }

    @Test
    fun newMarkersNeverOnCleanDevSets() {
        val markers = setOf("CODE_SMS_BY_OPERATOR", "CODE_ADMIN_LOCK_RESET", "CODE_WEBVIEW_TOUCH", "CODE_ROOT_DEX_LOADER",
            "COMP_INCALL_NOT_DIALER", "CODE_CONTACTS_TO_SMS")
        for (dir in listOf("ayrik/temiz-google", "ayrik/temiz-aosp", "ayrik/temiz-k3", "olcum-sdk", "gercek")) {
            Fixtures.file(dir).listFiles { f -> f.name.endsWith(".facts.json") }!!.forEach { f ->
                val hit = ids(Fixtures.load("$dir/${f.name}")) intersect markers
                assertTrue(hit.isEmpty(), "$dir/${f.name}: $hit")
            }
        }
    }
}
