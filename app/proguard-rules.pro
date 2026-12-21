# NewPipeExtractor & Rhino JS engine
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.tools.**
-keep class org.schabi.newpipe.extractor.** { *; }
-keep class org.schabi.newpipe.extractor.timeago.patterns.** { *; }
-dontwarn org.schabi.newpipe.extractor.**

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.viptube.app.**$$serializer { *; }
-keepclassmembers class com.viptube.app.** {
    *** Companion;
}

# Room & Media3
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.media3.**
-dontwarn okhttp3.**
-dontwarn okio.**
