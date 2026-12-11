# Keep kotlinx.serialization DTOs and serializers
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.SerializationKt

-keep,includedescriptorclasses class com.shakilnwz.wallet.domain.**$$serializer { *; }
-keepclassmembers class com.shakilnwz.wallet.domain.** {
    *** Companion;
}
-keepclasseswithmembers class com.shakilnwz.wallet.domain.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.shakilnwz.wallet.ui.*Route { *; }
-keep class com.shakilnwz.wallet.ui.*Route$* { *; }

# Room entities and DAOs
-keep class com.shakilnwz.wallet.data.db.** { *; }

# Glance AppWidget
-keep class com.shakilnwz.wallet.widget.** { *; }

# Ktor CIO & OkHttp
-dontwarn io.ktor.**
-dontwarn kotlinx.atomicfu.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.slf4j.**
