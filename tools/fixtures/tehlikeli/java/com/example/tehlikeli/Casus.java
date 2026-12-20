package com.example.tehlikeli;

import android.content.Context;

// Sentetik örnek: casus/truva atı tipi API kullanımları. Çalışan bir uygulama değildir, hiçbir şey göndermez.
public class Casus {
    public void root() throws Exception {
        if (new java.io.File("/system/xbin/su").exists()) Runtime.getRuntime().exec("su");
    }
    public ClassLoader yukle(Context c) {
        return new dalvik.system.DexClassLoader("/data/local/tmp/ek.dex", c.getCodeCacheDir().getPath(), null, c.getClassLoader());
    }
    public void sms() {
        android.telephony.SmsManager.getDefault().sendTextMessage("0000", null, "test", null, null);
    }
}
