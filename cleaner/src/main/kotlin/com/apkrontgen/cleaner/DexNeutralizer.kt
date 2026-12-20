package com.apkrontgen.cleaner

import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11n
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21s
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction3rc
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction21c
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction35c
import com.android.tools.smali.dexlib2.iface.instruction.formats.Instruction3rc
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference
import com.android.tools.smali.dexlib2.immutable.ImmutableClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableStringReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableTypeReference
import com.android.tools.smali.dexlib2.writer.io.MemoryDataStore
import com.android.tools.smali.dexlib2.writer.pool.DexPool
import com.apkrontgen.core.i18n.Tr

/** Derin temizlikte etkisizleştirilebilen davranış türleri. */
enum class DexCategory(private val tr: String, private val en: String) {
    EXEC("Komut çalıştırma", "Running commands"),
    DEX_LOAD("Sonradan kod yükleme", "Loading code later"),
    SMS("SMS gönderme", "Sending SMS"),
    JS_BRIDGE("Web sayfasına uygulama köprüsü", "App bridge for web pages"),
    INSTALL("Uzaktan APK kurdurma", "Installing APKs remotely"),
    COMPONENT_TOGGLE("Kapatılan bileşenleri yeniden açma", "Re-enabling disabled components"),
    ;

    val label: String get() = Tr.t(tr, en)
}

class DexPatchResult(
    /** Değişen veya eklenen DEX dosyaları (zip içi ad → içerik). */
    val dexes: Map<String, ByteArray>,
    val changes: List<String>,
)

/**
 * Derin temizlik (V7, isteğe bağlı): DEX içinde yalnızca tespit edilen tehlikeli çağrıları
 * etkisizleştirir. Çağrı, aynı imzalı ve hiçbir şey yapmayan veya "engellendi" hatası veren
 * bir sarmalayıcıya yönlendirilir; uygulamanın diğer kodu değişmez.
 *
 * Kesin sınırlar: imza doğrulaması, lisans/ödeme koruması veya bütünlük denetimi atlatılmaz;
 * kod gizlenmez; kod eklenmez (yalnızca etkisiz sarmalayıcılar).
 */
object DexNeutralizer {
    /** Eklenen sarmalayıcı sınıfların paketi; yeniden taramada APK Röntgen'in kendi eki olarak tanınır. */
    const val STUB_PACKAGE = "apkrontgen.kalkan"
    private const val STUB = "Lapkrontgen/kalkan/Kalkan;"
    private const val DEX_LOADER = "Ldalvik/system/DexClassLoader;"
    private const val MEM_LOADER = "Ldalvik/system/InMemoryDexClassLoader;"
    private val LOADER_SUBST = mapOf(
        DEX_LOADER to "Lapkrontgen/kalkan/EngelliDexYukleyici;",
        MEM_LOADER to "Lapkrontgen/kalkan/EngelliBellekYukleyici;",
    )

    /** Bilinen kütüphaneler: dinamik yüklemeyi meşru amaçla kullanır (kural dosyasıyla aynı istisna). */
    private val DEX_LOAD_EXCLUDE = listOf("Lcom/google/android/gms/", "Lcom/google/firebase/", "Landroidx/", "Lcom/google/android/play/core/")

    private sealed interface Behavior {
        data class Throw(val exception: String, private val tr: String, private val en: String) : Behavior {
            val message: String get() = Tr.t(tr, en)
        }
        data object Default : Behavior
    }

    private data class Target(val cls: String, val name: String, val category: DexCategory, val behavior: Behavior, val isStatic: Boolean = false)

    private val TARGETS = listOf(
        Target("Ljava/lang/Runtime;", "exec", DexCategory.EXEC, Behavior.Throw("Ljava/io/IOException;", "APK Röntgen: komut çalıştırma engellendi", "APK Röntgen: running commands blocked")),
        Target("Ljava/lang/ProcessBuilder;", "start", DexCategory.EXEC, Behavior.Throw("Ljava/io/IOException;", "APK Röntgen: komut çalıştırma engellendi", "APK Röntgen: running commands blocked")),
        Target("Landroid/telephony/SmsManager;", "sendTextMessage", DexCategory.SMS, Behavior.Default),
        Target("Landroid/telephony/SmsManager;", "sendMultipartTextMessage", DexCategory.SMS, Behavior.Default),
        Target("Landroid/telephony/SmsManager;", "sendDataMessage", DexCategory.SMS, Behavior.Default),
        Target("Landroid/telephony/gsm/SmsManager;", "sendTextMessage", DexCategory.SMS, Behavior.Default),
        Target("Landroid/webkit/WebView;", "addJavascriptInterface", DexCategory.JS_BRIDGE, Behavior.Default),
        Target("Landroid/content/pm/PackageInstaller\$Session;", "commit", DexCategory.INSTALL,
            Behavior.Throw("Ljava/lang/SecurityException;", "APK Röntgen: uygulama kurma engellendi", "APK Röntgen: installing apps blocked")),
        Target("Landroid/content/pm/PackageManager;", "setComponentEnabledSetting", DexCategory.COMPONENT_TOGGLE, Behavior.Default),
        Target("Landroid/content/pm/PackageManager;", "setComponentEnabledSettings", DexCategory.COMPONENT_TOGGLE, Behavior.Default),
        Target("Ldalvik/system/DexFile;", "loadDex", DexCategory.DEX_LOAD,
            Behavior.Throw("Ljava/io/IOException;", "APK Röntgen: kod yükleme engellendi", "APK Röntgen: code loading blocked"), isStatic = true),
    )

    /** Sarmalayıcı yükleyici kurucuları: orijinal imza → üst sınıfa giden etkisiz çağrı. */
    private val LOADER_CTORS = mapOf(
        DEX_LOADER to setOf("Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/ClassLoader;"),
        MEM_LOADER to setOf(
            "Ljava/nio/ByteBuffer;Ljava/lang/ClassLoader;",
            "[Ljava/nio/ByteBuffer;Ljava/lang/ClassLoader;",
            "[Ljava/nio/ByteBuffer;Ljava/lang/String;Ljava/lang/ClassLoader;",
        ),
    )

    /**
     * @param dexes zip içi ad → DEX içeriği (classes.dex, classes2.dex…)
     * @param appMethods etkisizleştirilecek uygulama metotları ("paket.Sınıf.metot"; ör. installApk)
     */
    fun patch(dexes: Map<String, ByteArray>, categories: Set<DexCategory>, appMethods: Set<String>): DexPatchResult {
        val stubs = StubCollector()
        val out = LinkedHashMap<String, ByteArray>()
        val changes = mutableListOf<String>()
        val hits = LinkedHashMap<String, MutableSet<String>>() // değişiklik başlığı → çağıran yerler
        val appTargets = appMethods.map { m -> "L" + m.substringBeforeLast('.').replace('.', '/') + ";" to m.substringAfterLast('.') }.toSet()

        for ((name, bytes) in dexes) {
            val dex = DexBackedDexFile(Opcodes.forDexVersion(dexVersion(bytes)), bytes)
            var changed = false
            val classes = dex.classes.map { cls ->
                val r = rewriteClass(cls, categories, appTargets, stubs, hits)
                if (r !== cls) changed = true
                r
            }
            if (!changed) continue
            val pool = DexPool(dex.opcodes)
            classes.forEach { pool.internClass(it) }
            val store = MemoryDataStore()
            pool.writeTo(store)
            out[name] = store.data.copyOf(store.size)
        }
        if (out.isEmpty()) return DexPatchResult(emptyMap(), emptyList())

        val pool = DexPool(Opcodes.forApi(21))
        stubs.classes().forEach { pool.internClass(it) }
        val store = MemoryDataStore()
        pool.writeTo(store)
        out[nextDexName(dexes.keys)] = store.data.copyOf(store.size)

        hits.forEach { (title, sites) ->
            val list = sites.sorted()
            changes += "$title: " + list.take(10).joinToString() + if (list.size > 10) Tr.t(" (+${list.size - 10} yer daha)", " (+${list.size - 10} more places)") else ""
        }
        return DexPatchResult(out, changes)
    }

    private fun nextDexName(existing: Set<String>): String {
        var n = 2
        while ("classes$n.dex" in existing) n++
        return "classes$n.dex"
    }

    private fun dexVersion(b: ByteArray): Int =
        runCatching { String(b, 4, 3, Charsets.US_ASCII).toInt() }.getOrDefault(35)

    private fun javaName(type: String) = type.removePrefix("L").removeSuffix(";").replace('/', '.')

    private fun rewriteClass(
        cls: ClassDef,
        categories: Set<DexCategory>,
        appTargets: Set<Pair<String, String>>,
        stubs: StubCollector,
        hits: MutableMap<String, MutableSet<String>>,
    ): ClassDef {
        if (cls.type.startsWith("Lapkrontgen/kalkan/")) return cls
        val loadAllowed = DexCategory.DEX_LOAD in categories && DEX_LOAD_EXCLUDE.none { cls.type.startsWith(it) }
        var superclass = cls.superclass
        var changed = false
        if (loadAllowed && superclass in LOADER_SUBST) {
            // Uygulamanın kendi yükleyici alt sınıfı: üst sınıf etkisiz yükleyiciye çevrilir.
            val ctorsOk = cls.directMethods.filter { it.name == "<init>" }.all { m -> superCtorSigs(m, superclass!!).all { it in LOADER_CTORS.getValue(superclass!!) } }
            if (ctorsOk) {
                hits.getOrPut(Tr.t("${DexCategory.DEX_LOAD.label} etkisizleştirildi (yükleyici sınıfı)", "${DexCategory.DEX_LOAD.label} neutralized (loader class)")) { linkedSetOf() } += javaName(cls.type)
                stubs.needLoader(superclass!!)
                superclass = LOADER_SUBST.getValue(superclass)
                changed = true
            }
        }
        val superChanged = cls.superclass != superclass
        fun rw(list: Iterable<Method>) = list.map { m ->
            val nm = rewriteMethod(cls, m, categories, appTargets, loadAllowed, superChanged, stubs, hits)
            if (nm !== m) changed = true
            nm
        }
        val direct = rw(cls.directMethods)
        val virtual = rw(cls.virtualMethods)
        if (!changed) return cls
        return ImmutableClassDef(
            cls.type, cls.accessFlags, superclass, cls.interfaces, cls.sourceFile, cls.annotations,
            cls.staticFields, cls.instanceFields, direct, virtual,
        )
    }

    private val INVOKES = setOf(
        Opcode.INVOKE_VIRTUAL, Opcode.INVOKE_SUPER, Opcode.INVOKE_DIRECT, Opcode.INVOKE_STATIC, Opcode.INVOKE_INTERFACE,
        Opcode.INVOKE_VIRTUAL_RANGE, Opcode.INVOKE_SUPER_RANGE, Opcode.INVOKE_DIRECT_RANGE, Opcode.INVOKE_STATIC_RANGE, Opcode.INVOKE_INTERFACE_RANGE,
    )

    private fun superCtorSigs(m: Method, superType: String): List<String> {
        val impl = m.implementation ?: return emptyList()
        return impl.instructions.mapNotNull { i ->
            if (i.opcode != Opcode.INVOKE_DIRECT && i.opcode != Opcode.INVOKE_DIRECT_RANGE) return@mapNotNull null
            val ref = (i as ReferenceInstruction).reference as? MethodReference ?: return@mapNotNull null
            if (ref.definingClass == superType && ref.name == "<init>") ref.parameterTypes.joinToString("") else null
        }
    }

    private fun rewriteMethod(
        cls: ClassDef,
        m: Method,
        categories: Set<DexCategory>,
        appTargets: Set<Pair<String, String>>,
        loadAllowed: Boolean,
        superChanged: Boolean,
        stubs: StubCollector,
        hits: MutableMap<String, MutableSet<String>>,
    ): Method {
        val impl = m.implementation ?: return m
        val where = javaName(cls.type) + "." + m.name

        // Uygulamanın kendi uzaktan-kurma metodu: gövde "hiçbir şey yapma" olur.
        if (DexCategory.INSTALL in categories && (cls.type to m.name) in appTargets && m.name != "<init>") {
            hits.getOrPut(Tr.t("${DexCategory.INSTALL.label} metodu etkisizleştirildi", "${DexCategory.INSTALL.label} method neutralized")) { linkedSetOf() } += where
            return copyMethod(m, defaultBody(m, impl.registerCount))
        }

        val mi = MutableMethodImplementation(impl)
        val insns = mi.instructions
        var changed = false

        // Bu metotta yükleyici kurucusu var mı ve hepsi desteklenen imzalarda mı?
        val loaderOk = loadAllowed && insns.all { i ->
            val ref = (i as? ReferenceInstruction)?.reference as? MethodReference
            if (ref == null || ref.name != "<init>" || ref.definingClass !in LOADER_SUBST) true
            else ref.parameterTypes.joinToString("") in LOADER_CTORS.getValue(ref.definingClass)
        }

        for (idx in insns.indices) {
            val ins = insns[idx]
            // new-instance DexClassLoader → etkisiz yükleyici
            if (loaderOk && ins.opcode == Opcode.NEW_INSTANCE) {
                val t = ((ins as Instruction21c).reference as TypeReference).type
                LOADER_SUBST[t]?.let { sub ->
                    stubs.needLoader(t)
                    mi.replaceInstruction(idx, BuilderInstruction21c(Opcode.NEW_INSTANCE, ins.registerA, ImmutableTypeReference(sub)))
                    hits.getOrPut(Tr.t("${DexCategory.DEX_LOAD.label} etkisizleştirildi (${javaName(t)})", "${DexCategory.DEX_LOAD.label} neutralized (${javaName(t)})")) { linkedSetOf() } += where
                    changed = true
                }
                continue
            }
            val ref = (ins as? ReferenceInstruction)?.reference as? MethodReference ?: continue
            if (ins.opcode !in INVOKES) continue

            // Kurucu çağrısı (yeni nesne veya üst sınıf kurucusu).
            if (ref.name == "<init>" && ref.definingClass in LOADER_SUBST) {
                val isSuperCall = m.name == "<init>" && superChanged && ref.definingClass == cls.superclass
                if ((loaderOk || isSuperCall) && ref.parameterTypes.joinToString("") in LOADER_CTORS.getValue(ref.definingClass)) {
                    val newRef = ImmutableMethodReference(LOADER_SUBST.getValue(ref.definingClass), "<init>", ref.parameterTypes, "V")
                    mi.replaceInstruction(idx, reinvoke(ins, ins.opcode, newRef))
                    changed = true
                }
                continue
            }

            val t = TARGETS.firstOrNull { it.cls == ref.definingClass && it.name == ref.name && it.category in categories } ?: continue
            if (t.category == DexCategory.DEX_LOAD && !loadAllowed) continue
            if (t.category == DexCategory.INSTALL && cls.type.startsWith("Lcom/google/android/play/core/")) continue
            val stubRef = stubs.need(t, ref)
            val newOp = if (ins is Instruction3rc) Opcode.INVOKE_STATIC_RANGE else Opcode.INVOKE_STATIC
            mi.replaceInstruction(idx, reinvoke(ins, newOp, stubRef))
            hits.getOrPut(Tr.t("${t.category.label} etkisizleştirildi (${javaName(t.cls)}.${t.name})", "${t.category.label} neutralized (${javaName(t.cls)}.${t.name})")) { linkedSetOf() } += where
            changed = true
        }
        return if (changed) copyMethod(m, mi) else m
    }

    private fun reinvoke(ins: com.android.tools.smali.dexlib2.iface.instruction.Instruction, op: Opcode, ref: MethodReference): com.android.tools.smali.dexlib2.builder.BuilderInstruction = when (ins) {
        is Instruction35c -> BuilderInstruction35c(op, ins.registerCount, ins.registerC, ins.registerD, ins.registerE, ins.registerF, ins.registerG, ref)
        is Instruction3rc -> BuilderInstruction3rc(
            if (op == Opcode.INVOKE_STATIC) Opcode.INVOKE_STATIC_RANGE else if (op == Opcode.INVOKE_DIRECT) Opcode.INVOKE_DIRECT_RANGE else op,
            ins.startRegister, ins.registerCount, ref,
        )
        else -> error(Tr.t("Beklenmeyen çağrı biçimi: ${ins.opcode}", "Unexpected call format: ${ins.opcode}"))
    }

    private fun copyMethod(m: Method, impl: com.android.tools.smali.dexlib2.iface.MethodImplementation) =
        ImmutableMethod(m.definingClass, m.name, m.parameters, m.returnType, m.accessFlags, m.annotations, m.hiddenApiRestrictions, impl)

    private fun regsOf(types: List<CharSequence>) = types.sumOf { if (it == "J" || it == "D") 2 else 1 }

    /** Varsayılan dönüş: void → hiçbir şey; sayı/boolean → 0; nesne → null. */
    private fun defaultBody(m: Method, oldRegs: Int): MutableMethodImplementation {
        val isStatic = m.accessFlags and AccessFlags.STATIC.value != 0
        val paramRegs = regsOf(m.parameterTypes) + if (isStatic) 0 else 1
        val regs = maxOf(oldRegs, paramRegs + 2)
        return MutableMethodImplementation(regs).apply { addDefaultReturn(this, m.returnType) }
    }

    private fun addDefaultReturn(mi: MutableMethodImplementation, ret: String) {
        when {
            ret == "V" -> mi.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
            ret == "J" || ret == "D" -> {
                mi.addInstruction(BuilderInstruction21s(Opcode.CONST_WIDE_16, 0, 0))
                mi.addInstruction(BuilderInstruction11x(Opcode.RETURN_WIDE, 0))
            }
            ret.startsWith("L") || ret.startsWith("[") -> {
                mi.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0))
                mi.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))
            }
            else -> {
                mi.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0))
                mi.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0))
            }
        }
    }

    /** Gerekli sarmalayıcıları toplar ve sınıflarını üretir. */
    private class StubCollector {
        private val methods = LinkedHashMap<String, ImmutableMethod>()
        private val loaders = LinkedHashSet<String>()

        fun need(t: Target, ref: MethodReference): MethodReference {
            val params = (if (t.isStatic) emptyList() else listOf(t.cls)) + ref.parameterTypes.map { it.toString() }
            val name = t.category.name.lowercase() + "_" + ref.name
            val key = name + params.joinToString("") + ref.returnType
            methods.getOrPut(key) { buildStub(name, params, ref.returnType, t.behavior) }
            return ImmutableMethodReference(STUB, name, params, ref.returnType)
        }

        fun needLoader(original: String) { loaders += original }

        private fun buildStub(name: String, params: List<String>, ret: String, behavior: Behavior): ImmutableMethod {
            val paramRegs = params.sumOf { if (it == "J" || it == "D") 2 else 1 }
            val mi = MutableMethodImplementation(paramRegs + 2)
            when (behavior) {
                is Behavior.Throw -> {
                    mi.addInstruction(BuilderInstruction21c(Opcode.NEW_INSTANCE, 0, ImmutableTypeReference(behavior.exception)))
                    mi.addInstruction(BuilderInstruction21c(Opcode.CONST_STRING, 1, ImmutableStringReference(behavior.message)))
                    mi.addInstruction(BuilderInstruction35c(Opcode.INVOKE_DIRECT, 2, 0, 1, 0, 0, 0,
                        ImmutableMethodReference(behavior.exception, "<init>", listOf("Ljava/lang/String;"), "V")))
                    mi.addInstruction(BuilderInstruction11x(Opcode.THROW, 0))
                }
                Behavior.Default -> {
                    // Çağıranın sonuç beklentisine uygun boş dönüş.
                    when {
                        ret == "V" -> mi.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
                        ret == "J" || ret == "D" -> {
                            mi.addInstruction(BuilderInstruction21s(Opcode.CONST_WIDE_16, 0, 0)); mi.addInstruction(BuilderInstruction11x(Opcode.RETURN_WIDE, 0))
                        }
                        ret.startsWith("L") || ret.startsWith("[") -> {
                            mi.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0)); mi.addInstruction(BuilderInstruction11x(Opcode.RETURN_OBJECT, 0))
                        }
                        else -> { mi.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0)); mi.addInstruction(BuilderInstruction11x(Opcode.RETURN, 0)) }
                    }
                }
            }
            return ImmutableMethod(
                STUB, name, params.map { ImmutableMethodParameter(it, emptySet(), null) }, ret,
                AccessFlags.PUBLIC.value or AccessFlags.STATIC.value, emptySet(), emptySet(), mi,
            )
        }

        fun classes(): List<ClassDef> {
            val out = mutableListOf<ClassDef>()
            if (methods.isNotEmpty()) out += ImmutableClassDef(
                STUB, AccessFlags.PUBLIC.value or AccessFlags.FINAL.value, "Ljava/lang/Object;", emptyList(), null, emptySet(),
                emptyList(), emptyList(), methods.values.toList(), emptyList(),
            )
            loaders.forEach { orig -> out += loaderClass(orig) }
            return out
        }

        /** Yükleyici alt sınıfı: kurucular üst sınıfa boş kaynakla gider, hiçbir kod yüklenmez. */
        private fun loaderClass(orig: String): ClassDef {
            val sub = LOADER_SUBST.getValue(orig)
            val ctors = LOADER_CTORS.getValue(orig).map { sig ->
                val params = splitSig(sig)
                val mi: MutableMethodImplementation
                if (orig == DEX_LOADER) {
                    // this=v0, dexPath=v1, optDir=v2, libPath=v3, parent=v4 → super("", null, null, parent)
                    mi = MutableMethodImplementation(5)
                    mi.addInstruction(BuilderInstruction21c(Opcode.CONST_STRING, 1, ImmutableStringReference("")))
                    mi.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 2, 0))
                    mi.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 3, 0))
                    mi.addInstruction(BuilderInstruction35c(Opcode.INVOKE_DIRECT, 5, 0, 1, 2, 3, 4,
                        ImmutableMethodReference(orig, "<init>", params, "V")))
                } else {
                    // v0 = yerel; this=v1; sonra parametreler. super(new ByteBuffer[0], [null], parent)
                    val n = params.size
                    mi = MutableMethodImplementation(2 + n)
                    mi.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 0, 0))
                    mi.addInstruction(BuilderInstruction22c(Opcode.NEW_ARRAY, 0, 0, ImmutableTypeReference("[Ljava/nio/ByteBuffer;")))
                    val superParams: List<String>
                    if (n == 3) {
                        mi.addInstruction(BuilderInstruction11n(Opcode.CONST_4, 3, 0))
                        superParams = listOf("[Ljava/nio/ByteBuffer;", "Ljava/lang/String;", "Ljava/lang/ClassLoader;")
                        mi.addInstruction(BuilderInstruction35c(Opcode.INVOKE_DIRECT, 4, 1, 0, 3, 4, 0,
                            ImmutableMethodReference(orig, "<init>", superParams, "V")))
                    } else {
                        superParams = listOf("[Ljava/nio/ByteBuffer;", "Ljava/lang/ClassLoader;")
                        mi.addInstruction(BuilderInstruction35c(Opcode.INVOKE_DIRECT, 3, 1, 0, 3, 0, 0,
                            ImmutableMethodReference(orig, "<init>", superParams, "V")))
                    }
                }
                mi.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
                ImmutableMethod(
                    sub, "<init>", params.map { ImmutableMethodParameter(it, emptySet(), null) }, "V",
                    AccessFlags.PUBLIC.value or AccessFlags.CONSTRUCTOR.value, emptySet(), emptySet(), mi,
                )
            }
            return ImmutableClassDef(sub, AccessFlags.PUBLIC.value, orig, emptyList(), null, emptySet(), emptyList(), emptyList(), ctors, emptyList())
        }

        private fun splitSig(sig: String): List<String> {
            val out = mutableListOf<String>()
            var i = 0
            while (i < sig.length) {
                val start = i
                while (sig[i] == '[') i++
                if (sig[i] == 'L') i = sig.indexOf(';', i)
                i++
                out += sig.substring(start, i)
            }
            return out
        }
    }
}
