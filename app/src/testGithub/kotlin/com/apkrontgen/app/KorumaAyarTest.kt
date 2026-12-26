package com.apkrontgen.app

import com.apkrontgen.app.guard.Koruma
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** V28 (GitHub sürümü): koruma ayarlarının saklanma biçimi; bozuk kayıt varsayılana dönmez, yok sayılır. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class KorumaAyarTest {
    @Test
    fun roundTripAndDefaults() {
        val a = Koruma.Ayar(internet = false, izinler = true, arkaPlan = false, askida = true)
        assertEquals(a, Koruma.Ayar.of(a.json()))
        assertEquals(Koruma.Ayar(), Koruma.Ayar.of("{}"))
        assertNull(Koruma.Ayar.of("{bozuk"))
        assertNull(Koruma.Ayar.of(null))
    }
}
