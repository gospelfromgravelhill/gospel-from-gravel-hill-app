# The Gospel from Gravel Hill - R8 rules
# kotlinx.serialization keeps what it needs through its own bundled rules.
# Keep the catalog model names readable in crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keep,includedescriptorclasses class ca.fromgravelhill.gospel.data.**$$serializer { *; }
-keepclassmembers class ca.fromgravelhill.gospel.data.** {
    *** Companion;
}
-keepclasseswithmembers class ca.fromgravelhill.gospel.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
