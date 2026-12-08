# Octavia R8 rules. Libraries (OkHttp, Coil, kotlinx.serialization, AndroidX) ship their own.

# GitHub data models are read from JSON by generated serializers: keep them whole.
-keep class com.adishura.octavia.data.** { *; }
-keepclassmembers class com.adishura.octavia.data.** { *** Companion; }
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod

# Readable crash reports: keep line numbers, hide original file names.
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# OkHttp optional platform classes that aren't on Android.
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
