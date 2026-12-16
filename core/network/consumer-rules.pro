# Subsonic DTOs are serialized reflectively by kotlinx.serialization.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class dev.tyrknay.moss.core.network.** {
    *** Companion;
}
-keepclasseswithmembers class dev.tyrknay.moss.core.network.** {
    kotlinx.serialization.KSerializer serializer(...);
}
