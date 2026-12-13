# SLF4J
-dontwarn org.slf4j.**
-dontwarn org.slf4j.impl.**

# Compose Desktop / AWT
-dontwarn sun.font.**
-dontwarn java.awt.**

# Ktor
-dontwarn io.ktor.**
# Keep Ktor CIO Engine and other reflective components
-keep class io.ktor.** { *; }
-keep class io.ktor.client.engine.cio.** { *; }
-keep class * extends io.ktor.client.HttpClientEngineContainer 
-keep class * extends io.ktor.client.engine.HttpClientEngine

# Kotlin Serialization
-dontwarn kotlinx.serialization.**
-keep class kotlinx.serialization.** { *; }

# Coroutines - keep mainly to avoid cryptic runtime crashes if using reflection
-keep class kotlinx.coroutines.** { *; }

# App Backend - Only keep Serializable data classes, obfuscate logic
-keep @kotlinx.serialization.Serializable class com.infinityai.backend.** { *; }

# Compose Desktop (CRITICAL)
# Keep all Compose runtime & UI classes - their bytecode uses patterns
# that ProGuard's optimizer and obfuscator corrupt (VerifyError).
-keep class androidx.compose.** { *; }
-keep class org.jetbrains.skia.** { *; }
-keep class org.jetbrains.skiko.** { *; }

# Keep the main entry point
-keep class DesktopAppKt { *; }

# Keep all app UI/backend classes (safe broad rule for desktop)
-keep class com.infinityai.** { *; }

# Disable optimization - it causes VerifyError on Compose bytecode
-dontoptimize

# General safety for desktop apps if not strict
-ignorewarnings
