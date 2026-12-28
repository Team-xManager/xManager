-keepattributes *Annotation*, InnerClasses, RuntimeVisibleAnnotations, RuntimeInvisibleAnnotations, Signature, EnclosingMethod
-dontnote kotlinx.serialization.**

-keep class com.xc3fff0e.xmanager.** implements kotlinx.serialization.KSerializer { *; }
-keepclassmembers class com.xc3fff0e.xmanager.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.xc3fff0e.xmanager.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
