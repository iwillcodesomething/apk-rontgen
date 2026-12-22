package com.apkrontgen.core

import com.apkrontgen.core.axml.AxmlParser
import com.apkrontgen.core.axml.AxmlWriter
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertEquals

class AxmlWriterTest {
    private fun manifestBytes(name: String) = ZipFile(TestApks.file(name)).use { z ->
        z.getInputStream(z.getEntry("AndroidManifest.xml")).readBytes()
    }

    /** Ayrıştır → yaz → ayrıştır: aynı ağaç ve aynı çıkarılan bilgiler. */
    @Test
    fun roundTripKeepsTree() {
        for (name in listOf("riskli", "temiz", "tehlikeli")) {
            val doc = AxmlParser.parseDocument(manifestBytes(name))
            val again = AxmlParser.parseDocument(AxmlWriter.write(doc))
            assertEquals(doc.root.toXmlString(), again.root.toXmlString(), name)
            assertEquals(doc.namespaces, again.namespaces, name)
            // İkinci tur bayt bayt aynı olmalı (yazıcı kararlı).
            val b1 = AxmlWriter.write(again)
            val b2 = AxmlWriter.write(AxmlParser.parseDocument(b1))
            assertEquals(b1.toList(), b2.toList(), name)
        }
    }
}
