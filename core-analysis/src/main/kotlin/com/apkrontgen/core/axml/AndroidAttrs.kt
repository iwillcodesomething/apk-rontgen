package com.apkrontgen.core.axml

/**
 * android:* özniteliklerinin sabit kaynak kimlikleri (platform public.xml).
 * Kötü amaçlı APK'ler string havuzundaki öznitelik adlarını boşaltabilir/değiştirebilir;
 * Android sistemi kimliğe baktığı için biz de kimliğe bakarız.
 */
object AndroidAttrs {
    const val NS = "http://schemas.android.com/apk/res/android"

    const val LABEL = 0x01010001
    const val NAME = 0x01010003
    const val PERMISSION = 0x01010006
    const val PROTECTION_LEVEL = 0x01010009
    const val VALUE = 0x01010024
    const val RESOURCE = 0x01010025
    const val ENABLED = 0x0101000e
    const val DEBUGGABLE = 0x0101000f
    const val EXPORTED = 0x01010010
    const val AUTHORITIES = 0x01010018
    const val GRANT_URI_PERMISSIONS = 0x0101001b
    const val MIME_TYPE = 0x01010026
    const val SCHEME = 0x01010027
    const val HOST = 0x01010028
    const val MIN_SDK_VERSION = 0x0101020c
    const val VERSION_CODE = 0x0101021b
    const val VERSION_NAME = 0x0101021c
    const val TARGET_SDK_VERSION = 0x01010270
    const val MAX_SDK_VERSION = 0x01010271
    const val TEST_ONLY = 0x01010272
    const val ALLOW_BACKUP = 0x01010280
    const val USES_CLEARTEXT_TRAFFIC = 0x010104ec
    const val NETWORK_SECURITY_CONFIG = 0x01010527
    const val REQUEST_LEGACY_EXTERNAL_STORAGE = 0x01010603

    val names: Map<Int, String> = mapOf(
        LABEL to "label", NAME to "name", VALUE to "value", RESOURCE to "resource", PERMISSION to "permission", PROTECTION_LEVEL to "protectionLevel",
        ENABLED to "enabled", DEBUGGABLE to "debuggable", EXPORTED to "exported", AUTHORITIES to "authorities",
        GRANT_URI_PERMISSIONS to "grantUriPermissions", MIME_TYPE to "mimeType", SCHEME to "scheme", HOST to "host",
        MIN_SDK_VERSION to "minSdkVersion", VERSION_CODE to "versionCode", VERSION_NAME to "versionName",
        TARGET_SDK_VERSION to "targetSdkVersion", MAX_SDK_VERSION to "maxSdkVersion", TEST_ONLY to "testOnly",
        ALLOW_BACKUP to "allowBackup", USES_CLEARTEXT_TRAFFIC to "usesCleartextTraffic",
        NETWORK_SECURITY_CONFIG to "networkSecurityConfig", REQUEST_LEGACY_EXTERNAL_STORAGE to "requestLegacyExternalStorage",
    )
}
