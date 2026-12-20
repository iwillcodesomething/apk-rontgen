package com.apkrontgen.core.model

import kotlinx.serialization.json.Json

object FactsJson {
    val json = Json {
        prettyPrint = true
        encodeDefaults = false
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun encode(f: ApkFacts): String = json.encodeToString(ApkFacts.serializer(), f)
    fun decode(s: String): ApkFacts = json.decodeFromString(ApkFacts.serializer(), s)
}
