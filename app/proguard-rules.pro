# Keep Kotlinx Serialization models for encrypted backup/restore
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.smartschool.attendance.**$$serializer { *; }
-keepclassmembers class com.smartschool.attendance.** { *** Companion; }

# Keep Room entities and DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *

# TensorFlow Lite
-keep class org.tensorflow.lite.** { *; }

# ML Kit Face Detection
-keep class com.google.mlkit.** { *; }
