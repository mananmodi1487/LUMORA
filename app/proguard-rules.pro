# LUMORA Camera ProGuard / R8 keep rules
# Preserves JNI bridges, bundled offline ML Kit Selfie Segmentation, Room DB,
# persisted enum names, and CameraX interop while stripping unused Compose icons & bytecode.

# Keep line numbers for crash debugging without leaking local paths
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# ── LUMORA Native JNI Bridge ──────────────────────────────────────────
-keepclasseswithmembernames class io.github.mananmodi1487.lumora.processing.LumoraJniBridge {
    native <methods>;
}
-keep class io.github.mananmodi1487.lumora.processing.LumoraJniBridge { *; }

# ── Persisted Domain Enums (DataStore / Room / JSON valueOf) ──────────
-keepclassmembers enum io.github.mananmodi1487.lumora.domain.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ── Room Database Entities & DAOs ─────────────────────────────────────
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# ── CameraX & OEM Extensions ──────────────────────────────────────────
-keep class androidx.camera.extensions.** { *; }
-keep class androidx.camera.camera2.interop.** { *; }
-keep class androidx.camera.core.impl.** { *; }
-dontwarn androidx.camera.extensions.impl.**

# ── Bundled ML Kit Selfie Segmentation & TFLite Runtime ───────────────
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_segmentation_bundled.** { *; }
-keep class com.google.android.libraries.vision.** { *; }
-keep class com.google.mediapipe.** { *; }
-keep class com.google.research.xeno.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-dontwarn com.google.mlkit.**
-dontwarn org.checkerframework.**
-dontwarn javax.annotation.**
-dontwarn kotlin.reflect.**
-dontwarn java.lang.invoke.**

# ── Kotlin Coroutines & Serialization ───────────────────────────────────
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# ── Strip noisy verbose debug logs in shrunk builds ───────────────────
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
