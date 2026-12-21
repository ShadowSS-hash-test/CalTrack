# Keep kotlinx.serialization generated serializers & data models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.caltrack.app.data.nutrition.**$$serializer { *; }
-keepclassmembers class com.caltrack.app.data.nutrition.** {
    *** Companion;
}
-keepclasseswithmembers class com.caltrack.app.data.nutrition.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Room entities & generated database classes
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**
