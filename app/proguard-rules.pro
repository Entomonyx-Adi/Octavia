# Octavia R8 rules. Libraries (OkHttp, Coil, kotlinx.serialization, AndroidX) ship their own.

# GitHub data models are read from JSON by generated serializers: keep those classes and their
# serializers whole. Everything else (networking, settings, screens) is free for R8 to optimise.
-keep @kotlinx.serialization.Serializable class com.adishura.octavia.** { *; }
-keep class com.adishura.octavia.**$$serializer { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.adishura.octavia.** {
    *** Companion;
    *** serializer(...);
}
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod

# Readable crash reports: keep line numbers, hide original file names.
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# OkHttp optional platform classes that aren't on Android.
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**

# ---- Optimisation ----
# Let R8 inline and merge across classes, and pack renamed classes together.
-allowaccessmodification
-repackageclasses
# Several optimisation passes: more dead code found, smaller and faster.
-optimizationpasses 5

# Debug and verbose logs are removed from release builds entirely.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

# Kotlin null checks on parameters are only useful while developing.
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkParameterIsNotNull(...);
    public static void checkNotNullParameter(...);
    public static void checkExpressionValueIsNotNull(...);
    public static void checkNotNullExpressionValue(...);
    public static void checkReturnedValueIsNotNull(...);
    public static void checkFieldIsNotNull(...);
}
