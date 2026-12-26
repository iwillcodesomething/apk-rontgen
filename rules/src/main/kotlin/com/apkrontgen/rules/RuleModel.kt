package com.apkrontgen.rules

import com.apkrontgen.core.i18n.Tr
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
    /** V9: İngilizce metinler (yoksa Türkçe gösterilir). */
    val en: RuleText? = null,
    /** V12: true ise bilinen kütüphanelerden (kutuphaneler.json) gelen kanıt bu kuralda sayılmaz. */
    val libraryAware: Boolean = false,
    /** V22: bu koşul sağlanırsa kural tetiklenmez (ör. varsayılan SMS uygulaması rolüne uygun uygulamada SMS izni). */
    val unless: Condition? = null,
    /** V32: kuralın eklendiği kural sürümü (ör. "0.14.0"). Eski sürümle dışa aktarılmış ölçüm dosyasında bu bulgu yoktur. */
    val since: String? = null,
) {
    val localTitle: String get() = if (Tr.isEnglish) en?.title ?: title else title
    val localDescription: String get() = if (Tr.isEnglish) en?.description ?: description else description
    val localAdvice: String get() = if (Tr.isEnglish) en?.advice ?: advice else advice
}

@Serializable
data class RuleText(val title: String, val description: String, val advice: String)

@Serializable
enum class EvidenceType { PERMISSION, MANIFEST, SIGNATURE, COMPONENT, NETWORK_CONFIG, API, STRING, URL, TRACKER }

@Serializable
enum class Category(private val tr: String, private val en: String) {
    PRIVACY("Kişisel veriler", "Personal data"),
    CONTROL("Cihaz kontrolü", "Device control"),
    INSTALL("Uygulama kurma", "Installing apps"),
    NETWORK("Ağ güvenliği", "Network security"),
    INTEGRITY("Kimlik ve bütünlük", "Identity and integrity"),
    EXPOSURE("Dışa açık bileşenler", "Exposed components"),
    TRACKING("Takip ve reklam", "Tracking and ads"),
    BLIND_SPOT("Statik analiz kör noktası", "Static analysis blind spot"),
    ;

    val label: String get() = Tr.t(tr, en)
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

    /** Cihaz yöneticisi: mode = "legacy" (kişisel alanda yönetici; yetki istiyor ya da iş profili kurulumu değil)
     *  veya "managed_profile" (yalnızca kendi kurduğu iş profilini yöneten, yetki istemeyen yönetici). */
    @Serializable @SerialName("device_admin")
    data class DeviceAdmin(val mode: String) : Condition()

    /** İzinsiz dışa açık bileşenler (başlatıcı ekran hariç). */
    @Serializable @SerialName("exported_unprotected")
    data class ExportedUnprotected(val kinds: List<String>) : Condition()

    /** targetSdk aralıkta mı (min dahil, max hariç). */
    @Serializable @SerialName("target_sdk_range")
    data class TargetSdkRange(val min: Int = 0, val max: Int) : Condition()

    /** Kodda izlenen API'lerden en az birine çağrı. "*" ile biten değerler önek olarak eşleşir.
     *  excludeSources: bu öneklerle başlayan sınıflardan gelen çağrılar sayılmaz (bilinen kütüphaneler). */
    @Serializable @SerialName("api_any")
    data class ApiAny(val apis: List<String>, val excludeSources: List<String> = emptyList()) : Condition()

    /** Dikkat çekici string sabitlerinden biri (tam eşleşme) veya düzenli ifade. */
    @Serializable @SerialName("string_any")
    data class StringAny(val values: List<String> = emptyList(), val regex: String? = null, val minCount: Int = 1,
        /** V30: yalnızca sağlaması doğrulanmış kripto adresleri (biçim tek başına yetmez). */
        val cryptoAddress: Boolean = false) : Condition()

    /** Aynı sınıfta hem dikkat çekici string (values/regex) kullanılıyor hem de apis'teki bir API çağrılıyorsa.
     *  Ör. "/system/xbin/su" stringi + File.exists veya Runtime.exec: gerçek kullanım kanıtı. Yalnızca stringin varlığı yetmez. */
    @Serializable @SerialName("string_with_api")
    data class StringWithApi(val values: List<String> = emptyList(), val regex: String? = null, val apis: List<String>) : Condition()

    /** Kodda/kaynaklarda geçen adreslerden düzenli ifadeye uyanlar. */
    @Serializable @SerialName("url_match")
    data class UrlMatch(val regex: String, val excludeRegex: String? = null, val max: Int = 10, val ignoreSources: List<String> = emptyList()) : Condition()

    /** Adreslerin alan adı, bir alan adı listesinde (rules/data/domains) geçiyor mu. */
    @Serializable @SerialName("domain_list")
    data class DomainList(val list: String) : Condition()

    /** Uygulamanın kendi metot adlarından düzenli ifadeye uyanlar. */
    @Serializable @SerialName("app_method")
    data class AppMethod(val regex: String) : Condition()

    /** Yerel kütüphane (.so) adları; regex yoksa herhangi biri. */
    @Serializable @SerialName("native_libs")
    data class NativeLibs(val regex: String? = null) : Condition()

    /** Tanımlı sınıfların paketlerinden biri bu öneklerden biriyle başlıyor mu. */
    @Serializable @SerialName("package_any")
    data class PackageAny(val prefixes: List<String>) : Condition()

    /** Aşırı karartma: sınıf sayısı ≥ minClasses ve kısa adlı sınıf oranı ≥ minShortRatio. */
    @Serializable @SerialName("obfuscation")
    data class Obfuscation(val minClasses: Int, val minShortRatio: Double) : Condition()

    /** Belirtilen kategorilerdeki takipçiler (rules/data/rules/trackers). */
    @Serializable @SerialName("tracker_category")
    data class TrackerCategory(val categories: List<String>) : Condition()

    /** En az [min] farklı takipçi. */
    @Serializable @SerialName("tracker_count")
    data class TrackerCount(val min: Int) : Condition()

    /** Listelenen izinlerin hiçbiri istenmiyorsa (ör. INTERNET izni olmayan yerel VPN). */
    @Serializable @SerialName("permission_none")
    data class PermissionNone(val permissions: List<String>) : Condition()

    /** Tüm alt koşullar sağlanırsa; kanıtlar birleşir. */
    @Serializable @SerialName("all_of")
    data class AllOf(val conditions: List<Condition>) : Condition()

    /** Alt koşullardan en az biri sağlanırsa; sağlananların kanıtları birleşir. */
    @Serializable @SerialName("any_of")
    data class AnyOf(val conditions: List<Condition>) : Condition()

    /**
     * V31: listedeki davranış öğelerinin hepsi aynı sınıfta (iç sınıflar dahil) görülüyorsa ("aynı kod yolunda").
     * Öğeler: tam API adı, "provider:contacts", "string:su-binary".
     */
    @Serializable @SerialName("same_class")
    data class SameClass(val items: List<String>) : Condition()

    /** V31: belirtilen türdeki bir bileşen, listedeki intent eylemlerinden birini karşılıyorsa. */
    @Serializable @SerialName("intent_action")
    data class IntentAction(val actions: List<String>, val kinds: List<String> = listOf("ACTIVITY")) : Condition()

    /** APK içinde gömülü başka APK/DEX/JAR var mı. */
    @Serializable @SerialName("embedded_packages")
    data object EmbeddedPackages : Condition()
}
