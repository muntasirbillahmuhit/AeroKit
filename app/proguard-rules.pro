# Keep line numbers & source filenames for readable crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations used by kotlinx.serialization and WebView JavascriptInterface
-keepattributes *Annotation*,InnerClasses

# kotlinx.serialization models and generated serializers (release R8 safety)
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.data.**$$serializer { *; }
-keepclassmembers class com.example.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers enum com.example.data.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve WebView JavaScript bridge entry points in release builds
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Strip verbose, debug, and info Android log calls from release bytecode
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static boolean isLoggable(java.lang.String, int);
}

# Note: ML Kit Text Recognition (com.google.mlkit:text-recognition), CameraX, and
# Jetpack Compose ship their own consumer ProGuard rules inside their AARs.

# Optional third-party references
-dontwarn com.google.zxing.**
-dontwarn androidx.camera.**
-dontwarn com.google.common.util.concurrent.**
