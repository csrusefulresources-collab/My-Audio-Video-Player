# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in /sdk/tools/proguard/proguard-android.txt

# Keep Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep data classes
-keepclassmembers class com.mirnasir.myaudiovideoplayer.data.** { *; }

# Keep logging
-keep class com.mirnasir.myaudiovideoplayer.ui.logging.** { *; }

# Keep services
-keep class com.mirnasir.myaudiovideoplayer.services.** { *; }

# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
