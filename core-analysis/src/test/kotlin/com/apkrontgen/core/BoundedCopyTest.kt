package com.apkrontgen.core

import com.apkrontgen.core.io.BoundedCopy
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BoundedCopyTest {
    @Test
    fun copiesUpToLimit() {
        val data = ByteArray(1000) { it.toByte() }
        val out = ByteArrayOutputStream()
        assertEquals(1000, BoundedCopy.copy(ByteArrayInputStream(data), out, 1000, bufferSize = 7))
        assertContentEquals(data, out.toByteArray())
        assertContentEquals(data, BoundedCopy.readAll(ByteArrayInputStream(data), 1000))
    }

    @Test
    fun stopsReadingEndlessStream() {
        // Sonsuz akış: sınır aşılınca durmalı, belleği doldurmamalı.
        val endless = object : InputStream() { override fun read() = 1; override fun read(b: ByteArray, off: Int, len: Int) = len.also { b.fill(1, off, off + len) } }
        val e = assertFailsWith<BoundedCopy.TooLargeException> { BoundedCopy.readAll(endless, 1_000_000) }
        assertEquals(1_000_000, e.limit)
    }

    @Test
    fun emptyAndZeroLimit() {
        assertEquals(0, BoundedCopy.readAll(ByteArrayInputStream(ByteArray(0)), 0).size)
        assertFailsWith<BoundedCopy.TooLargeException> { BoundedCopy.readAll(ByteArrayInputStream(ByteArray(1)), 0) }
    }
}
