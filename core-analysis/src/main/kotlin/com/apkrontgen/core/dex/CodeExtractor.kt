package com.apkrontgen.core.dex

import com.apkrontgen.core.model.BehaviourClass
import com.apkrontgen.core.model.CodeFacts
import com.apkrontgen.core.model.CodeRef
import com.apkrontgen.core.i18n.t

/**
 * Birden çok DEX dosyasını tarayıp [CodeFacts] üretir.
 * Fikstürleri küçük tutmak için yalnızca izlenen API'ler, adresler ve dikkat çekici stringler saklanır;
 * izleme listesi genişlerse gerçek APK'den fikstür yeniden çıkarılmalıdır.
 */
class CodeExtractor {
    private val apiCalls = LinkedHashMap<String, Sources>()
    private val urls = LinkedHashMap<String, Sources>()
    private val notable = LinkedHashMap<String, Sources>()
    private val appMethods = LinkedHashSet<String>()
    private val behaviour = LinkedHashMap<String, LinkedHashSet<String>>()
    private val packages = HashMap<String, Int>()
    private val errors = mutableListOf<String>()
    private var dexCount = 0
    private var classCount = 0
    private var shortNamed = 0

    private class Sources {
        val list = LinkedHashSet<String>()
        var count = 0
        fun add(s: String) {
            count++
            if (list.size < MAX_SOURCES) list += s
        }
    }

    fun addDex(name: String, bytes: ByteArray) {
        val dex = runCatching { DexFile.parse(bytes) }.getOrElse { errors += "$name: ${it.message}"; return }
        dexCount++
        val methodCache = HashMap<Int, DexFile.MethodRef?>()
        fun method(i: Int) = methodCache.getOrPut(i) { dex.methodRef(i) }
        runCatching {
            dex.forEachClass { cls ->
                classCount++
                val pkg = cls.name.substringBeforeLast('.', "")
                packages[pkg] = (packages[pkg] ?: 0) + 1
                val simple = cls.name.substringAfterLast('.').substringBefore('$')
                if (simple.length <= 2) shortNamed++
                val outer = cls.name.substringBefore('$')

                for (mi in cls.invokedMethods) {
                    val m = method(mi) ?: continue
                    if (isWatchedApi(m.className) || "${m.className}.${m.name}" in WATCHED_METHODS) apiCalls.getOrPut("${m.className}.${m.name}") { Sources() }.add(outer)
                }
                for (si in cls.stringIds) {
                    val s = dex.string(si) ?: continue
                    if (s.length > 2048) continue
                    StringClassifier.urls(s).forEach { u -> urls.getOrPut(u) { Sources() }.add(outer) }
                    if (StringClassifier.isNotable(s)) notable.getOrPut(s) { Sources() }.add(outer)
                }
                if (!isFramework(cls.name)) collectBehaviour(dex, cls, outer, ::method)
                if (!isFramework(cls.name)) for (mi in cls.definedMethods) {
                    val m = method(mi) ?: continue
                    if (appMethods.size < MAX_APP_METHODS && INTERESTING_METHOD.containsMatchIn(m.name)) {
                        appMethods += "${m.className}.${m.name}"
                    }
                }
            }
        }.onFailure { errors += t("$name: tarama yarıda kaldı (${it.message})", "$name: scan stopped partway (${it.message})") }
    }

    /** V31: sınıf düzeyinde birlikte görülen davranış öğeleri (bkz. [BehaviourClass]). */
    private fun collectBehaviour(dex: DexFile, cls: DexFile.ClassCode, outer: String, method: (Int) -> DexFile.MethodRef?) {
        val items = LinkedHashSet<String>()
        for (mi in cls.invokedMethods) {
            val m = method(mi) ?: continue
            val full = "${m.className}.${m.name}"
            if (full in BEHAVIOUR_APIS) items += full
        }
        if (cls.staticFieldIds.any { dex.fieldClass(it)?.startsWith("android.provider.ContactsContract") == true }) items += PROVIDER_CONTACTS
        for (si in cls.stringIds) {
            val s = dex.string(si) ?: continue
            if (s.startsWith("content://com.android.contacts")) items += PROVIDER_CONTACTS
            if (SU_BINARY.matches(s)) items += STRING_SU
        }
        if (items.isEmpty()) return
        val set = behaviour[outer] ?: if (behaviour.size < MAX_BEHAVIOUR_CLASSES) LinkedHashSet<String>().also { behaviour[outer] = it } else return
        set += items
    }

    /** resources.arsc gibi kod dışı kaynaklardaki adresler. */
    fun addResourceStrings(source: String, strings: Sequence<String>) {
        for (s in strings) {
            if (s.length > 2048) continue
            StringClassifier.urls(s).forEach { u -> urls.getOrPut(u) { Sources() }.add(source) }
        }
    }

    fun build(): CodeFacts = CodeFacts(
        dexFiles = dexCount,
        classCount = classCount,
        packages = packages.entries.sortedByDescending { it.value }.take(MAX_PACKAGES)
            .associate { it.key to it.value }.toSortedMap(),
        apiCalls = apiCalls.toRefs(MAX_API),
        appMethods = appMethods.sorted(),
        urls = urls.toRefs(MAX_URLS),
        notableStrings = notable.toRefs(MAX_NOTABLE),
        shortNamedClasses = shortNamed,
        scanErrors = errors.take(20),
        behaviourClasses = behaviour.entries
            .filter { (_, v) -> v.size >= 2 }
            .map { (k, v) -> BehaviourClass(k, v.sorted()) }.sortedBy { it.name },
    )

    private fun Map<String, Sources>.toRefs(max: Int) = entries.take(max)
        .map { CodeRef(it.key, it.value.list.sorted(), it.value.count) }
        .sortedBy { it.value }

    companion object {
        private const val MAX_SOURCES = 5
        private const val MAX_BEHAVIOUR_CLASSES = 20_000
        const val PROVIDER_CONTACTS = "provider:contacts"
        const val STRING_SU = "string:su-binary"
        const val SET_COMPONENT = "android.content.pm.PackageManager.setComponentEnabledSetting"
        val SU_BINARY = Regex("/(system/(x)?bin|sbin|system/sbin|vendor/bin|su/bin|data/local(/xbin|/bin)?)/su")

        /** "Aynı kod yolunda" kurallarında kullanılan API'ler (tam ad). */
        val BEHAVIOUR_APIS = setOf(
            "android.telephony.SmsManager.sendTextMessage", "android.telephony.SmsManager.sendMultipartTextMessage",
            "android.telephony.TelephonyManager.getSimOperator", "android.telephony.TelephonyManager.getNetworkOperator",
            "android.app.admin.DevicePolicyManager.lockNow", "android.app.admin.DevicePolicyManager.resetPassword",
            "android.app.admin.DevicePolicyManager.wipeData",
            "android.view.MotionEvent.obtain", "android.webkit.WebView.dispatchTouchEvent", "android.webkit.WebView.loadUrl",
            "android.webkit.WebView.addJavascriptInterface",
            "java.lang.Runtime.exec", "dalvik.system.DexClassLoader.<init>", "dalvik.system.InMemoryDexClassLoader.<init>",
            SET_COMPONENT, "android.media.MediaRecorder.start", "android.media.AudioRecord.startRecording",
            "android.telecom.TelecomManager.placeCall",
        )
        private const val MAX_API = 3000
        private const val MAX_URLS = 2000
        private const val MAX_NOTABLE = 500
        private const val MAX_APP_METHODS = 400
        private const val MAX_PACKAGES = 5000

        private val INTERESTING_METHOD =
            Regex("(?i)install|apk|upgrade|selfupdate|download|exec|root|inject|hook|payload|loaddex|decrypt|ondisablerequested")

        private val FRAMEWORK = listOf(
            "android.", "java.", "javax.", "dalvik.", "kotlin.", "kotlinx.", "androidx.",
            "org.json.", "org.xml.", "org.w3c.", "sun.", "libcore.",
        )

        fun isFramework(cls: String) = FRAMEWORK.any { cls.startsWith(it) }

        /** İzlenen API önekleri (sınıf adı). */
        private val WATCHED = listOf(
            "android.content.pm.", "android.webkit.", "dalvik.system.", "java.lang.Runtime", "java.lang.ProcessBuilder",
            "java.lang.System", "java.lang.reflect.Method", "android.telephony.", "android.app.admin.",
            "android.accessibilityservice.", "android.view.accessibility.", "android.app.DownloadManager", "android.provider.",
            "android.location.", "android.media.MediaRecorder", "android.media.AudioRecord", "android.media.projection.",
            "android.hardware.camera2.", "android.hardware.Camera", "java.net.", "javax.net.ssl.", "javax.crypto.",
            "android.app.usage.", "android.service.notification.", "android.net.wifi.", "android.bluetooth.",
            "android.content.Intent", "android.content.ClipboardManager", "android.app.ActivityManager",
            "androidx.core.content.FileProvider", "androidx.core.content.pm.", "okhttp3.",
            "com.google.android.gms.ads.identifier.", "com.android.installreferrer.", "android.os.Build", "android.os.Debug",
            // V25: NFC kart okuma/aktarma, arama yönetimi, metin tanıma (OCR).
            "android.nfc.", "android.telecom.", "com.google.mlkit.vision.text.", "com.google.android.gms.vision.text.",
        )

        /** Tam sınıf adıyla izlenenler (önek eşleşmesi çok geniş olacağı için). */
        private val WATCHED_EXACT = setOf("java.io.File")

        /** V27: sınıfın tamamı çok geniş olduğu için yalnızca bu yöntemler izlenir (sahte dokunma üretimi). */
        private val WATCHED_METHODS = setOf(
            "android.view.MotionEvent.obtain", "android.view.View.dispatchTouchEvent", "android.view.ViewGroup.dispatchTouchEvent",
            "android.app.Instrumentation.sendPointerSync",
        )

        fun isWatchedApi(cls: String) = cls in WATCHED_EXACT || WATCHED.any { cls.startsWith(it) }
    }
}

/** String sabitlerinden adres ve dikkat çekici değer çıkarımı. */
object StringClassifier {
    private val URL = Regex("""(?i)\b(?:https?|wss?|ftp|rtmp|rtsp)://[^\s"'<>\\^`{|}]{3,}""")
    private val IP_PORT =
        Regex("""\b(?:(?:25[0-5]|2[0-4]\d|1?\d?\d)\.){3}(?:25[0-5]|2[0-4]\d|1?\d?\d)(?::\d{2,5})?(?:/[^\s"'<>]*)?""")

    /** Adres sayılmayan, XML ad alanı ve lisans metinlerinde geçen bilinen adresler. */
    private val IGNORE_URL_PREFIXES = listOf(
        "http://schemas.android.com/", "http://www.w3.org/", "http://xmlpull.org/", "http://xml.org/sax/",
        "http://www.apache.org/licenses", "https://www.apache.org/licenses", "http://ns.adobe.com/", "http://purl.org/",
        "http://java.sun.com/", "http://apache.org/xml/", "http://javax.xml", "http://www.xmlpull.org/",
    )

    private val NOTABLE_EXACT = setOf(
        "application/vnd.android.package-archive", "android.intent.action.INSTALL_PACKAGE",
        "android.settings.MANAGE_UNKNOWN_APP_SOURCES", "android.intent.action.UNINSTALL_PACKAGE",
        "su", "/system/bin/su", "/system/xbin/su", "/sbin/su", "/system/app/Superuser.apk", "which su",
        "ro.debuggable", "ro.secure", "test-keys", "busybox", "magisk", "pm install", "chmod 777",
    )
    private val NOTABLE_REGEX =
        Regex("""(?i)(\.apk$|frida|xposed|substrate|magisk|/data/local/tmp|libjiagu|stubapp|secneo|ijiami|bangcle)""")

    /** V15: banka/cüzdan uygulamalarının paket adları (banka truva atlarının hedef listesi bu adları içerir). */
    val BANK_PACKAGE_REGEX =
        Regex("""^(com\.garanti|com\.ykb\.|com\.akbank|com\.ziraat|com\.vakifbank|com\.pozitron\.iscep|com\.teb\.|com\.denizbank|finansbank\.|com\.finansbank|tr\.com\.sekerbilisim|com\.ingbanktr|com\.kuveytturk|com\.magiclick\.odeabank|com\.albarakaturk|com\.paypal\.android|com\.chase\.sig|com\.wf\.wellsfargomobile|com\.binance|com\.coinbase|piuk\.blockchain|com\.revolut|de\.number26|com\.wallet\.crypto\.trustapp|io\.metamask)""")

    fun urls(s: String): List<String> {
        if (s.length < 7) return emptyList()
        val out = ArrayList<String>(1)
        if (s.contains("://")) {
            URL.findAll(s).forEach { m ->
                val u = m.value.trimEnd('.', ',', ')', ';')
                if (IGNORE_URL_PREFIXES.none { u.startsWith(it, true) }) out += u
            }
        } else if (s[0].isDigit()) {
            IP_PORT.findAll(s).forEach { m ->
                val v = m.value
                // Sürüm numaralarını (1.2.3.4) adres sanmamak için yalnızca port içerenleri veya tamamı IP olanları al.
                if (v.contains(':') || v == s) out += v
            }
        }
        return out
    }

    /** V25: kodda sabit yazılmış kripto para adresi adayları (BTC, ETH/BSC, TRON). Kesin karar [isCryptoAddress]. */
    val CRYPTO_ADDRESS_REGEX =
        Regex("""^(bc1[ac-hj-np-z02-9]{25,59}|[13][a-km-zA-HJ-NP-Z1-9]{25,34}|0x[a-fA-F0-9]{40}|T[1-9A-HJ-NP-Za-km-z]{33})$""")

    private const val B58 = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
    private const val BECH32 = "qpzry9x8gf2tvdw0s3jn54khce6mua7l"

    /**
     * V30: gerçek bir kripto adresi mi? Biçim tek başına yetmez (onaltılık özetler ve bazı uzun sözcükler BTC/TRON
     * desenine uyuyor): BTC eski adresleri ve TRON için Base58Check sağlaması, bech32 için bech32/bech32m sağlaması denetlenir.
     * ETH (0x + 40 onaltılık) sağlama taşımadığından yalnızca tümü sıfır veya tek rakam tekrarı olmayanlar kabul edilir.
     */
    fun isCryptoAddress(s: String): Boolean {
        if (!CRYPTO_ADDRESS_REGEX.matches(s)) return false
        return when {
            s.startsWith("bc1") -> bech32Valid(s)
            s.startsWith("0x") -> s.substring(2).toSet().size > 2
            s.startsWith("T") -> base58Check(s)?.let { it.size == 21 && it[0] == 0x41.toByte() } ?: false
            else -> base58Check(s)?.let { it.size == 21 && (it[0] == 0.toByte() || it[0] == 5.toByte()) } ?: false
        }
    }

    private fun base58Check(s: String): ByteArray? {
        var n = java.math.BigInteger.ZERO
        for (c in s) { val d = B58.indexOf(c); if (d < 0) return null; n = n.multiply(java.math.BigInteger.valueOf(58)).add(java.math.BigInteger.valueOf(d.toLong())) }
        var bytes = n.toByteArray().let { if (it.size > 1 && it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it }
        val zeros = s.takeWhile { it == '1' }.length
        bytes = ByteArray(zeros) + bytes
        if (bytes.size < 5) return null
        val payload = bytes.copyOfRange(0, bytes.size - 4)
        val md = java.security.MessageDigest.getInstance("SHA-256")
        val sum = md.digest(md.digest(payload))
        for (i in 0 until 4) if (sum[i] != bytes[bytes.size - 4 + i]) return null
        return payload
    }

    private fun bech32Valid(s: String): Boolean {
        val pos = s.lastIndexOf('1'); if (pos < 1 || pos + 7 > s.length) return false
        val hrp = s.substring(0, pos); val data = s.substring(pos + 1).map { BECH32.indexOf(it) }
        if (data.any { it < 0 }) return false
        val gen = intArrayOf(0x3b6a57b2, 0x26508e6d, 0x1ea119fa, 0x3d4233dd, 0x2a1462b3)
        var chk = 1
        val values = hrp.map { it.code shr 5 } + 0 + hrp.map { it.code and 31 } + data
        for (v in values) { val b = chk ushr 25; chk = ((chk and 0x1ffffff) shl 5) xor v; for (i in 0 until 5) if ((b shr i) and 1 == 1) chk = chk xor gen[i] }
        return chk == 1 || chk == 0x2bc830a3
    }

    /** V25: kurtarma ifadesi (seed phrase) anahtar sözcükleri. */
    val SEED_KEYWORD_REGEX = Regex("""(?i)(mnemonic|seed ?phrase|recovery ?phrase|secret ?phrase|助记词|кодовая фраза|kurtarma ifadesi)""")

    fun isNotable(s: String): Boolean = s in NOTABLE_EXACT || (s.length in 3..200 && (NOTABLE_REGEX.containsMatchIn(s) ||
        BANK_PACKAGE_REGEX.containsMatchIn(s) || isCryptoAddress(s) || SEED_KEYWORD_REGEX.containsMatchIn(s)))
}
