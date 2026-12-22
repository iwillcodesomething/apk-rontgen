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
}
