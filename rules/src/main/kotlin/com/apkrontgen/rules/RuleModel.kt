package com.apkrontgen.rules

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Bir kural dosyası (rules/data/rules altındaki JSON). */
@Serializable
data class RuleFile(
    val schemaVersion: Int,
    val rules: List<Rule>,
)

/**
 * Tek bir kural. Metinler sade Türkçe, teknik olmayan kullanıcı için:
 *  - title: "neyi yapabilir" (kısa)
 *  - description: "neden riskli"
 *  - advice: "ne yapmalısın"
 */
@Serializable
data class Rule(
    val id: String,
    val title: String,
    val description: String,
    val advice: String,
    /** Ham ağırlık (0–100). Puanlama modeli V4'te; V1'de önem seviyesi buradan türetilir. */
    val weight: Int,
    val evidenceType: EvidenceType,
    val category: Category,
    val condition: Condition,
)

@Serializable
enum class EvidenceType { PERMISSION, MANIFEST, SIGNATURE, COMPONENT, NETWORK_CONFIG, API, STRING, URL, TRACKER }

@Serializable
enum class Category(val label: String) {
    PRIVACY("Kişisel veriler"),
    CONTROL("Cihaz kontrolü"),
    INSTALL("Uygulama kurma"),
    NETWORK("Ağ güvenliği"),
    INTEGRITY("Kimlik ve bütünlük"),
    EXPOSURE("Dışa açık bileşenler"),
    TRACKING("Takip ve reklam"),
    BLIND_SPOT("Statik analiz kör noktası"),
}

/** Kural koşulları. JSON'da "type" alanı ile ayırt edilir. */
@Serializable
sealed class Condition {
    /** Listedeki izinlerden en az biri istenmişse. */
    @Serializable @SerialName("permission_any")
    data class PermissionAny(val permissions: List<String>) : Condition()

    /** Uygulama bayrağı: debuggable, allowBackup, testOnly, requestLegacyExternalStorage. */
    @Serializable @SerialName("manifest_flag")
    data class ManifestFlag(val flag: String, val equals: Boolean = true) : Condition()

    /** Şifresiz (http) trafiğe izin veriliyor mu (manifest + ağ güvenliği yapılandırması + targetSdk varsayılanı). */
    @Serializable @SerialName("cleartext_allowed")
    data object CleartextAllowed : Condition()

    /** Ağ güvenliği yapılandırması kullanıcı sertifikalarına güveniyor mu. */
    @Serializable @SerialName("nsc_trusts_user_certs")
    data object NscTrustsUserCerts : Condition()

    /** İmza denetimi: debug_cert, public_test_key, v1_only, not_verified, no_certificate, weak_key. */
    @Serializable @SerialName("signature")
    data class Signature(val check: String) : Condition()

    /** Belirli bir izinle korunan bileşen (ör. BIND_ACCESSIBILITY_SERVICE ile korunan servis = erişilebilirlik servisi). */
    @Serializable @SerialName("component_with_permission")
    data class ComponentWithPermission(val kinds: List<String>, val permission: String) : Condition()

    /** İzinsiz dışa açık bileşenler (başlatıcı ekran hariç). */
    @Serializable @SerialName("exported_unprotected")
    data class ExportedUnprotected(val kinds: List<String>) : Condition()

    /** targetSdk aralıkta mı (min dahil, max hariç). */
    @Serializable @SerialName("target_sdk_range")
    data class TargetSdkRange(val min: Int = 0, val max: Int) : Condition()

    /** APK içinde gömülü başka APK/DEX/JAR var mı. */
    @Serializable @SerialName("embedded_packages")
    data object EmbeddedPackages : Condition()
}
