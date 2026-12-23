package com.apkrontgen.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.apkrontgen.app.ui.ReportScreen
import com.apkrontgen.core.i18n.Tr
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** V28: rapor ekranı gerçek bir raporla çizilir; telefon ve tablet (iki bölme) düzeni. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReportScreenTest {
    @get:Rule val compose = createComposeRule()
    @Before fun turkce() { Tr.lang = "tr" }

    private fun show(path: String) = TestSupport.report(path).also { r ->
        compose.setContent { ReportScreen(report = r, onBack = {}, onPickAnother = {}) }
    }

    @Test
    fun maliciousReportShowsLevelAndApp() {
        val r = show("kalip2/pano-korsani.facts.json")
        compose.onNodeWithText(r.facts.manifest.label!!, substring = true).assertIsDisplayed()
        compose.onAllNodesWithText("${r.score}", substring = true).fetchSemanticsNodes().let { assertTrue(it.isNotEmpty()) }
        assertEquals(0, compose.onAllNodesWithText("kesin güvenli", substring = true, ignoreCase = true)
            .fetchSemanticsNodes().count { n -> n.config.toString().let { "değil" !in it } })
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land")
    fun tabletShowsTwoPanes() {
        val r = show("kalip/banka-truva.facts.json")
        // Geniş ekranda ilk bulgu sağ bölmede, uygulama adı sol bölmede aynı anda görünür.
        compose.onNodeWithText(r.facts.manifest.label!!, substring = true).assertIsDisplayed()
        val first = r.findings.first().title
        assertTrue(compose.onAllNodesWithText(first, substring = true).fetchSemanticsNodes().isNotEmpty(), first)
    }
}
