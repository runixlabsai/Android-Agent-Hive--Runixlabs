# Android-Agent-Hive--Runixlabs ProGuard / R8 release rules

# Preserve line numbers for diagnostic crash stacks
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Room entities, DAOs, and Database implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.omniagent.data.model.** { *; }
-keep class com.example.omniagent.data.db.** { *; }

# Keep WorkManager CoroutineWorker subclasses instantiated by reflection
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep Quick Settings TileService and AppWidgetProvider entry points
-keep class com.example.omniagent.data.system.HiveQuickSettingsTileService { *; }
-keep class com.example.omniagent.data.system.HiveStatusWidgetProvider { *; }
-keep class com.example.omniagent.data.system.LocalCrashHandler { *; }

# OkHttp & Okio rules
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# Suppress harmless missing platform references in older annotations
-dontwarn kotlin.reflect.**
-dontwarn java.lang.management.**
