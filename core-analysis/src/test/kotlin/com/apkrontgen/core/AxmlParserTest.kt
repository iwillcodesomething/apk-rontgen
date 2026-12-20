package com.apkrontgen.core

import com.apkrontgen.core.axml.AxmlParser
import com.apkrontgen.core.io.MalformedDataException
import java.util.zip.ZipFile
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AxmlParserTest {
    private fun manifestBytes(name: String) = ZipFile(TestApks.file(name)).use { z ->
        z.getInputStream(z.getEntry("AndroidManifest.xml")).readBytes()
    }

    @Test
    fun parsesRoot() {
        val root = AxmlParser.parse(manifestBytes("temiz"))
        assertEquals("manifest", root.name)
        assertEquals("com.example.temiz", root.plainAttr("package")?.valueString())
    }

    @Test
    fun garbageIsRejectedCleanly() {
        assertFailsWith<MalformedDataException> { AxmlParser.parse(ByteArray(4)) }
        assertFailsWith<MalformedDataException> { AxmlParser.parse(ByteArray(64) { 0x7F }) }
    }

    @Test
    fun fuzzedManifestNeverThrowsUnexpectedError() {
        val original = manifestBytes("riskli")
        val rnd = Random(42)
        repeat(500) {
            val b = original.copyOf()
            repeat(1 + rnd.nextInt(8)) { b[rnd.nextInt(b.size)] = rnd.nextInt(256).toByte() }
            val e = runCatching { AxmlParser.parse(b) }.exceptionOrNull()
            if (e != null && e !is MalformedDataException) throw AssertionError("Bozuk girdide beklenmeyen hata: $e", e)
        }
    }
}
