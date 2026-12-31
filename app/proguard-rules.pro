# Octavia R8 rules. Libraries (OkHttp, Coil, kotlinx.serialization, AndroidX) ship their own.

# GitHub's data models need no rule of their own: their JSON readers are generated code that R8 can
# follow, and kotlinx.serialization ships rules for the few lookups it can't. So unused fields go too.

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

# Compose's hooks for profiling tools: never read in a release build, but called by every screen.
-assumenosideeffects class androidx.compose.runtime.ComposerKt {
    boolean isTraceInProgress();
    void traceEventStart(...);
    void traceEventEnd(...);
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
