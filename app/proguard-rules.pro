# Keep kotlinx.serialization serializers for saved rule profiles
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.keyforge.app.domain.**$$serializer { *; }
-keepclassmembers class com.keyforge.app.domain.** {
    *** Companion;
}
-keepclasseswithmembers class com.keyforge.app.domain.** {
    kotlinx.serialization.KSerializer serializer(...);
}
