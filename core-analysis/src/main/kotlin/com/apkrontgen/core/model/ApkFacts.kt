package com.apkrontgen.core.model

import kotlinx.serialization.Serializable

/**
 * Bir APK'den çıkarılan saf olgular. Kural motoru yalnızca bunu görür.
 * JSON'a serileştirilir: gerçek APK'leri repoya koymadan "fikstür" olarak test etmeyi sağlar.
 */
@Serializable
data class ApkFacts(
    val schemaVersion: Int,
    val source: SourceInfo,
    val manifest: ManifestFacts,
    val networkSecurity: NetworkSecurityFacts? = null,
    val signing: SigningFacts,
    val archive: ArchiveFacts,
    /** Çıkarım sırasında karşılaşılan, analizi kısıtlayan sorunlar (ör. bozuk manifest). */
    val extractionWarnings: List<String> = emptyList(),
)

@Serializable
data class SourceInfo(
    val fileName: String? = null,
    val sizeBytes: Long,
    val sha256: String,
)

@Serializable
data class ManifestFacts(
    val packageName: String,
    val versionCode: Long? = null,
    val versionName: String? = null,
    val minSdk: Int? = null,
    val targetSdk: Int? = null,
    val label: String? = null,
    val usesPermissions: List<UsesPermission> = emptyList(),
    val declaredPermissions: List<DeclaredPermission> = emptyList(),
    val application: ApplicationFlags = ApplicationFlags(),
    val components: List<Component> = emptyList(),
)

@Serializable
data class UsesPermission(val name: String, val maxSdk: Int? = null)

@Serializable
data class DeclaredPermission(val name: String, val protectionLevel: Int? = null)

@Serializable
data class ApplicationFlags(
    val debuggable: Boolean? = null,
    val allowBackup: Boolean? = null,
    val usesCleartextTraffic: Boolean? = null,
    val networkSecurityConfig: String? = null,
    val testOnly: Boolean? = null,
    val requestLegacyExternalStorage: Boolean? = null,
    val applicationClass: String? = null,
)

@Serializable
enum class ComponentKind { ACTIVITY, ACTIVITY_ALIAS, SERVICE, RECEIVER, PROVIDER }

@Serializable
data class Component(
    val kind: ComponentKind,
    val name: String,
    /** Manifestte açıkça yazılan değer (yoksa null). */
    val exportedAttr: Boolean? = null,
    /** Android kurallarına göre gerçekte dışa açık mı. */
    val exported: Boolean,
    val permission: String? = null,
    val enabled: Boolean? = null,
    val authorities: String? = null,
    val intentFilters: List<IntentFilterFacts> = emptyList(),
)

@Serializable
data class IntentFilterFacts(
    val actions: List<String> = emptyList(),
    val categories: List<String> = emptyList(),
    val schemes: List<String> = emptyList(),
    val hosts: List<String> = emptyList(),
    val mimeTypes: List<String> = emptyList(),
)

@Serializable
data class NetworkSecurityFacts(
    /** Manifestin işaret ettiği dosya (zip içi yol). */
    val path: String? = null,
    val baseCleartextPermitted: Boolean? = null,
    val cleartextDomains: List<String> = emptyList(),
    val trustsUserCertificates: Boolean = false,
    val debugOverridesPresent: Boolean = false,
)

@Serializable
data class SigningFacts(
    /** apksig doğrulaması başarılı mı. */
    val verified: Boolean,
    /** Doğrulanan şemalar: 1, 2, 3, 31, 4. */
    val schemes: List<Int> = emptyList(),
    val certificates: List<CertificateFacts> = emptyList(),
    val errors: List<String> = emptyList(),
)

@Serializable
data class CertificateFacts(
    val subject: String,
    val issuer: String,
    val sha256: String,
    val notBefore: String,
    val notAfter: String,
    val signatureAlgorithm: String,
    val publicKeyAlgorithm: String,
    val publicKeyBits: Int? = null,
)

@Serializable
data class ArchiveFacts(
    val entryCount: Int,
    val dexFiles: List<String> = emptyList(),
    val nativeLibraries: List<String> = emptyList(),
    /** APK içine gömülü başka APK/JAR/DEX dosyaları (assets içinde vb.). */
    val embeddedPackages: List<String> = emptyList(),
)
