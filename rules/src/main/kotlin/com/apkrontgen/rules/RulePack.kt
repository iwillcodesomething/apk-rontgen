package com.apkrontgen.rules

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import com.apkrontgen.core.i18n.t

/**
 * V18: imzalı çevrimdışı kural paketi (.arpack). İnternet gerekmez: paket GitHub Releases'tan elle indirilir ve
 * Android'in dosya seçicisiyle içe aktarılır. Uygulama yalnızca kendi içindeki açık anahtarla doğrulanan paketi kabul eder.
 *
 * Biçim: {"payload": base64(JSON Payload), "sig": base64(ECDSA P-256 / SHA-256 imzası, payload baytları üzerinde)}
 */
object RulePack {
    const val FORMAT = 1
    const val EXTENSION = "arpack"

    @Serializable
    data class Payload(
        val format: Int = FORMAT,
        val packVersion: Int,
        val rulesVersion: String,
        val createdAt: String,
        /** Dosya adı → içerik (index.json ve onun andığı tüm dosyalar). */
        val files: Map<String, String>,
    )

    @Serializable
    private data class Envelope(val payload: String, val sig: String)

    class InvalidPack(message: String) : Exception(message)

    private val json = Json { ignoreUnknownKeys = false }

    /** index.json'un andığı tüm dosyaları kaynaktan toplar. */
    fun collect(source: RuleSource): Map<String, String> {
        val idx = RuleJson.parseIndex(source.open("index.json"))
        val names = listOf("index.json") + idx.files + idx.domainLists + listOfNotNull(idx.trackers, idx.scoreModel, idx.libraries)
        return names.distinct().associateWith { source.open(it) }
    }

    fun build(source: RuleSource, packVersion: Int, createdAt: String, key: PrivateKey): String {
        val files = collect(source)
        val idx = RuleJson.parseIndex(files.getValue("index.json"))
        val payload = json.encodeToString(Payload.serializer(), Payload(FORMAT, packVersion, idx.rulesVersion, createdAt, files)).toByteArray()
        val sig = Signature.getInstance("SHA256withECDSA").apply { initSign(key); update(payload) }.sign()
        val b64 = Base64.getEncoder()
        return json.encodeToString(Envelope.serializer(), Envelope(b64.encodeToString(payload), b64.encodeToString(sig)))
    }

    /** Paketi doğrular ve içeriğini döndürür. İmza, biçim ve kural kümesinin yüklenebilirliği denetlenir. */
    fun verify(text: String, publicKey: PublicKey): Payload {
        val env = runCatching { json.decodeFromString(Envelope.serializer(), text) }
            .getOrElse { throw InvalidPack(t("Kural paketi okunamadı.", "Couldn't read the rule pack.")) }
        val dec = Base64.getDecoder()
        val payloadBytes = runCatching { dec.decode(env.payload) }.getOrElse { throw InvalidPack(t("Kural paketi bozuk.", "The rule pack is damaged.")) }
        val sigBytes = runCatching { dec.decode(env.sig) }.getOrElse { throw InvalidPack(t("Kural paketinin imzası bozuk.", "The rule pack's signature is damaged.")) }
        val ok = runCatching {
            Signature.getInstance("SHA256withECDSA").apply { initVerify(publicKey); update(payloadBytes) }.verify(sigBytes)
        }.getOrDefault(false)
        if (!ok) throw InvalidPack(t("Kural paketinin imzası doğrulanamadı; paket değiştirilmiş veya başka bir anahtarla imzalanmış.",
            "The rule pack's signature couldn't be verified; the pack was changed or signed with another key."))
        val p = runCatching { json.decodeFromString(Payload.serializer(), payloadBytes.decodeToString()) }
            .getOrElse { throw InvalidPack(t("Kural paketinin içeriği okunamadı.", "Couldn't read the rule pack's content.")) }
        if (p.format != FORMAT) throw InvalidPack(t("Bu kural paketi biçimi desteklenmiyor.", "This rule pack format isn't supported."))
        runCatching { RuleSet.load(source(p)) }.getOrElse { throw InvalidPack(t("Kural paketi yüklenemedi: ${it.message}", "Couldn't load the rule pack: ${it.message}")) }
        return p
    }

    /** İçe aktarılabilecek en büyük paket. */
    const val MAX_BYTES = 8 * 1024 * 1024

    /**
     * V26: içe aktarma kararı (uygulamadan ayrıldı, testlenebilir). Boyut, imza ve içerik doğrulanır;
     * kullanılan paketten eski veya aynı sürümdeki paket (geri alma saldırısı) reddedilir.
     */
    fun acceptImport(bytes: ByteArray, publicKey: PublicKey, current: Payload?): Payload {
        if (bytes.size > MAX_BYTES) throw InvalidPack(t("Dosya kural paketi için çok büyük.", "The file is too large for a rule pack."))
        val p = verify(bytes.decodeToString(), publicKey)
        if (current != null && p.packVersion <= current.packVersion) throw InvalidPack(
            t("Bu paket (sürüm ${p.packVersion}) kullanılan paketten (sürüm ${current.packVersion}) eski veya aynı.",
                "This pack (version ${p.packVersion}) is older than or the same as the one in use (version ${current.packVersion})."))
        return p
    }

    fun source(p: Payload): RuleSource = RuleSource { name -> p.files[name] ?: error(t("Kural dosyası pakette yok: $name", "Rule file missing from the pack: $name")) }

    fun publicKey(base64Der: String): PublicKey =
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(base64Der.trim())))

    fun privateKey(pem: String): PrivateKey {
        val body = pem.lines().filterNot { it.startsWith("-----") }.joinToString("").trim()
        return KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(Base64.getDecoder().decode(body)))
    }

    /** Paket içeriğinin kısa özeti (raporda ve ayar ekranında gösterilir). */
    fun digest(p: Payload): String = MessageDigest.getInstance("SHA-256")
        .digest(p.files.toSortedMap().entries.joinToString("\n") { it.key + "\n" + it.value }.toByteArray())
        .take(6).joinToString("") { "%02x".format(it) }
}
