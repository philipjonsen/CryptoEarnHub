# JNI entry points
-keepclasseswithmembernames class com.cryptoearnhub.app.mining.NativeRandomX {
    native <methods>;
}
-keep class com.cryptoearnhub.app.mining.NativeRandomX { *; }

# kotlinx.serialization DTOs
-keep @kotlinx.serialization.Serializable class com.cryptoearnhub.app.data.PoolStatsDto { *; }
-keep class com.cryptoearnhub.app.data.PoolStatsDto$* { *; }
-keep class **.*\$Companion { *; }

# OkHttp (avoid JDK 8-only dispatch/desugaring assumptions in Android builds)
-dontwarn okhttp3.**
-dontwarn okio.**
