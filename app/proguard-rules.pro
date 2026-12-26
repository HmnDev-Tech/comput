# Keep Shevery-API client classes: they are reached through reflection-free
# static facades but AIDL stubs must survive shrinking.
-keep class com.hamondev.shevery.api.** { *; }
-keep class moe.shizuku.server.** { *; }
-keep class rikka.shizuku.** { *; }
-keep class com.hamondev.comput.comput.TermuxResultReceiver { *; }

# The embedded rish relay is executed from nativeLibraryDir, never referenced
# from Java by name; keep its path stable.
-keepclasseswithmembers class * {
    native <methods>;
}
