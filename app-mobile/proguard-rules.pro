-keepattributes *Annotation*
-keepclassmembers class * {
    @androidx.room.* <methods>;
}
-keep class com.c0replayer.core.model.** { *; }
-dontwarn okhttp3.**
-dontwarn retrofit2.**

# Quelloffenes Projekt: Obfuskierung bringt nichts, erschwert aber Absturzberichte.
# R8 schrumpft und optimiert weiterhin; Klassennamen und Zeilennummern bleiben lesbar.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
