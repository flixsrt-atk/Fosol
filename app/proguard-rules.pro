# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

# Preserve generic signatures, annotations, and metadata needed by Firestore & Room
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod

# Firebase Firestore POJO / @Keep / @IgnoreExtraProperties deserialization safety
-keep @androidx.annotation.Keep class * { *; }
-keepclasseswithmembers class * {
    @androidx.annotation.Keep <fields>;
    @androidx.annotation.Keep <methods>;
}
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}

# Preserve Firestore/domain models and enums under com.example.data.model
-keep class com.example.data.model.** { *; }

# Preserve Room entities, DAOs, and database classes
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.local.** { *; }

# Preserve stack trace line numbers cleanly for Crashlytics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
