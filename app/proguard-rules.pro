# Room
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }

# Keep AccessibilityService & Services
-keep class com.wisprflowback.app.service.** { *; }

# Keep data models used for export/serialization
-keep class com.wisprflowback.app.core.model.** { *; }

# Firebase Crashlytics line numbers
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
