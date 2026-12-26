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
        assertTrue(StringClassifier.isNotable("0x52908400098527886E0F7030069857D2E4169EE7"))
        assertTrue(StringClassifier.isNotable("Please enter your recovery phrase"))
        assertTrue(!StringClassifier.isNotable("0x1234"))
        assertTrue(!StringClassifier.isNotable("hello world"))
    }

    /** V30: biçim tek başına yetmez; sağlaması tutmayan özetler ve sözcükler adres sayılmaz (ayrık kümede yanlış alarm). */
    @Test
    fun cryptoAddressNeedsValidChecksum() {
        // Belgelerde geçen bilinen örnek adresler.
        listOf("1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNa", "3J98t1WpEZ73CNmQviecrnyiWrnqRhWNLy",
            "bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdq", "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh",
            "0x52908400098527886E0F7030069857D2E4169EE7").forEach { assertTrue(StringClassifier.isCryptoAddress(it), it) }
        // Google uygulamalarında adres sanılan dizgiler.
        listOf("347835753abee7989f767d3ba5a5a2dd", "16468bbf12b55e73ecd55914a281f359", "ThirdPartyDeviceManagementRequired",
            "1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNb", "bc1qar0srrr7xfkvy5l643lydnw9re59gtzzwf5mdp",
            "0x0000000000000000000000000000000000000000", "0xabababababababababababababababababababab")
            .forEach { assertTrue(!StringClassifier.isCryptoAddress(it), it) }
    }
}
