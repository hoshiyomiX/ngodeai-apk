# Aturan ProGuard (release minify dinonaktifkan; aturan aman bila diaktifkan)
-keepclassmembers class id.ngodeai.apk.ChatBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class id.ngodeai.apk.** { *; }
-dontwarn org.slf4j.**
