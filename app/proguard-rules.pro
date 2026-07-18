# Hermes Voice APK ProGuard rules
-keep class ai.picovoice.porcupine.** { *; }
-keep class com.hermes.voice.** { *; }
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# Keep Kotlin coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}