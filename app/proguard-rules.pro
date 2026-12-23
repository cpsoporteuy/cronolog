# CronoLog ProGuard / R8 Rules
-keep class androidx.room.** { *; }
-keep class com.example.data.local.** { *; }
-keep class com.example.data.model.** { *; }
-dontwarn org.jetbrains.annotations.**
