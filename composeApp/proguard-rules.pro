# R8 rules - NgodeAI APK (KMP v0.3)
# kotlinx.serialization: jaga serializer generated
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class * { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class id.ngodeai.**$$serializer { *; }
-keepclassmembers class id.ngodeai.** { *** Companion; }
-dontwarn org.slf4j.**
