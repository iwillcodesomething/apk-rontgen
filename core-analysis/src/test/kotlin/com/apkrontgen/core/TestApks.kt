package com.apkrontgen.core

import java.io.File

object TestApks {
    fun file(name: String): File {
        val url = TestApks::class.java.classLoader.getResource("apks/$name.apk") ?: error("Test APK yok: $name")
        return File(url.toURI())
    }

    val fixturesDir: File get() = File(System.getProperty("fixtures.dir") ?: "../fixtures")
}
