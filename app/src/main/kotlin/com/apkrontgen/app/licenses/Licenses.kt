package com.apkrontgen.app.licenses

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class LicenseEntry(
    val name: String,
    val artifact: String,
    val license: String,
    val url: String,
    val note: String? = null,
)

@Serializable
private data class LicenseFile(val components: List<LicenseEntry>)

object Licenses {
    private val json = Json { ignoreUnknownKeys = true }

    fun load(context: Context): List<LicenseEntry> =
        context.assets.open("licenses.json").bufferedReader().use {
            json.decodeFromString(LicenseFile.serializer(), it.readText()).components
        }
}
