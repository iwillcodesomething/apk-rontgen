package com.google.android.gms.dynamite;
// Sentetik saplama: bilinen kütüphane içindeki dinamik yükleme (yanlış pozitif dışlama testi). Gerçek kütüphane değildir.
public class DynamiteModule {
    public static ClassLoader yukle(android.content.Context c, String yol) {
        return new dalvik.system.DexClassLoader(yol, c.getCodeCacheDir().getPath(), null, c.getClassLoader());
    }
}
