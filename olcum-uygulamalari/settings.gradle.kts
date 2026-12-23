pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name = "olcum-uygulamalari"
include(":mesajlasma", ":navigasyon", ":banka", ":sifre-yoneticisi", ":ebeveyn-denetimi", ":reklamli-oyun", ":uygulama-magazasi", ":vpn", ":saglik", ":sms-uygulamasi", ":arama-uygulamasi", ":kripto-cuzdan", ":kimlik-okuyucu", ":e-okuyucu")
