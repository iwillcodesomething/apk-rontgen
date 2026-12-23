package com.apkrontgen.core

import com.apkrontgen.core.dex.StringClassifier
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StringClassifierTest {
    @Test
    fun bankPackageNamesAreNotable() {
        assertTrue(StringClassifier.isNotable("com.garanti.cepsubesi"))
        assertTrue(StringClassifier.isNotable("com.akbank.android.apps.akbank_direkt"))
        assertTrue(StringClassifier.isNotable("io.metamask"))
        assertFalse(StringClassifier.isNotable("com.example.notes"))
        assertFalse(StringClassifier.isNotable("Garanti BBVA"))
    }

    @Test
    fun cryptoAddressesAndSeedKeywordsAreNotable() {
        // Belgelerde geçen örnek adresler (gerçek kişilere ait değil).
        assertTrue(StringClassifier.isNotable("bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq"))
        assertTrue(StringClassifier.isNotable("0x0000000000000000000000000000000000000000".replace("00", "ab")))
        assertTrue(StringClassifier.isNotable("Please enter your recovery phrase"))
        assertTrue(!StringClassifier.isNotable("0x1234"))
        assertTrue(!StringClassifier.isNotable("hello world"))
    }
}
