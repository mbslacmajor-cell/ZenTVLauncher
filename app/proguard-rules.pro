# kotlinx.serialization : conserver les modèles @Serializable
-keepattributes *Annotation*, InnerClasses, Signature
-keepclassmembers @kotlinx.serialization.Serializable class com.zentv.launcher.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
    <fields>;
}
-keep,includedescriptorclasses class com.zentv.launcher.**$$serializer { *; }

# Service d'accessibilité référencé depuis le manifeste
-keep class com.zentv.launcher.service.** { *; }

-dontwarn org.slf4j.**
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
