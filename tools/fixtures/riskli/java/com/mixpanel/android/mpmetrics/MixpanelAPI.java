package com.mixpanel.android.mpmetrics;
// Sentetik saplama: yalnızca sınıf adı. Gerçek kütüphane değildir.
public class MixpanelAPI {
    public static MixpanelAPI getInstance(android.content.Context c, String t) { return new MixpanelAPI(); }
    public void track(String e) {}
    static final String API = "https://api-js.mixpanel.com/track/";
}
