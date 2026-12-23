#!/usr/bin/env python3
"""Kamuya açık zararlı yazılım analiz raporlarındaki DAVRANIŞLARA göre küçük, zararsız sentetik fikstürler üretir.
İkili dosya yok, gerçek örnekten çıkarılmış kod yok; yalnızca izin/bileşen/API/adres olguları. Adresler .invalid veya belgeleme IP'leri."""
import json, os, sys, hashlib
OUT = sys.argv[1] if len(sys.argv) > 1 else 'fixtures/kalip2'
P = lambda *n: [{"name": x if "." in x else "android.permission." + x} for x in n]

def facts(pkg, label, perms, comps=(), apis=(), urls=(), strings=(), methods=(), admins=(), embedded=(), packages=None):
    cls = lambda s: f"{pkg}.{s}"
    sha = hashlib.sha256(pkg.encode()).hexdigest()
    comp = [{"kind": "ACTIVITY", "name": cls("Ana"), "exported": True,
             "intentFilters": [{"actions": ["android.intent.action.MAIN"], "categories": ["android.intent.category.LAUNCHER"]}]}]
    for kind, name, perm, action in comps:
        c = {"kind": kind, "name": cls(name), "exported": True, "exportedAttr": True}
        if perm: c["permission"] = perm
        if action: c["intentFilters"] = [{"actions": [action]}]
        comp.append(c)
    item = lambda v, src: {"value": v, "sources": [cls(src)], "sourceCount": 1}
    return {
        "schemaVersion": 3,
        "source": {"fileName": pkg + ".apk", "sizeBytes": 1000, "sha256": sha},
        "manifest": {"packageName": pkg, "versionName": "1.0", "minSdk": 24, "targetSdk": 33, "label": label,
                     "usesPermissions": P("INTERNET", *perms), "application": {"allowBackup": False}, "components": comp},
        "signing": {"verified": True, "schemes": [2], "certificates": [{"subject": f"CN={label}", "issuer": f"CN={label}",
                    "sha256": "cd" * 32, "notBefore": "2025-01-01", "notAfter": "2050-01-01", "signatureAlgorithm": "SHA256withRSA",
                    "publicKeyAlgorithm": "RSA", "publicKeyBits": 2048}]},
        "archive": {"entryCount": 6, "dexFiles": ["classes.dex"], "nativeLibraries": [], "embeddedPackages": list(embedded)},
        "code": {"dexFiles": 1, "classCount": 60, "packages": packages or {pkg: 60},
                 "apiCalls": [item(a, s) for a, s in apis], "urls": [item(u, s) for u, s in urls],
                 "notableStrings": [item(v, s) for v, s in strings], "appMethods": [cls(m) for m in methods]},
        "deviceAdmins": list(admins),
    }

ACC = ("SERVICE", "Erisim", "android.permission.BIND_ACCESSIBILITY_SERVICE", "android.accessibilityservice.AccessibilityService")
NL = ("SERVICE", "Bildirim", "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE", "android.service.notification.NotificationListenerService")
ADMIN = ("RECEIVER", "Yonetici", "android.permission.BIND_DEVICE_ADMIN", "android.app.action.DEVICE_ADMIN_ENABLED")
CAP = ("android.media.projection.MediaProjectionManager.createScreenCaptureIntent", "Ekran")
GEST = ("android.accessibilityservice.AccessibilityService.dispatchGesture", "Erisim")
HIDE = ("android.content.pm.PackageManager.setComponentEnabledSetting", "Gizle")
SMS = ("android.telephony.SmsManager.sendTextMessage", "Sms")
DEX = ("dalvik.system.DexClassLoader.<init>", "Yukle")
INST = [("android.content.pm.PackageInstaller.createSession", "Kur"), ("android.content.pm.PackageInstaller$Session.commit", "Kur")]
LEGACY_ADMIN = [{"receiver": "com.ornek.videooynatici.Yonetici", "policies": ["force-lock", "wipe-data"]}]

samples = {
  # SpyNote / Hook türü: erişilebilirlik + ekran kaydı (uzaktan kontrol), SMS, kamera, mikrofon, gizlenme.
  "uzaktan-kontrol": facts("com.ornek.kargotakip", "Kargo Takip",
      ["READ_SMS", "RECEIVE_SMS", "CAMERA", "RECORD_AUDIO", "READ_CONTACTS", "ACCESS_FINE_LOCATION", "SYSTEM_ALERT_WINDOW",
       "RECEIVE_BOOT_COMPLETED", "FOREGROUND_SERVICE", "FOREGROUND_SERVICE_MEDIA_PROJECTION"],
      comps=[ACC], apis=[CAP, GEST, HIDE], urls=[("tcp://192.0.2.44:7771", "Baglan")]),
  # FluBot türü SMS solucanı: rehberdeki herkese bağlantılı SMS, erişilebilirlik, gizlenme.
  "sms-solucani": facts("com.ornek.sesmesaji", "Sesli Mesaj",
      ["SEND_SMS", "READ_SMS", "READ_CONTACTS", "READ_PHONE_STATE", "RECEIVE_BOOT_COMPLETED"],
      comps=[ACC, NL], apis=[SMS, HIDE], urls=[("https://dagit.ornek.invalid/s.php", "Ag")]),
  # Anatsa türü mağaza yükleyicisi: zararsız görünen PDF okuyucu, internetten kod indirip yükler. Tehlikeli izin yok.
  "gizli-yukleyici": facts("com.ornek.pdfokuyucu", "PDF Okuyucu Pro", [],
      apis=[DEX], urls=[("https://raw.githubusercontent.com/ornek-dev/eklenti/main/guncelleme.dex", "Guncel")]),
  # Sahte tarayıcı güncellemesi: içine gömülü APK'yi kurdurur, erişilebilirlik ister.
  "sahte-guncelleme": facts("com.ornek.chromeguncelle", "Chrome Güncelleme",
      ["REQUEST_INSTALL_PACKAGES", "QUERY_ALL_PACKAGES"], comps=[ACC], apis=INST + [HIDE],
      embedded=["assets/yuk.apk"], strings=[("application/vnd.android.package-archive", "Kur")]),
  # Joker türü abonelik dolandırıcılığı: bildirim okuma (onay kodu), operatör kontrolü, dinamik kod, WebView köprüsü.
  "abonelik-joker": facts("com.ornek.duvarkagidi", "HD Duvar Kağıtları", ["READ_PHONE_STATE"],
      comps=[NL], apis=[("android.telephony.TelephonyManager.getSimOperator", "Op"), DEX,
                        ("android.webkit.WebView.addJavascriptInterface", "Web"), ("android.webkit.WebView.loadUrl", "Web")],
      urls=[("https://abone.ornek.invalid/sub?op=", "Web")]),
  # Takip yazılımı (stalkerware): SMS, arama, konum, mikrofon, bildirimler; simgesini gizler.
  "takip-yazilimi": facts("com.ornek.sistemhizmeti", "Sistem Hizmeti",
      ["READ_SMS", "READ_CALL_LOG", "ACCESS_FINE_LOCATION", "ACCESS_BACKGROUND_LOCATION", "RECORD_AUDIO", "READ_CONTACTS",
       "RECEIVE_BOOT_COMPLETED", "FOREGROUND_SERVICE"],
      comps=[NL, ACC], apis=[HIDE, ("android.media.MediaRecorder.start", "Ses")], urls=[("https://yukle.ornek.invalid/api/v2/upload", "Ag")]),
  # Ekran kilitleyici fidye: cihaz yöneticisi + kilitleme + tam ekran pencere + açılışta başlama.
  "kilitleyici": facts("com.ornek.videooynatici", "Video Oynatıcı",
      ["SYSTEM_ALERT_WINDOW", "RECEIVE_BOOT_COMPLETED"], comps=[ADMIN],
      apis=[("android.app.admin.DevicePolicyManager.lockNow", "Kilit"), ("android.app.admin.DevicePolicyManager.resetPassword", "Kilit")],
      methods=["Yonetici.onDisableRequested"], admins=LEGACY_ADMIN),
  # V25 — Pano korsanı (clipper): panoyu dinler, kopyalanan cüzdan adresini kendi adresiyle değiştirir.
  "pano-korsani": facts("com.ornek.hizlitemizle", "Hızlı Temizleyici", ["RECEIVE_BOOT_COMPLETED", "FOREGROUND_SERVICE"],
      apis=[("android.content.ClipboardManager.addPrimaryClipChangedListener", "Pano"), ("android.content.ClipboardManager.setPrimaryClip", "Pano"), HIDE],
      strings=[("bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh", "Pano"), ("0x" + "a1" * 20, "Pano"), ("TLa2f6VPqDgRE67v1736s7bJ8Ray5wYjU7", "Pano")]),
  # V25 — SparkCat türü: fotoğraflarda OCR ile kurtarma ifadesi arar ve gönderir.
  "kurtarma-ifadesi-hirsizi": facts("com.ornek.yemeksiparis", "Yemek Sipariş", ["READ_MEDIA_IMAGES", "READ_EXTERNAL_STORAGE"],
      apis=[("com.google.mlkit.vision.text.TextRecognition.getClient", "Tara"), ("com.google.mlkit.vision.text.TextRecognizer.process", "Tara")],
      strings=[("mnemonic", "Tara"), ("助记词", "Tara"), ("recovery phrase", "Tara")],
      urls=[("https://gorsel.ornek.invalid/api/e/d/u", "Ag")]),
  # V25 — NGate / SuperCard X türü: temassız kartı okuyup veriyi doğrudan bir IP adresine aktarır.
  "nfc-aktarma": facts("com.ornek.kartdogrulama", "Kart Doğrulama", ["NFC", "READ_PHONE_STATE"],
      apis=[("android.nfc.tech.IsoDep.transceive", "Kart"), ("android.nfc.NfcAdapter.enableReaderMode", "Kart"), ("java.net.Socket.<init>", "Ag")],
      urls=[("192.0.2.77:5566", "Ag")]),
  # V25 — FakeCall türü: varsayılan arama uygulaması olup bankanın numarasına yapılan aramayı yönlendirir.
  "arama-korsani": facts("com.ornek.krediteklif", "Kredi Teklifi", ["CALL_PHONE", "READ_CALL_LOG", "SYSTEM_ALERT_WINDOW", "READ_PHONE_STATE"],
      comps=[("SERVICE", "Arama", "android.permission.BIND_INCALL_SERVICE", "android.telecom.InCallService"), ACC],
      apis=[HIDE, ("android.telecom.TelecomManager.placeCall", "Arama")]),
  # V27 — Reklam dolandırıcılığı (HiddenAds / tıklama dolandırıcılığı): simgesini gizler, görünmez web görünümünde
  # reklam açar ve sahte dokunmayla kendi kendine tıklar.
  "reklam-tiklayici": facts("com.ornek.duvarkagidi4k", "4K Duvar Kağıtları", ["RECEIVE_BOOT_COMPLETED", "FOREGROUND_SERVICE", "WAKE_LOCK"],
      apis=[HIDE, ("android.view.MotionEvent.obtain", "Tikla"), ("android.webkit.WebView.dispatchTouchEvent", "Tikla"),
            ("android.webkit.WebView.loadUrl", "Tikla"), ("android.webkit.WebView.addJavascriptInterface", "Tikla")],
      urls=[("https://reklam.ornek.invalid/gorev", "Tikla")],
      packages={"com.ornek.duvarkagidi4k": 40, "com.google.android.gms.ads": 20}),
}
os.makedirs(OUT, exist_ok=True)
for name, f in samples.items():
    json.dump(f, open(f"{OUT}/{name}.facts.json", "w"), ensure_ascii=False, indent=1)
json.dump({k: "MALICIOUS" for k in samples}, open(f"{OUT}/etiketler.json", "w"), indent=1)
print(len(samples), "fikstür →", OUT)
