package com.apkrontgen.app.guard

import kotlin.system.exitProcess

/**
 * Shizuku'nun kabuk (adb shell, uid 2000) yetkisiyle ayrı bir süreçte çalışan hizmet.
 * Yalnızca izin verilen komutları (pm, appops, cmd, am) çalıştırır; ağ bağlantısı açmaz.
 */
class KabukServisi : IKabukServisi.Stub() {
    override fun destroy() { exitProcess(0) }

    override fun run(komut: Array<String>): String {
        if (komut.isEmpty() || komut[0] !in IZINLI) return "127\nizin verilmeyen komut"
        return runCatching {
            val p = ProcessBuilder(*komut).redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader().readText()
            "${p.waitFor()}\n$out"
        }.getOrElse { "1\n${it.message}" }
    }

    companion object {
        private val IZINLI = setOf("pm", "appops", "cmd", "am")
    }
}
