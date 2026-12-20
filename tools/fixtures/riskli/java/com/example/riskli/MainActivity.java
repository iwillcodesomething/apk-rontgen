package com.example.riskli;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

// Sentetik örnek: Pulsar TV tipi kalıplar. Çalışan bir uygulama değildir.
public class MainActivity extends Activity {
    static final String PANEL = "http://node19.ornek-sunucu.invalid:61151/panel";
    static final String LISTE = "http://iptv.ornek-yayin.invalid:8080/get.php?username=%s&password=%s&type=m3u_plus";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        WebView w = new WebView(this);
        w.getSettings().setJavaScriptEnabled(true);
        w.getSettings().setAllowFileAccess(true);
        w.addJavascriptInterface(new Kopru(), "Android");
        w.loadUrl(PANEL);
        com.google.firebase.analytics.FirebaseAnalytics.getInstance(this).logEvent("acilis", null);
        com.mixpanel.android.mpmetrics.MixpanelAPI.getInstance(this, "jeton").track("acilis");
        try { com.google.android.gms.ads.identifier.AdvertisingIdClient.getAdvertisingIdInfo(this); } catch (Exception e) {}
        new com.example.riskli.update.AppUpdateManager(this).checkUpdate();
    }

    public static class Kopru {
        @JavascriptInterface public String liste() { return LISTE; }
    }
}
