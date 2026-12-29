# JNI bridge methods invoked from native libguitar_llm.so
-keep class com.aiguitarcoach.ai.NativeLlamaBridge { *; }
-keep class com.aiguitarcoach.ai.NativeLlamaBridge$TokenCallback { *; }
-keepclassmembers class com.aiguitarcoach.ai.NativeLlamaBridge$* { *; }

# Keep data models used for JSON export/import and coaching payloads
-keep class com.aiguitarcoach.data.** { *; }
-keep class com.aiguitarcoach.domain.** { *; }

# Suppress harmless OkHttp optional warnings
-dontwarn okhttp3.**
-dontwarn okio.**
