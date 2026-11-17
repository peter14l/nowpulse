# NowPulse R8/ProGuard rules.
#
# Most libraries used here (Room, OkHttp, androidx.*) ship their own consumer
# rules, so this file stays intentionally small. Add app-specific keep rules here
# if a future release build strips something it shouldn't.

# Keep Room generated code and entities (defensive; Room ships consumer rules).
-keep class com.nowpulse.app.data.db.** { *; }

# Keep data models that are (de)serialized / read reflectively.
-keep class com.nowpulse.app.data.github.** { *; }

# Kotlin metadata / coroutines.
-dontwarn kotlinx.coroutines.**

# Tink (pulled in by androidx.security-crypto) references errorprone / javax
# annotations that are compile-only and never packaged at runtime.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.jetbrains.annotations.**