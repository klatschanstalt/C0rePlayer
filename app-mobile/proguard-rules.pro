-keepattributes *Annotation*
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-keep class com.c0replayer.core.model.** { *; }
-dontwarn okhttp3.**
-dontwarn retrofit2.**
