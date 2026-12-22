# The Gospel from Gravel Hill - rules for the shared code, applied to the Android app's release build.
-keep,includedescriptorclasses class ca.fromgravelhill.gospel.data.**$$serializer { *; }
-keepclassmembers class ca.fromgravelhill.gospel.data.** {
    *** Companion;
}
-keepclasseswithmembers class ca.fromgravelhill.gospel.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# The web client (Ktor) mentions classes that Android doesn't have; they are never used on phones.
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**
