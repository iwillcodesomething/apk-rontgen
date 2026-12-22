package com.apkrontgen.core.signing

import com.android.apksig.ApkVerifier
import com.apkrontgen.core.model.CertificateFacts
import com.apkrontgen.core.model.SigningFacts
import java.io.File
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.ECPublicKey
import java.security.interfaces.RSAPublicKey
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.zip.ZipFile
import com.apkrontgen.core.i18n.t

/** apksig (Apache-2.0) ile imza doğrulama ve sertifika bilgisi. */
object SigningExtractor {

    fun extract(apk: File, minSdk: Int?): SigningFacts {
        val result = runCatching {
            ApkVerifier.Builder(apk)
                .setMinCheckedPlatformVersion((minSdk ?: 1).coerceIn(1, 36))
                .build()
                .verify()
        }
        val r = result.getOrNull()
            ?: return SigningFacts(
                verified = false,
                certificates = v1Fallback(apk),
                errors = listOf(t("İmza okunamadı: ${result.exceptionOrNull()?.message ?: "bilinmeyen hata"}", "Couldn't read the signature: ${result.exceptionOrNull()?.message ?: "unknown error"}")),
            )

        val schemes = buildList {
            if (r.isVerifiedUsingV1Scheme) add(1)
            if (r.isVerifiedUsingV2Scheme) add(2)
            if (r.isVerifiedUsingV3Scheme) add(3)
            if (r.isVerifiedUsingV31Scheme) add(31)
            if (r.isVerifiedUsingV4Scheme) add(4)
        }
        val certs: List<X509Certificate> = r.signerCertificates?.takeIf { it.isNotEmpty() }
            ?: r.v3SchemeSigners.flatMap { it.certs }.ifEmpty { null }
            ?: r.v2SchemeSigners.flatMap { it.certs }.ifEmpty { null }
            ?: r.v1SchemeSigners.mapNotNull { it.certificate }
        val errors = (r.errors + r.v1SchemeSigners.flatMap { it.errors } + r.v2SchemeSigners.flatMap { it.errors } +
            r.v3SchemeSigners.flatMap { it.errors }).map { it.toString() }.distinct().take(20)

        val certFacts = certs.distinctBy { it.encoded.contentHashCode() }.map(::toFacts)
        return SigningFacts(
            verified = r.isVerified,
            schemes = schemes,
            certificates = certFacts.ifEmpty { v1Fallback(apk) },
            errors = errors,
        )
    }

    /** apksig sertifika veremezse META-INF altındaki RSA/DSA/EC dosyası içindeki PKCS#7'den okumayı dene. */
    private fun v1Fallback(apk: File): List<CertificateFacts> = runCatching {
        ZipFile(apk).use { zip ->
            val entry = zip.entries().asSequence().firstOrNull {
                val n = it.name.uppercase()
                n.startsWith("META-INF/") && (n.endsWith(".RSA") || n.endsWith(".DSA") || n.endsWith(".EC"))
            } ?: return@use emptyList()
            zip.getInputStream(entry).use { input ->
                CertificateFactory.getInstance("X.509").generateCertificates(input)
                    .filterIsInstance<X509Certificate>().map(::toFacts)
            }
        }
    }.getOrDefault(emptyList())

    private val dateFmt = DateTimeFormatter.ISO_LOCAL_DATE.withZone(ZoneOffset.UTC)

    fun toFacts(c: X509Certificate): CertificateFacts {
        val key = c.publicKey
        val bits = when (key) {
            is RSAPublicKey -> key.modulus.bitLength()
            is ECPublicKey -> key.params.order.bitLength()
            else -> null
        }
        return CertificateFacts(
            subject = c.subjectX500Principal.getName("RFC2253"),
            issuer = c.issuerX500Principal.getName("RFC2253"),
            sha256 = MessageDigest.getInstance("SHA-256").digest(c.encoded).joinToString("") { "%02x".format(it) },
            notBefore = dateFmt.format(c.notBefore.toInstant()),
            notAfter = dateFmt.format(c.notAfter.toInstant()),
            signatureAlgorithm = c.sigAlgName,
            publicKeyAlgorithm = key.algorithm,
            publicKeyBits = bits,
        )
    }

    private val ApkVerifier.Result.V2SchemeSignerInfo.certs get() = certificates.orEmpty()
    private val ApkVerifier.Result.V3SchemeSignerInfo.certs get() = certificates.orEmpty()
}
