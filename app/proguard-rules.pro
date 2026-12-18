# AeroKit ProGuard / R8 Rules

# Keep WebView @JavascriptInterface bridges and methods
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface
-keepattributes *Annotation*

# Keep Gson / Retrofit DTOs and @SerializedName fields
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep class com.example.aerokit.data.** { *; }

# Keep kotlinx.serialization runtime & generated serializers
-keepattributes Signature, InnerClasses, EnclosingMethod
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$serializer {
    public static <2>$serializer INSTANCE;
}
