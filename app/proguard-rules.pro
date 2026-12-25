# Preserve Room generated entities and DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *

# Preserve line numbers for clean crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Kotlin metadata used by Room/Compose
-keep class kotlin.Metadata { *; }

# Keep domain models clean in case of reflection
-keep class com.khataglass.offline.data.db.** { *; }
