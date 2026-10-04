# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.murratek.wakecoach.**$$serializer { *; }
-keepclassmembers class com.murratek.wakecoach.** { *** Companion; }
-keepclasseswithmembers class com.murratek.wakecoach.** { kotlinx.serialization.KSerializer serializer(...); }
