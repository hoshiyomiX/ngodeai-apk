# R8 rules — NgodeAI APK
#
# Jembatan JavaScript WebView: metode @JavascriptInterface direfleksikan dari JS,
# tidak boleh di-rename atau dihapus oleh R8.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# ChatBridge diakses dari JavaScript via nama kelas (addJavascriptInterface);
# @Keep pada kelas sudah dipatuhi aturan bawaan AGP, ini pengaman eksplisit.
-keep class id.ngodeai.apk.ChatBridge { *; }

# WebView/x deps membawa referensi opsional
-dontwarn org.slf4j.**
