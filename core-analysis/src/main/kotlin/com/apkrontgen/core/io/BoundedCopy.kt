package com.apkrontgen.core.io

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

/** V26: sınırlı kopyalama. Dışarıdan gelen dosya, belirlenen boyutu aşınca okumayı durdurur (bellek ve disk koruması). */
object BoundedCopy {
    class TooLargeException(val limit: Long) : RuntimeException("Sınır aşıldı: $limit bayt")

    /** [input]'u [out]'a kopyalar; [maxBytes]'ı aşarsa [TooLargeException]. Kopyalanan bayt sayısını döndürür. */
    fun copy(input: InputStream, out: OutputStream, maxBytes: Long, bufferSize: Int = 256 * 1024): Long {
        require(maxBytes >= 0)
        val buf = ByteArray(bufferSize)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > maxBytes) throw TooLargeException(maxBytes)
            out.write(buf, 0, n)
        }
        return total
    }

    /** Tamamını belleğe okur; [maxBytes]'ı aşarsa [TooLargeException]. */
    fun readAll(input: InputStream, maxBytes: Long): ByteArray =
        ByteArrayOutputStream().also { copy(input, it, maxBytes, 64 * 1024) }.toByteArray()
}
