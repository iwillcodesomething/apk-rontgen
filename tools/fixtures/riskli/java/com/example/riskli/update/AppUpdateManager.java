package com.example.riskli.update;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import java.io.File;

// Sentetik örnek: uzaktan APK indirip kurdurma zinciri (sunucu adresleri geçersiz .invalid alan adlarıdır).
public class AppUpdateManager {
    static final String FIREBASE = "https://ornek-proje.firebaseio.com/guncelleme.json";
    static final String GITHUB = "https://raw.githubusercontent.com/ornek/ornek/main/surum.json";
    private final Context ctx;
    public AppUpdateManager(Context c) { ctx = c; }

    public void checkUpdate() {
        try { new java.net.URL(FIREBASE).openConnection(); new java.net.URL(GITHUB).openConnection(); } catch (Exception e) {}
    }

    public long downloadApk(String url) {
        DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
        return dm.enqueue(new DownloadManager.Request(Uri.parse(url)).setTitle("guncelleme.apk"));
    }

    public void installApk(File f) {
        Uri u = androidx.core.content.FileProvider.getUriForFile(ctx, "com.example.riskli.fileprovider", f);
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(u, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);
    }
}
