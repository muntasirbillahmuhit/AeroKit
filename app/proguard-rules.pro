# Keep line numbers & source filenames for readable crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization runtime & generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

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
-keep class com.example.data.** { *; }

# Retain enums used in serialization
-keepclassmembers enum com.example.data.** { *; }

# ZXing barcode engine
-dontwarn com.google.zxing.**

# CameraX / Guava optional warnings
-dontwarn androidx.camera.**
-dontwarn com.google.common.**
