package com.apkrontgen.app.safecopy

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.apkrontgen.cleaner.SigningKey
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.Calendar
import javax.security.auth.x500.X500Principal

/**
 * Temizlenmiş kopyaları imzalayan yerel anahtar. Android Keystore'da cihazda üretilir;
 * özel anahtar cihazdan çıkarılamaz ve hiçbir yere gönderilmez. Her cihazın anahtarı farklıdır.
 */
object LocalSigner {
    private const val ALIAS = "apkrontgen-yerel-imza"

    fun key(): SigningKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!ks.containsAlias(ALIAS)) generate()
        val entry = ks.getEntry(ALIAS, null) as KeyStore.PrivateKeyEntry
        return SigningKey(entry.privateKey as PrivateKey, listOf(entry.certificate as X509Certificate))
    }

    private fun generate() {
        val start = Calendar.getInstance()
        val end = Calendar.getInstance().apply { add(Calendar.YEAR, 30) }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
            .setKeySize(2048)
            .setDigests(KeyProperties.DIGEST_SHA1, KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA512)
            .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
            .setCertificateSubject(X500Principal("CN=APK Rontgen yerel imza (temizlenmis kopya)"))
            .setCertificateSerialNumber(BigInteger.valueOf(System.currentTimeMillis()))
            .setCertificateNotBefore(start.time)
            .setCertificateNotAfter(end.time)
            .build()
        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore").apply { initialize(spec) }.generateKeyPair()
    }
}
