# kotlinx.serialization models keep their generated serializers. The @Serializable
# annotation itself must survive R8, or every model's generated serializer is
# stripped and the catalogue / download JSON fails to decode in a release build.
-keepattributes *Annotation*, InnerClasses, RuntimeVisibleAnnotations, RuntimeInvisibleAnnotations, Signature, EnclosingMethod
-dontnote kotlinx.serialization.**

# Keep the models (and their companion objects, which hold the serializers)
# together with the generated $$serializer classes.
-keep class com.xc3fff0e.xmanager.** implements kotlinx.serialization.KSerializer { *; }
-keepclassmembers class com.xc3fff0e.xmanager.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.xc3fff0e.xmanager.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp ships its own consumer rules; Coil and Hilt do too.
# OkHttp's optional Conscrypt and BouncyCastle providers are not in the app.
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
