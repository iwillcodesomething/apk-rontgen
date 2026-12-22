package com.apkrontgen.app.guard;

// V13: Shizuku kullanıcı hizmeti. Kabuk (shell) yetkisiyle yalnızca APK Röntgen'in oluşturduğu pm/appops/cmd/am komutlarını çalıştırır.
interface IKabukServisi {
    void destroy() = 16777114;
    String run(in String[] komut) = 1;
}
