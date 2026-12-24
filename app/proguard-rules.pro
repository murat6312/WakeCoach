# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.mehmetmetintekin.gorevlialarm.**$$serializer { *; }
-keepclassmembers class com.mehmetmetintekin.gorevlialarm.** { *** Companion; }
-keepclasseswithmembers class com.mehmetmetintekin.gorevlialarm.** { kotlinx.serialization.KSerializer serializer(...); }
