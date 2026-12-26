# AeroKit ProGuard / R8 Rules

# Keep WebView @JavascriptInterface bridges and methods
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface
-keepattributes *Annotation*

# Keep Gson / Retrofit DTOs and @SerializedName fields (narrowed from data.**)
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep class com.example.aerokit.data.IpWhoIsFlag { <fields>; }
-keep class com.example.aerokit.data.IpWhoIsConnection { <fields>; }
-keep class com.example.aerokit.data.IpWhoIsTimezone { <fields>; }
-keep class com.example.aerokit.data.IpWhoIsCurrency { <fields>; }
-keep class com.example.aerokit.data.IpWhoIsResponse { <fields>; }
-keep class com.example.aerokit.data.IpInfoIoResponse { <fields>; }
-keep class com.example.aerokit.data.IpifyResponse { <fields>; }
-keep class com.example.aerokit.data.OpenErApiResponse { <fields>; }
-keep class com.example.aerokit.data.FrankfurterResponse { <fields>; }

# Keep Retrofit service interfaces and method signatures
-keep,allowobfuscation,allowshrinking interface com.example.aerokit.data.IpWhoIsService { *; }
-keep,allowobfuscation,allowshrinking interface com.example.aerokit.data.IpInfoIoService { *; }
-keep,allowobfuscation,allowshrinking interface com.example.aerokit.data.IpifyService { *; }
-keep,allowobfuscation,allowshrinking interface com.example.aerokit.data.OpenErApiService { *; }
-keep,allowobfuscation,allowshrinking interface com.example.aerokit.data.FrankfurterApiService { *; }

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
